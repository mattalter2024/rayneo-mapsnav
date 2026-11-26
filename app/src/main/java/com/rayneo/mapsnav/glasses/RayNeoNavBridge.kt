package com.rayneo.mapsnav.glasses

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rayneo.mapsnav.MainActivity
import com.rayneo.mapsnav.R
import com.rayneo.mapsnav.data.HudLayoutStyle
import com.rayneo.mapsnav.data.NavHudFrame
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.NavSettings
import com.rayneo.mapsnav.data.NavStateBus

object RayNeoNavBridge {

    const val CHANNEL_ID = "rayneo_hud_maps_nav"
    const val NOTIFICATION_ID = 4301

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RayNeo iO Maps HUD",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Forwards compact Google Maps turn-by-turn cards to RayNeo AI notifications."
                enableVibration(false)
                setSound(null, null)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun hasPostPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasNotificationListenerAccess(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabledPackages.contains(context.packageName)
    }

    fun formatHudFrame(instruction: NavInstruction, settings: NavSettings): NavHudFrame {
        val glyph = instruction.maneuver.glyphFor(settings.arrowStyle)
        val dist = instruction.distanceText.trim()
        val primary = instruction.primaryInstruction.trim()
        val secondary = instruction.secondaryText?.trim()?.takeIf { it.isNotEmpty() }
        val eta = if (settings.includeEtaLine) instruction.etaSummary?.trim()?.takeIf { it.isNotEmpty() } else null

        return when (settings.hudLayout) {
            HudLayoutStyle.COMPACT_ARROW -> {
                val title = buildString {
                    append(glyph)
                    if (dist.isNotEmpty()) {
                        append(' ')
                        append(dist)
                    }
                    if (primary.isNotEmpty()) {
                        append(" • ")
                        append(primary.take(28))
                    }
                }
                val lines = buildList {
                    if (primary.isNotEmpty()) add(primary)
                    if (secondary != null) add(secondary)
                    if (eta != null) add("ETA: $eta")
                }
                val summary = listOfNotNull(
                    secondary ?: primary.takeIf { it.length > 28 },
                    eta
                ).joinToString(" • ").ifBlank { primary }

                NavHudFrame(
                    title = title,
                    summaryLine = summary,
                    bodyLines = lines,
                    maneuver = instruction.maneuver,
                    distanceText = dist,
                    etaSummary = eta
                )
            }

            HudLayoutStyle.LARGE_TURN_FOCUS -> {
                val title = if (dist.isNotEmpty()) {
                    "$glyph ${instruction.maneuver.shortLabel} in $dist"
                } else {
                    "$glyph ${instruction.maneuver.shortLabel}"
                }
                val lines = buildList {
                    if (primary.isNotEmpty()) add(primary)
                    if (secondary != null) add(secondary)
                    if (eta != null) add(eta)
                }
                val summary = listOfNotNull(primary.takeIf { it.isNotEmpty() }, eta)
                    .joinToString(" • ")

                NavHudFrame(
                    title = title,
                    summaryLine = summary,
                    bodyLines = lines,
                    maneuver = instruction.maneuver,
                    distanceText = dist,
                    etaSummary = eta
                )
            }

            HudLayoutStyle.ULTRA_MINIMAL -> {
                val title = if (dist.isNotEmpty()) {
                    "$glyph $dist"
                } else {
                    "$glyph ${instruction.maneuver.shortLabel}"
                }
                val shortEta = eta?.split("·")?.firstOrNull()?.trim()
                val summary = listOfNotNull(
                    primary.takeIf { it.isNotEmpty() }?.take(34),
                    shortEta
                ).joinToString(" • ")

                NavHudFrame(
                    title = title,
                    summaryLine = summary,
                    bodyLines = listOf(summary),
                    maneuver = instruction.maneuver,
                    distanceText = dist,
                    etaSummary = shortEta
                )
            }
        }
    }

    fun pushToGlasses(
        context: Context,
        instruction: NavInstruction,
        settings: NavSettings
    ): NavHudFrame? {
        ensureChannel(context)
        if (!hasPostPermission(context)) return null

        val frame = formatHudFrame(instruction, settings)
        val nm = NotificationManagerCompat.from(context)

        // Cancelling first forces companion apps like RayNeo AI to see a brand-new alert event
        if (settings.forceFreshAlert) {
            nm.cancel(NOTIFICATION_ID)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            300,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pushNowPending = PendingIntent.getBroadcast(
            context,
            301,
            Intent(context, HudActionReceiver::class.java).apply {
                action = HudActionReceiver.ACTION_PUSH_NOW
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isPaused = NavStateBus.state.value.isPaused
        val pausePending = PendingIntent.getBroadcast(
            context,
            302,
            Intent(context, HudActionReceiver::class.java).apply {
                action = HudActionReceiver.ACTION_TOGGLE_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clearPending = PendingIntent.getBroadcast(
            context,
            303,
            Intent(context, HudActionReceiver::class.java).apply {
                action = HudActionReceiver.ACTION_CLEAR_HUD
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bigText = frame.bodyLines.joinToString("\n")
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(frame.title)
            .setContentText(frame.summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openAppIntent)
            .setOnlyAlertOnce(false)
            .setOngoing(false)
            .setAutoCancel(false)
            .addAction(0, "Push Again", pushNowPending)
            .addAction(0, if (isPaused) "Resume HUD" else "Pause HUD", pausePending)
            .addAction(0, "Clear", clearPending)

        nm.notify(NOTIFICATION_ID, builder.build())
        return frame
    }

    fun clearHud(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
