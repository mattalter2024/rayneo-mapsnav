package com.rayneo.mapsnav.maps

import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.RawMapsPayload

object MapsNavParser {

    private val UI_NOISE_EXACT = setOf(
        "exit navigation",
        "exit",
        "mute",
        "unmute",
        "google maps",
        "maps",
        "navigation",
        "navigate",
        "dismiss",
        "re-center",
        "recenter",
        "search along route",
        "show route overview",
        "directions",
        "overview",
        "audio",
        "sound"
    )

    private val NON_NAV_PROMO_HINTS = listOf(
        "rate your visit",
        "review your visit",
        "share your experience",
        "downloaded offline",
        "offline map",
        "your timeline",
        "local guides",
        "photos got",
        "views on google maps",
        "answer quick questions",
        "know this place"
    )

    // Matches e.g. "350 ft", "0.4 mi", "1,200 ft", "250 m", "1.5 km", "100 yd"
    private val DISTANCE_REGEX = Regex(
        """(?i)(?:\bin\s+)?(\d{1,4}(?:[.,]\d{1,2})?)\s*(ft|feet|mi|miles?|m|meters?|km|kilometers?|yd|yards?)\b"""
    )

    // Matches ETA / remaining trip strings like "12 min · 3.4 mi · 10:42 AM" or "1 hr 15 min (54 mi)"
    private val ETA_REGEX = Regex(
        """(?i)(\b\d+\s*(?:hr|hrs|h|min|mins)\b|\bETA\b|\barrive\b|\b\d{1,2}:\d{2}\s*(?:AM|PM)?\b|\bremaining\b)"""
    )

    private val TURN_SIGNAL_REGEX = Regex(
        """(?i)\b(turn|left|right|head|continue|keep|merge|exit|roundabout|u-turn|uturn|rerouting|destination|arrived|arrive|ramp|fork|toward|onto|stay on)\b"""
    )

    fun parse(payload: RawMapsPayload): NavInstruction? {
        val rawSegments = collectCleanSegments(payload)
        if (rawSegments.isEmpty()) return null

        val joinedLower = rawSegments.joinToString(" ").lowercase()
        if (NON_NAV_PROMO_HINTS.any { joinedLower.contains(it) }) {
            return null
        }

        val hasDistance = rawSegments.any { DISTANCE_REGEX.containsMatchIn(it) }
        val hasEta = rawSegments.any { ETA_REGEX.containsMatchIn(it) }
        val hasTurnSignal = rawSegments.any { TURN_SIGNAL_REGEX.containsMatchIn(it) } ||
            payload.contentDescriptions.any { TURN_SIGNAL_REGEX.containsMatchIn(it) }
        val isNavigationCategory = payload.category.equals("navigation", ignoreCase = true)

        if (!isNavigationCategory && !payload.isOngoing && !hasDistance && !hasTurnSignal) {
            return null
        }
        if (!isNavigationCategory && !hasDistance && !hasEta && !hasTurnSignal) {
            return null
        }

        // Handle rerouting state immediately
        if (joinedLower.contains("rerouting") || joinedLower.contains("finding best route") || joinedLower.contains("searching for gps")) {
            val eta = rawSegments.firstOrNull { isLikelyEtaSegment(it) }
            return NavInstruction(
                maneuver = ManeuverType.REROUTING,
                distanceText = "...",
                distanceMeters = null,
                primaryInstruction = if (joinedLower.contains("searching for gps")) "Searching for GPS" else "Rerouting...",
                secondaryText = null,
                etaSummary = eta,
                isRerouting = true,
                sourceSummary = sourceSummary(payload),
                timestampMs = payload.timestampMs
            )
        }

        // Partition segments into ETA, standalone distance, and maneuver/street lines
        var etaSummary: String? = null
        var distanceText = ""
        var distanceMeters: Double? = null
        val instructionCandidates = mutableListOf<String>()

        for (seg in rawSegments) {
            if (etaSummary == null && isLikelyEtaSegment(seg)) {
                etaSummary = normalizeSeparators(seg)
                continue
            }

            if (isPureDistanceSegment(seg)) {
                if (distanceText.isEmpty()) {
                    val match = DISTANCE_REGEX.find(seg)
                    if (match != null) {
                        distanceText = formatMatchedDistance(match)
                        distanceMeters = parseDistanceMeters(match)
                    }
                }
                continue
            }

            // Check if segment has a leading or trailing distance separated by middot / dash / "in"
            val cleaned = extractEmbeddedDistanceIfPresent(seg)
            if (distanceText.isEmpty() && cleaned.distanceText != null) {
                distanceText = cleaned.distanceText
                distanceMeters = cleaned.distanceMeters
            }
            if (cleaned.remainingText.isNotBlank() && !isUiNoise(cleaned.remainingText)) {
                instructionCandidates.add(cleaned.remainingText)
            }
        }

        // Fallback if subText held ETA or instruction
        if (etaSummary == null && !payload.subText.isNullOrBlank()) {
            val sub = payload.subText.trim()
            if (!isUiNoise(sub)) {
                etaSummary = normalizeSeparators(sub)
            }
        }

        val primary = instructionCandidates.firstOrNull()
            ?: rawSegments.firstOrNull { !isLikelyEtaSegment(it) && !isPureDistanceSegment(it) }
            ?: if (distanceText.isNotBlank()) "Continue ahead" else return null

        val secondary = instructionCandidates.drop(1)
            .firstOrNull { !it.equals(primary, ignoreCase = true) && !it.equals(etaSummary, ignoreCase = true) }

        val maneuver = detectManeuver(
            primary = primary,
            secondary = secondary,
            descriptions = payload.contentDescriptions,
            allSegments = rawSegments,
            bitmapHint = payload.bitmapHint
        )

        val finalDistance = when {
            distanceText.isNotBlank() -> distanceText
            maneuver == ManeuverType.ARRIVE -> "Now"
            else -> ""
        }

        return NavInstruction(
            maneuver = maneuver,
            distanceText = finalDistance,
            distanceMeters = distanceMeters,
            primaryInstruction = primary,
            secondaryText = secondary,
            etaSummary = etaSummary,
            isRerouting = false,
            sourceSummary = sourceSummary(payload),
            timestampMs = payload.timestampMs
        )
    }

