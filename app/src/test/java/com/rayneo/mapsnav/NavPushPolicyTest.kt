package com.rayneo.mapsnav

import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.NavSettings
import com.rayneo.mapsnav.glasses.NavPushPolicyEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavPushPolicyTest {

    private val defaultSettings = NavSettings(
        minPushIntervalSec = 5,
        approachAlertsEnabled = true,
        periodicEtaRefreshSec = 60
    )

    private fun makeStep(
        maneuver: ManeuverType = ManeuverType.TURN_RIGHT,
        distText: String = "0.5 mi",
        distMeters: Double? = 805.0,
        primary: String = "Turn right onto Main St",
        isRerouting: Boolean = false
    ) = NavInstruction(
        maneuver = maneuver,
        distanceText = distText,
        distanceMeters = distMeters,
        primaryInstruction = primary,
        isRerouting = isRerouting
    )

    @Test
    fun pushesFirstStepAndThrottlesMinorTicks() {
        val policy = NavPushPolicyEngine()
        val d1 = policy.evaluate(makeStep(distText = "0.6 mi", distMeters = 965.0), defaultSettings, nowMs = 1_000L)
        assertTrue(d1.shouldPush)

        // Same bucket, 1 second later -> should throttle
        val d2 = policy.evaluate(makeStep(distText = "0.55 mi", distMeters = 885.0), defaultSettings, nowMs = 2_000L)
        assertFalse(d2.shouldPush)
    }

    @Test
    fun pushesOnNewManeuverImmediatelyEvenInsideCooldown() {
        val policy = NavPushPolicyEngine()
        assertTrue(policy.evaluate(makeStep(primary = "Turn right onto Main St"), defaultSettings, nowMs = 1_000L).shouldPush)

        // 1 second later, brand new street -> must push immediately
        val d2 = policy.evaluate(
            makeStep(maneuver = ManeuverType.TURN_LEFT, primary = "Turn left onto Oak Ave"),
            defaultSettings,
            nowMs = 2_000L
        )
        assertTrue(d2.shouldPush)
    }

    @Test
    fun pushesWhenCrossingApproachDistanceMilestones() {
        val policy = NavPushPolicyEngine()
        // Start at 600 m (bucket: <=800)
        assertTrue(policy.evaluate(makeStep(distText = "600 m", distMeters = 600.0), defaultSettings, nowMs = 1_000L).shouldPush)

        // Cross into <=400 m after cooldown
        val d2 = policy.evaluate(makeStep(distText = "380 m", distMeters = 380.0), defaultSettings, nowMs = 7_000L)
        assertTrue(d2.shouldPush)

        // Stay in same bucket (350 m) -> throttle
        val d3 = policy.evaluate(makeStep(distText = "350 m", distMeters = 350.0), defaultSettings, nowMs = 13_000L)
        assertFalse(d3.shouldPush)

        // Final approach <= 45 m -> pushes even inside cooldown!
        val d4 = policy.evaluate(makeStep(distText = "120 ft", distMeters = 36.5), defaultSettings, nowMs = 14_000L)
        assertTrue(d4.shouldPush)
    }

    @Test
    fun pushesPeriodicEtaRefreshAfterInterval() {
        val policy = NavPushPolicyEngine()
        assertTrue(policy.evaluate(makeStep(distText = "5 mi", distMeters = 8000.0), defaultSettings, nowMs = 0L).shouldPush)

        // 30s later, same far bucket -> skip
        assertFalse(policy.evaluate(makeStep(distText = "4.5 mi", distMeters = 7200.0), defaultSettings, nowMs = 30_000L).shouldPush)

        // 65s later -> periodic ETA refresh triggers
        assertTrue(policy.evaluate(makeStep(distText = "4.0 mi", distMeters = 6400.0), defaultSettings, nowMs = 65_000L).shouldPush)
    }

    @Test
    fun pushesArrivalOnce() {
        val policy = NavPushPolicyEngine()
        assertTrue(policy.evaluate(makeStep(), defaultSettings, nowMs = 1_000L).shouldPush)

        val arrive = makeStep(maneuver = ManeuverType.ARRIVE, distText = "Now", distMeters = 0.0, primary = "Arrived")
        assertTrue(policy.evaluate(arrive, defaultSettings, nowMs = 2_000L).shouldPush)
        assertFalse(policy.evaluate(arrive, defaultSettings, nowMs = 3_000L).shouldPush)
    }
}
