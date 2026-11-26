package com.rayneo.mapsnav.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rayneo.mapsnav.data.ArrowStyle
import com.rayneo.mapsnav.data.HudLayoutStyle
import com.rayneo.mapsnav.data.NavHudFrame
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.NavLiveState
import com.rayneo.mapsnav.data.NavSettings
import com.rayneo.mapsnav.data.NavStateBus
import com.rayneo.mapsnav.data.SettingsRepository
import com.rayneo.mapsnav.data.TravelMode
import com.rayneo.mapsnav.glasses.NavPushPolicy
import com.rayneo.mapsnav.glasses.RayNeoNavBridge
import com.rayneo.mapsnav.maps.DemoRouteSimulator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val live: NavLiveState = NavLiveState(),
    val settings: NavSettings = NavSettings(),
    val hasListenerAccess: Boolean = false,
    val hasPostPermission: Boolean = false,
    val previewFrame: NavHudFrame? = null,
    val statusBanner: String? = null,
    val isErrorBanner: Boolean = false,
    val demoStepIndex: Int = 0,
    val demoTotalSteps: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext

    private val _permissions = MutableStateFlow(
        Pair(
            RayNeoNavBridge.hasNotificationListenerAccess(appContext),
            RayNeoNavBridge.hasPostPermission(appContext)
        )
    )
    private val _banner = MutableStateFlow<Pair<String?, Boolean>>(Pair(null, false))
    private val _demoProgress = MutableStateFlow(Pair(0, 0))

    private var demoJob: Job? = null

    init {
        SettingsRepository.load(appContext)
        RayNeoNavBridge.ensureChannel(appContext)
        refreshPermissions()
    }

    val uiState: StateFlow<MainUiState> = combine(
        NavStateBus.state,
        SettingsRepository.settings,
        _permissions,
        _banner,
        _demoProgress
    ) { live, settings, perms, banner, demoProg ->
        val activeInstr = live.currentInstruction
        val preview = activeInstr?.let { RayNeoNavBridge.formatHudFrame(it, settings) }
            ?: RayNeoNavBridge.formatHudFrame(DemoRouteSimulator.sampleRoute()[1], settings)

        MainUiState(
            live = live,
            settings = settings,
            hasListenerAccess = perms.first,
            hasPostPermission = perms.second,
            previewFrame = preview,
            statusBanner = banner.first,
            isErrorBanner = banner.second,
            demoStepIndex = demoProg.first,
            demoTotalSteps = demoProg.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun refreshPermissions() {
        _permissions.value = Pair(
            RayNeoNavBridge.hasNotificationListenerAccess(appContext),
            RayNeoNavBridge.hasPostPermission(appContext)
        )
    }

    fun clearBanner() {
        _banner.value = Pair(null, false)
    }

    fun pushCurrentOrTest() {
        val settings = SettingsRepository.getOrLoad(appContext)
        if (!RayNeoNavBridge.hasPostPermission(appContext)) {
            _banner.value = Pair("Grant notification permission first so RayNeo AI can receive HUD turns.", true)
            return
        }
        val instr = NavStateBus.state.value.currentInstruction
            ?: DemoRouteSimulator.sampleRoute()[1].copy(timestampMs = System.currentTimeMillis())

        val frame = RayNeoNavBridge.pushToGlasses(appContext, instr, settings)
        if (frame != null) {
            NavStateBus.recordPush(frame, "Manual push")
            _banner.value = Pair("Pushed to RayNeo iO HUD: ${frame.title}", false)
        } else {
            _banner.value = Pair("Could not post notification — check Android notification permission.", true)
        }
    }

    fun togglePause() {
        val nowPaused = NavStateBus.togglePaused()
        if (nowPaused) {
            RayNeoNavBridge.clearHud(appContext)
            _banner.value = Pair("RayNeo HUD forwarding paused.", false)
        } else {
            val current = NavStateBus.state.value.currentInstruction
            if (current != null) {
                val frame = RayNeoNavBridge.pushToGlasses(appContext, current, SettingsRepository.getOrLoad(appContext))
                if (frame != null) NavStateBus.recordPush(frame, "Resumed HUD")
            }
            _banner.value = Pair("RayNeo HUD forwarding resumed.", false)
        }
    }

    fun clearHudNow() {
        stopDemoRoute()
        NavPushPolicy.reset()
        NavStateBus.clearActiveNavigation()
        RayNeoNavBridge.clearHud(appContext)
        _banner.value = Pair("Cleared active HUD card.", false)
    }

    fun toggleDemoRoute() {
        if (NavStateBus.state.value.isDemoRunning) {
            stopDemoRoute()
            _banner.value = Pair("Demo route stopped.", false)
            return
        }

        if (!RayNeoNavBridge.hasPostPermission(appContext)) {
            _banner.value = Pair("Grant notification permission so demo turns appear on your RayNeo iO.", true)
            return
        }

        val steps = DemoRouteSimulator.sampleRoute()
        NavPushPolicy.reset()
        NavStateBus.setPaused(false)
        NavStateBus.setDemoRunning(true)
        _banner.value = Pair("Running 8-step demo route — watch your RayNeo iO waveguide!", false)

        demoJob?.cancel()
        demoJob = viewModelScope.launch {
            for (i in steps.indices) {
                if (!NavStateBus.state.value.isDemoRunning) break
                _demoProgress.value = Pair(i + 1, steps.size)
                val step = steps[i].copy(timestampMs = System.currentTimeMillis())
                NavStateBus.recordInstruction(step)
                val settings = SettingsRepository.getOrLoad(appContext)
                if (settings.forwardingEnabled && !NavStateBus.state.value.isPaused) {
                    val frame = RayNeoNavBridge.pushToGlasses(appContext, step, settings)
                    if (frame != null) {
                        NavStateBus.recordPush(frame, "Demo step ${i + 1}/${steps.size}")
                    }
                }
                delay(4500L)
            }
            NavStateBus.setDemoRunning(false)
            _demoProgress.value = Pair(0, 0)
            _banner.value = Pair("Demo route finished!", false)
        }
    }

    fun stopDemoRoute() {
        demoJob?.cancel()
        demoJob = null
        NavStateBus.setDemoRunning(false)
        _demoProgress.value = Pair(0, 0)
    }

    fun launchGoogleMaps(destination: String, travelMode: TravelMode) {
        val trimmed = destination.trim()
        val intent = if (trimmed.isNotEmpty()) {
            val uri = Uri.parse("google.navigation:q=${Uri.encode(trimmed)}&mode=${travelMode.mapsParam}")
            Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            appContext.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        runCatching {
            appContext.startActivity(intent)
            _banner.value = Pair(
                if (trimmed.isNotEmpty()) "Launched Google Maps → $trimmed"
                else "Opened Google Maps — start navigation to stream to RayNeo iO",
                false
            )
        }.onFailure {
            _banner.value = Pair("Google Maps is not installed on this device.", true)
        }
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openAppInfoSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", appContext.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    fun openGoogleMapsAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", "com.google.android.apps.maps", null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
            .onFailure { _banner.value = Pair("Could not open Google Maps settings.", true) }
    }

    // Settings mutations
    fun setForwardingEnabled(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(forwardingEnabled = enabled) }
        if (!enabled) RayNeoNavBridge.clearHud(appContext)
    }

    fun setHudLayout(layout: HudLayoutStyle) {
        SettingsRepository.update(appContext) { it.copy(hudLayout = layout) }
    }

    fun setArrowStyle(style: ArrowStyle) {
        SettingsRepository.update(appContext) { it.copy(arrowStyle = style) }
    }

    fun setMinPushIntervalSec(sec: Int) {
        SettingsRepository.update(appContext) { it.copy(minPushIntervalSec = sec.coerceIn(1, 20)) }
    }

    fun setApproachAlertsEnabled(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(approachAlertsEnabled = enabled) }
    }

    fun setPeriodicEtaRefreshSec(sec: Int) {
        SettingsRepository.update(appContext) { it.copy(periodicEtaRefreshSec = sec.coerceIn(0, 300)) }
    }

    fun setForceFreshAlert(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(forceFreshAlert = enabled) }
    }

    fun setAutoClearOnEnd(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(autoClearOnEnd = enabled) }
    }

    fun setIncludeEtaLine(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(includeEtaLine = enabled) }
    }

    fun setUseBitmapManeuverFallback(enabled: Boolean) {
        SettingsRepository.update(appContext) { it.copy(useBitmapManeuverFallback = enabled) }
    }

    fun clearDebugLog() {
        NavStateBus.clearDebugLog()
    }

    override fun onCleared() {
        demoJob?.cancel()
        super.onCleared()
    }
}