    internal fun parseDistanceMeters(text: String): Double? {
        val match = DISTANCE_REGEX.find(text) ?: return null
        return parseDistanceMeters(match)
    }

    private fun parseDistanceMeters(match: MatchResult): Double? {
        val rawNum = match.groupValues[1].replace(",", "")
        val value = rawNum.toDoubleOrNull() ?: return null
        return when (match.groupValues[2].lowercase()) {
            "ft", "feet" -> value * 0.3048
            "yd", "yards", "yard" -> value * 0.9144
            "mi", "mile", "miles" -> value * 1609.344
            "km", "kilometer", "kilometers" -> value * 1000.0
            "m", "meter", "meters" -> value
            else -> null
        }
    }

    private fun formatMatchedDistance(match: MatchResult): String {
        val num = match.groupValues[1]
        val unit = when (match.groupValues[2].lowercase()) {
            "feet" -> "ft"
            "miles", "mile" -> "mi"
            "meters", "meter" -> "m"
            "kilometers", "kilometer" -> "km"
            "yards", "yard" -> "yd"
            else -> match.groupValues[2].lowercase()
        }
        return "$num $unit"
    }

    private fun collectCleanSegments(payload: RawMapsPayload): List<String> {
        val ordered = LinkedHashSet<String>()

        fun addSplit(raw: String?) {
            if (raw.isNullOrBlank()) return
            raw.split('\n')
                .map { it.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim() }
                .filter { it.isNotBlank() && !isUiNoise(it) }
                .forEach { ordered.add(it) }
        }

        addSplit(payload.title)
        addSplit(payload.text)
        addSplit(payload.bigText)
        payload.textLines.forEach { addSplit(it) }
        addSplit(payload.subText)
        addSplit(payload.infoText)
        addSplit(payload.summaryText)
        payload.remoteViewTexts.forEach { addSplit(it) }

        return ordered.toList()
    }

    private fun isUiNoise(text: String): Boolean {
        val normalized = text.lowercase().trim()
        if (normalized.isEmpty()) return true
        return normalized in UI_NOISE_EXACT
    }

    private fun isPureDistanceSegment(text: String): Boolean {
        val trimmed = text.trim()
        val match = DISTANCE_REGEX.matchEntire(trimmed)
        if (match != null) return true
        // Also handle "Then 200 ft" or "In 350 ft"
        val cleaned = trimmed.replace(Regex("(?i)^(in|after|then)\\s+"), "")
        return DISTANCE_REGEX.matchEntire(cleaned) != null
    }

    private fun isLikelyEtaSegment(text: String): Boolean {
        val trimmed = text.trim()
        if (TURN_SIGNAL_REGEX.containsMatchIn(trimmed) && !trimmed.contains("arrive", ignoreCase = true)) {
            return false
        }
        return ETA_REGEX.containsMatchIn(trimmed)
    }

    private data class SplitDistanceResult(
        val distanceText: String?,
        val distanceMeters: Double?,
        val remainingText: String
    )

