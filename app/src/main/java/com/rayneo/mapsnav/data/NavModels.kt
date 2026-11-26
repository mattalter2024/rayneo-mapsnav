package com.rayneo.mapsnav.data

enum class ManeuverType(
    val unicodeGlyph: String,
    val asciiTag: String,
    val shortLabel: String
) {
    TURN_LEFT("←", "[L]", "LEFT"),
    TURN_RIGHT("→", "[R]", "RIGHT"),
    SLIGHT_LEFT("↖", "[BEAR L]", "SLIGHT LEFT"),
    SLIGHT_RIGHT("↗", "[BEAR R]", "SLIGHT RIGHT"),
    SHARP_LEFT("↙", "[SHARP L]", "SHARP LEFT"),
    SHARP_RIGHT("↘", "[SHARP R]", "SHARP RIGHT"),
    KEEP_LEFT("↖", "[KEEP L]", "KEEP LEFT"),
    KEEP_RIGHT("↗", "[KEEP R]", "KEEP RIGHT"),
    STRAIGHT("↑", "[^]", "STRAIGHT"),
    U_TURN_LEFT("↩", "[U-L]", "U-TURN"),
    U_TURN_RIGHT("↪", "[U-R]", "U-TURN"),
    ROUNDABOUT("↻", "[RND]", "ROUNDABOUT"),
    MERGE("⤴", "[MRG]", "MERGE"),
    EXIT("↗", "[EXIT]", "EXIT"),
    ARRIVE("◎", "[END]", "ARRIVED"),
    REROUTING("⟳", "[...]", "REROUTING"),
    UNKNOWN("▸", "[NAV]", "NAV");

    fun glyphFor(style: ArrowStyle): String = when (style) {
        ArrowStyle.UNICODE -> unicodeGlyph
        ArrowStyle.ASCII -> asciiTag
    }
}

enum class ArrowStyle(val label: String) {
    UNICODE("Unicode Arrows (← → ↑)"),
    ASCII("ASCII Tags ([L] [R] [^])")
}

enum class HudLayoutStyle(val label: String, val description: String) {
    COMPACT_ARROW("Compact HUD", "Arrow + distance + street in 2 clean lines"),
    LARGE_TURN_FOCUS("Turn Focus", "Bold maneuver cue + street + full ETA"),
    ULTRA_MINIMAL("Ultra Minimal", "Distance + street only — lowest clutter")
}

enum class TravelMode(val mapsParam: String, val label: String) {
    DRIVING("d", "Drive"),
    WALKING("w", "Walk"),
    CYCLING("b", "Bike")
}

data class NavInstruction(
    val maneuver: ManeuverType,
    val distanceText: String,
    val distanceMeters: Double?,
    val primaryInstruction: String,
    val secondaryText: String? = null,
    val etaSummary: String? = null,
    val isRerouting: Boolean = false,
    val isDemo: Boolean = false,
    val sourceSummary: String = "Google Maps",
    val timestampMs: Long = System.currentTimeMillis()
) {
    /**
     * Normalized key identifying the current step independent of countdown distance updates.
     */
    fun stepKey(): String {
        val cleanPrimary = primaryInstruction.lowercase()
            .replace(Regex("\\s+"), " ")
            .trim()
        return "${maneuver.name}|$cleanPrimary"
    }
}

data class NavHudFrame(
    val title: String,
    val summaryLine: String,
    val bodyLines: List<String>,
    val maneuver: ManeuverType,
    val distanceText: String,
    val etaSummary: String?
)

data class NavSettings(
    val forwardingEnabled: Boolean = true,
    val hudLayout: HudLayoutStyle = HudLayoutStyle.COMPACT_ARROW,
    val arrowStyle: ArrowStyle = ArrowStyle.UNICODE,
    val minPushIntervalSec: Int = 4,
    val approachAlertsEnabled: Boolean = true,
    val periodicEtaRefreshSec: Int = 90,
    val forceFreshAlert: Boolean = true,
    val autoClearOnEnd: Boolean = true,
    val includeEtaLine: Boolean = true,
    val useBitmapManeuverFallback: Boolean = true
)

data class RawMapsPayload(
    val title: String? = null,
    val text: String? = null,
    val subText: String? = null,
    val bigText: String? = null,
    val infoText: String? = null,
    val summaryText: String? = null,
    val textLines: List<String> = emptyList(),
    val remoteViewTexts: List<String> = emptyList(),
    val contentDescriptions: List<String> = emptyList(),
    val category: String? = null,
    val isOngoing: Boolean = false,
    val bitmapHint: ManeuverType = ManeuverType.UNKNOWN,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RawCaptureEntry(
    val timestampMs: Long,
    val summary: String,
    val parsedOk: Boolean,
    val details: String
)

data class NavLiveState(
    val listenerConnected: Boolean = false,
    val currentInstruction: NavInstruction? = null,
    val lastPushedFrame: NavHudFrame? = null,
    val lastPushReason: String? = null,
    val lastPushTimeMs: Long? = null,
    val pushCount: Int = 0,
    val isPaused: Boolean = false,
    val isDemoRunning: Boolean = false,
    val recentHistory: List<NavInstruction> = emptyList(),
    val rawCaptures: List<RawCaptureEntry> = emptyList()
)
