package com.rayneo.mapsnav.glasses

import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.NavSettings

data class PushDecision(
    val shouldPush: Boolean,
    val reason: String
)

/**
 * Decides when a Google Maps update warrants pushing a fresh HUD card to RayNeo iO.
 * Prevents flooding Bluetooth/RayNeo AI with every-second distance ticks while guaranteeing
 * immediate alerts on new maneuvers, approach distance milestones, rerouting, and arrival.
 */
class NavPushPolicyEngine {

    companion object {
        // Descending approach thresholds in meters (~1mi, ~0.5mi, ~0.25mi, ~650ft, ~330ft, ~150ft, ~65ft)
        val APPROACH_THRESHOLDS_METERS = listOf(1600.0, 800.0, 400.0, 200.0, 100.0, 45.0, 20.0)
        private const val FINAL_APPROACH_METERS = 60.0
    }

    private var lastStepKey: String? = null
    private var lastPushedBucket: Int? = null
    private var lastPushTimeMs: Long = 0L
    private var lastWasRerouting: Boolean = false
    private var lastWasArrived: Boolean = false

    @Synchronized
    fun reset() {
        lastStepKey = null
        lastPushedBucket = null
        lastPushTimeMs = 0L
        lastWasRerouting = false
        lastWasArrived = false
    }

    @Synchronized
    fun evaluate(
        instruction: NavInstruction,
        settings: NavSettings,
        nowMs: Long = instruction.timestampMs
    ): PushDecision {
        val stepKey = instruction.stepKey()
        val currentBucket = bucketFor(instruction.distanceMeters)
        val elapsedMs = nowMs - lastPushTimeMs
        val minIntervalMs = settings.minPushIntervalSec.coerceAtLeast(1) * 1000L

        // 1. First instruction in session
        if (lastStepKey == null) {
            recordPushed(stepKey, currentBucket, nowMs, instruction)
            return PushDecision(true, "Navigation started")
        }

        // 2. Arrival cue (push once when arriving)
        if (instruction.maneuver == ManeuverType.ARRIVE) {
            if (!lastWasArrived) {
                recordPushed(stepKey, currentBucket, nowMs, instruction)
                return PushDecision(true, "Destination reached")
            }
            return PushDecision(false, "Arrival already pushed")
        }

        // 3. Rerouting transition
        if (instruction.isRerouting) {
            if (!lastWasRerouting) {
                recordPushed(stepKey, currentBucket, nowMs, instruction)
                return PushDecision(true, "Rerouting")
            }
            return PushDecision(false, "Already rerouting")
        }

        // 4. New turn / street / maneuver change -> push immediately
        if (stepKey != lastStepKey || lastWasRerouting) {
            recordPushed(stepKey, currentBucket, nowMs, instruction)
            return PushDecision(true, "New maneuver")
        }

        // 5. Approach milestone crossed (getting closer to the same turn)
        if (settings.approachAlertsEnabled && currentBucket != null) {
            val prevBucket = lastPushedBucket
            val crossedCloserBucket = prevBucket == null || currentBucket > prevBucket
            if (crossedCloserBucket) {
                val isFinalApproach = (instruction.distanceMeters ?: Double.MAX_VALUE) <= FINAL_APPROACH_METERS
                if (elapsedMs >= minIntervalMs || isFinalApproach) {
                    recordPushed(stepKey, currentBucket, nowMs, instruction)
                    val label = instruction.distanceText.ifBlank { "approaching" }
                    return PushDecision(true, "Approach alert ($label)")
                }
            }
        }

        // 6. Optional periodic ETA refresh on long stretches
        if (settings.periodicEtaRefreshSec > 0 && elapsedMs >= settings.periodicEtaRefreshSec * 1000L) {
            recordPushed(stepKey, currentBucket, nowMs, instruction)
            return PushDecision(true, "Periodic ETA refresh")
        }

        return PushDecision(false, "Throttled (same step)")
    }

    private fun recordPushed(
        stepKey: String,
        bucket: Int?,
        nowMs: Long,
        instruction: NavInstruction
    ) {
        lastStepKey = stepKey
        lastPushedBucket = bucket
        lastPushTimeMs = nowMs
        lastWasRerouting = instruction.isRerouting
        lastWasArrived = instruction.maneuver == ManeuverType.ARRIVE
    }

    /**
     * Higher bucket index means closer to the turn.
     */
    internal fun bucketFor(distanceMeters: Double?): Int? {
        if (distanceMeters == null) return null
        var bucket = 0
        for (threshold in APPROACH_THRESHOLDS_METERS) {
            if (distanceMeters <= threshold) {
                bucket++
            }
        }
        return bucket
    }
}

object NavPushPolicy {
    private val engine = NavPushPolicyEngine()

    fun reset() = engine.reset()

    fun evaluate(
        instruction: NavInstruction,
        settings: NavSettings,
        nowMs: Long = instruction.timestampMs
    ): PushDecision = engine.evaluate(instruction, settings, nowMs)
}
