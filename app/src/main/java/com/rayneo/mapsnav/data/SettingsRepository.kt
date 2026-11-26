package com.rayneo.mapsnav.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SettingsRepository {

    private const val PREFS_NAME = "rayneo_mapsnav_prefs"

    private val _settings = MutableStateFlow(NavSettings())
    val settings: StateFlow<NavSettings> = _settings.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): NavSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val layout = runCatching {
            HudLayoutStyle.valueOf(prefs.getString("hud_layout", HudLayoutStyle.COMPACT_ARROW.name)!!)
        }.getOrDefault(HudLayoutStyle.COMPACT_ARROW)

        val arrowStyle = runCatching {
            ArrowStyle.valueOf(prefs.getString("arrow_style", ArrowStyle.UNICODE.name)!!)
        }.getOrDefault(ArrowStyle.UNICODE)

        val current = NavSettings(
            forwardingEnabled = prefs.getBoolean("forwarding_enabled", true),
            hudLayout = layout,
            arrowStyle = arrowStyle,
            minPushIntervalSec = prefs.getInt("min_push_interval_sec", 4).coerceIn(1, 20),
            approachAlertsEnabled = prefs.getBoolean("approach_alerts_enabled", true),
            periodicEtaRefreshSec = prefs.getInt("periodic_eta_refresh_sec", 90).coerceIn(0, 300),
            forceFreshAlert = prefs.getBoolean("force_fresh_alert", true),
            autoClearOnEnd = prefs.getBoolean("auto_clear_on_end", true),
            includeEtaLine = prefs.getBoolean("include_eta_line", true),
            useBitmapManeuverFallback = prefs.getBoolean("use_bitmap_maneuver_fallback", true)
        )
        _settings.value = current
        loaded = true
        return current
    }

    fun getOrLoad(context: Context): NavSettings {
        return if (loaded) _settings.value else load(context)
    }

    fun update(context: Context, transform: (NavSettings) -> NavSettings): NavSettings {
        val base = getOrLoad(context)
        val updated = transform(base)
        _settings.value = updated
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("forwarding_enabled", updated.forwardingEnabled)
            .putString("hud_layout", updated.hudLayout.name)
            .putString("arrow_style", updated.arrowStyle.name)
            .putInt("min_push_interval_sec", updated.minPushIntervalSec)
            .putBoolean("approach_alerts_enabled", updated.approachAlertsEnabled)
            .putInt("periodic_eta_refresh_sec", updated.periodicEtaRefreshSec)
            .putBoolean("force_fresh_alert", updated.forceFreshAlert)
            .putBoolean("auto_clear_on_end", updated.autoClearOnEnd)
            .putBoolean("include_eta_line", updated.includeEtaLine)
            .putBoolean("use_bitmap_maneuver_fallback", updated.useBitmapManeuverFallback)
            .apply()
        return updated
    }
}