    private fun extractEmbeddedDistanceIfPresent(segment: String): SplitDistanceResult {
        // Check middot/bullet/pipe separated compound lines like "350 ft · Main St" or "Main St · 350 ft"
        val parts = segment.split(Regex("""\s*[·•|–—]\s*"""))
        if (parts.size >= 2) {
            val distIndex = parts.indexOfFirst { isPureDistanceSegment(it) }
            if (distIndex >= 0) {
                val match = DISTANCE_REGEX.find(parts[distIndex])
                val rest = parts.filterIndexed { i, _ -> i != distIndex }
                    .filter { !isUiNoise(it) }
                    .joinToString(" · ")
                return SplitDistanceResult(
                    distanceText = match?.let { formatMatchedDistance(it) },
                    distanceMeters = match?.let { parseDistanceMeters(it) },
                    remainingText = rest
                )
            }
        }

        // Check leading "In 350 ft, turn right onto Main St" or "350 ft - Turn right"
        val leadingRegex = Regex(
            """(?i)^(?:in\s+)?(\d{1,4}(?:[.,]\d{1,2})?\s*(?:ft|feet|mi|miles?|m|meters?|km|kilometers?|yd|yards?))[\s,:\-–—]+(.+)$"""
        )
        val leadingMatch = leadingRegex.find(segment)
        if (leadingMatch != null) {
            val distPart = leadingMatch.groupValues[1]
            val rest = leadingMatch.groupValues[2].trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            val dm = DISTANCE_REGEX.find(distPart)
            return SplitDistanceResult(
                distanceText = dm?.let { formatMatchedDistance(it) },
                distanceMeters = dm?.let { parseDistanceMeters(it) },
                remainingText = rest
            )
        }

        return SplitDistanceResult(null, null, segment)
    }

    private fun detectManeuver(
        primary: String,
        secondary: String?,
        descriptions: List<String>,
        allSegments: List<String>,
        bitmapHint: ManeuverType
    ): ManeuverType {
        // Priority 1: primary instruction & content descriptions (most specific)
        val highPrioritySources = listOfNotNull(primary, secondary) + descriptions
        for (source in highPrioritySources) {
            val matched = matchManeuverKeywords(source)
            if (matched != ManeuverType.UNKNOWN) return matched
        }

        // Priority 2: any other non-ETA text segment
        for (seg in allSegments) {
            if (!isLikelyEtaSegment(seg)) {
                val matched = matchManeuverKeywords(seg)
                if (matched != ManeuverType.UNKNOWN) return matched
            }
        }

        // Priority 3: maneuver icon bitmap heuristic (when Google Maps only puts street name in text)
        if (bitmapHint != ManeuverType.UNKNOWN) {
            return bitmapHint
        }

        return ManeuverType.STRAIGHT
    }

    internal fun matchManeuverKeywords(text: String): ManeuverType {
        val lower = text.lowercase()
        return when {
            lower.contains("rerouting") -> ManeuverType.REROUTING
            lower.contains("destination") || lower.contains("you have arrived") ||
                lower.contains("arrived at") || lower.startsWith("arrive") -> ManeuverType.ARRIVE
            lower.contains("roundabout") || lower.contains("traffic circle") || lower.contains("rotary") -> ManeuverType.ROUNDABOUT
            Regex("""\bu[\s-]?turn\b""").containsMatchIn(lower) || lower.contains("make a u") -> {
                if (lower.contains("right")) ManeuverType.U_TURN_RIGHT else ManeuverType.U_TURN_LEFT
            }
            lower.contains("sharp left") -> ManeuverType.SHARP_LEFT
            lower.contains("sharp right") -> ManeuverType.SHARP_RIGHT
            lower.contains("slight left") || lower.contains("bear left") -> ManeuverType.SLIGHT_LEFT
            lower.contains("slight right") || lower.contains("bear right") -> ManeuverType.SLIGHT_RIGHT
            lower.contains("keep left") || lower.contains("stay left") || lower.contains("fork left") -> ManeuverType.KEEP_LEFT
            lower.contains("keep right") || lower.contains("stay right") || lower.contains("fork right") -> ManeuverType.KEEP_RIGHT
            lower.contains("turn left") || Regex("""\bleft\b""").containsMatchIn(lower) -> ManeuverType.TURN_LEFT
            lower.contains("turn right") || Regex("""\bright\b""").containsMatchIn(lower) -> ManeuverType.TURN_RIGHT
            lower.contains("merge") -> ManeuverType.MERGE
            Regex("""\b(take\s+)?exit\b|\bramp\b""").containsMatchIn(lower) -> ManeuverType.EXIT
            lower.contains("continue") || lower.contains("straight") ||
                Regex("""\bhead\s+(north|south|east|west|northeast|northwest|southeast|southwest)\b""").containsMatchIn(lower) ||
                lower.contains("stay on") -> ManeuverType.STRAIGHT
            else -> ManeuverType.UNKNOWN
        }
    }

    private fun normalizeSeparators(text: String): String {
        return text.replace(Regex("""\s*[·•]\s*"""), " · ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun sourceSummary(payload: RawMapsPayload): String {
        val hasExtras = !payload.title.isNullOrBlank() || !payload.text.isNullOrBlank()
        val hasRemote = payload.remoteViewTexts.isNotEmpty()
        return when {
            hasExtras && hasRemote -> "Maps (Extras + View)"
            hasRemote -> "Maps (RemoteView)"
            else -> "Google Maps"
        }
    }
}
