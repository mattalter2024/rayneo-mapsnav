package com.rayneo.mapsnav.maps

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.NavStateBus
import com.rayneo.mapsnav.data.RawCaptureEntry
import com.rayneo.mapsnav.data.RawMapsPayload
import com.rayneo.mapsnav.data.SettingsRepository
import com.rayneo.mapsnav.glasses.NavPushPolicy
import com.rayneo.mapsnav.glasses.RayNeoNavBridge

class MapsNotificationListenerService : NotificationListenerService() {

    companion object {
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    }

    private var activeNavKey: String? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        NavStateBus.setListenerConnected(true)
        SettingsRepository.load(applicationContext)

        // Pick up any already-active Google Maps navigation immediately
        runCatching {
            activeNotifications
                ?.filter { it.packageName == GOOGLE_MAPS_PACKAGE }
                ?.forEach { processMapsNotification(it) }
        }
    }

    override fun onListenerDisconnected() {
        NavStateBus.setListenerConnected(false)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName != GOOGLE_MAPS_PACKAGE) return
        processMapsNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName != GOOGLE_MAPS_PACKAGE) return
        val wasTracked = activeNavKey != null && sbn.key == activeNavKey
        val wasNavCategory = sbn.notification?.category == Notification.CATEGORY_NAVIGATION
        if (wasTracked || wasNavCategory) {
            activeNavKey = null
            NavPushPolicy.reset()
            NavStateBus.clearActiveNavigation()
            val settings = SettingsRepository.getOrLoad(applicationContext)
            if (settings.autoClearOnEnd) {
                RayNeoNavBridge.clearHud(applicationContext)
            }
        }
    }

    private fun processMapsNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val settings = SettingsRepository.getOrLoad(applicationContext)
        val payload = extractPayload(sbn, notification, settings.useBitmapManeuverFallback)
        val instruction = MapsNavParser.parse(payload)

        val detailLines = buildString {
            appendLine("title=${payload.title.orEmpty()}")
            appendLine("text=${payload.text.orEmpty()}")
            if (!payload.subText.isNullOrBlank()) appendLine("sub=${payload.subText}")
            if (!payload.bigText.isNullOrBlank()) appendLine("big=${payload.bigText}")
            if (payload.remoteViewTexts.isNotEmpty()) {
                appendLine("views=${payload.remoteViewTexts.joinToString(" | ")}")
            }
            if (payload.contentDescriptions.isNotEmpty()) {
                appendLine("desc=${payload.contentDescriptions.joinToString(" | ")}")
            }
            if (payload.bitmapHint != ManeuverType.UNKNOWN) {
                appendLine("iconHint=${payload.bitmapHint.name}")
            }
            append("cat=${payload.category ?: "none"} ongoing=${payload.isOngoing}")
        }

        if (instruction == null) {
            NavStateBus.recordRawCapture(
                RawCaptureEntry(
                    timestampMs = payload.timestampMs,
                    summary = "Ignored non-nav Maps notification",
                    parsedOk = false,
                    details = detailLines
                )
            )
            return
        }

        activeNavKey = sbn.key
        NavStateBus.recordRawCapture(
            RawCaptureEntry(
                timestampMs = payload.timestampMs,
                summary = "${instruction.maneuver.shortLabel} ${instruction.distanceText} • ${instruction.primaryInstruction}".trim(),
                parsedOk = true,
                details = detailLines
            )
        )
        NavStateBus.recordInstruction(instruction)

        if (!settings.forwardingEnabled || NavStateBus.state.value.isPaused) {
            return
        }

        val decision = NavPushPolicy.evaluate(instruction, settings, payload.timestampMs)
        if (decision.shouldPush) {
            val frame = RayNeoNavBridge.pushToGlasses(applicationContext, instruction, settings)
            if (frame != null) {
                NavStateBus.recordPush(frame, decision.reason, payload.timestampMs)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractPayload(
        sbn: StatusBarNotification,
        notification: Notification,
        useBitmapFallback: Boolean
    ): RawMapsPayload {
        val extras = notification.extras

        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val subText = extras?.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val infoText = extras?.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()
        val summaryText = extras?.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?: emptyList()

        val remoteTexts = LinkedHashSet<String>()
        val contentDescs = LinkedHashSet<String>()
        var remoteIconBitmap: Bitmap? = null

        val candidateViews = listOfNotNull(
            notification.bigContentView,
            notification.contentView,
            notification.headsUpContentView
        )

        if (candidateViews.isNotEmpty()) {
            val remoteContext = runCatching {
                createPackageContext(sbn.packageName, Context.CONTEXT_IGNORE_SECURITY)
            }.getOrDefault(applicationContext)

            for (rv in candidateViews) {
                inspectRemoteViews(
                    remoteViews = rv,
                    remoteContext = remoteContext,
                    textsOut = remoteTexts,
                    descriptionsOut = contentDescs,
                    onBitmapFound = { bmp ->
                        if (remoteIconBitmap == null) remoteIconBitmap = bmp
                    }
                )
            }
        }

        val bitmapHint = if (useBitmapFallback) {
            val largeIconBitmap = extractLargeIconBitmap(sbn.packageName, notification)
            val candidateBmp = largeIconBitmap ?: remoteIconBitmap
            ManeuverBitmapClassifier.classify(candidateBmp)
        } else {
            ManeuverType.UNKNOWN
        }

        val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0

        return RawMapsPayload(
            title = title,
            text = text,
            subText = subText,
            bigText = bigText,
            infoText = infoText,
            summaryText = summaryText,
            textLines = textLines,
            remoteViewTexts = remoteTexts.toList(),
            contentDescriptions = contentDescs.toList(),
            category = notification.category,
            isOngoing = isOngoing,
            bitmapHint = bitmapHint,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun inspectRemoteViews(
        remoteViews: RemoteViews,
        remoteContext: Context,
        textsOut: MutableSet<String>,
        descriptionsOut: MutableSet<String>,
        onBitmapFound: (Bitmap) -> Unit
    ) {
        runCatching {
            val container = FrameLayout(remoteContext)
            val inflated = remoteViews.apply(remoteContext, container)
            traverseViewHierarchy(inflated, textsOut, descriptionsOut, onBitmapFound)
        }
    }

    private fun traverseViewHierarchy(
        view: View,
        textsOut: MutableSet<String>,
        descriptionsOut: MutableSet<String>,
        onBitmapFound: (Bitmap) -> Unit
    ) {
        if (view.visibility != View.VISIBLE) return

        view.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            descriptionsOut.add(it)
        }

        if (view is TextView) {
            view.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
                textsOut.add(it)
            }
        } else if (view is ImageView) {
            val drawable = view.drawable
            if (drawable != null && drawable.intrinsicWidth in 24..256 && drawable.intrinsicHeight in 24..256) {
                drawableToBitmap(drawable)?.let(onBitmapFound)
            }
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                traverseViewHierarchy(view.getChildAt(i), textsOut, descriptionsOut, onBitmapFound)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractLargeIconBitmap(packageName: String, notification: Notification): Bitmap? {
        val icon: Icon? = notification.getLargeIcon()
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON, Icon::class.java)
            } else {
                notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Icon
            }

        if (icon != null) {
            val pkgCtx = runCatching {
                createPackageContext(packageName, Context.CONTEXT_IGNORE_SECURITY)
            }.getOrDefault(applicationContext)
            val drawable = runCatching { icon.loadDrawable(pkgCtx) }.getOrNull()
                ?: runCatching { icon.loadDrawable(applicationContext) }.getOrNull()
            drawableToBitmap(drawable)?.let { return it }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON, Bitmap::class.java)
        } else {
            notification.extras?.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
        }
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        return runCatching {
            val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(96) ?: 64
            val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(96) ?: 64
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
            bmp
        }.getOrNull()
    }
}
