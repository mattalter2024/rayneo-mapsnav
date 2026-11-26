package com.rayneo.mapsnav

import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.RawMapsPayload
import com.rayneo.mapsnav.maps.MapsNavParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapsNavParserTest {

    @Test
    fun parsesStandardDistanceTitleAndInstructionText() {
        val payload = RawMapsPayload(
            title = "350 ft",
            text = "Turn right onto Main St",
            subText = "12 min · 3.4 mi · 10:42 AM",
            category = "navigation",
            isOngoing = true
        )

        val result = MapsNavParser.parse(payload)
        assertNotNull(result)
        assertEquals(ManeuverType.TURN_RIGHT, result!!.maneuver)
        assertEquals("350 ft", result.distanceText)
        assertTrue(result.distanceMeters!! in 105.0..108.0)
        assertEquals("Turn right onto Main St", result.primaryInstruction)
        assertEquals("12 min · 3.4 mi · 10:42 AM", result.etaSummary)
    }

    @Test
    fun parsesRemoteViewsOnlyNotificationAndFiltersButtons() {
        val payload = RawMapsPayload(
            remoteViewTexts = listOf(
                "0.4 mi",
                "At the roundabout, take the 2nd exit",
                "Onto Cesar Chavez St",
                "8 min · 2.1 mi · 10:50 AM",
                "Exit navigation",
                "Mute"
            ),
            isOngoing = true
        )

        val result = MapsNavParser.parse(payload)
        assertNotNull(result)
        assertEquals(ManeuverType.ROUNDABOUT, result!!.maneuver)
        assertEquals("0.4 mi", result.distanceText)
        assertEquals("At the roundabout, take the 2nd exit", result.primaryInstruction)
        assertEquals("Onto Cesar Chavez St", result.secondaryText)
        assertEquals("8 min · 2.1 mi · 10:50 AM", result.etaSummary)
    }

    @Test
    fun parsesCompoundTitleWithEmbeddedDistance() {
        val payload = RawMapsPayload(
            title = "500 ft · Congress Ave",
            text = "Toward W 6th St",
            subText = "5 min · 1.2 mi",
            bitmapHint = ManeuverType.TURN_LEFT,
            isOngoing = true
        )

        val result = MapsNavParser.parse(payload)
        assertNotNull(result)
        assertEquals(ManeuverType.TURN_LEFT, result!!.maneuver)
        assertEquals("500 ft", result.distanceText)
        assertEquals("Congress Ave", result.primaryInstruction)
        assertEquals("Toward W 6th St", result.secondaryText)
    }

    @Test
    fun usesContentDescriptionWhenStreetTextHasNoDirection() {
        val payload = RawMapsPayload(
            title = "200 m",
            text = "Oak Avenue",
            contentDescriptions = listOf("Sharp left"),
            category = "navigation",
            isOngoing = true
        )

        val result = MapsNavParser.parse(payload)
        assertNotNull(result)
        assertEquals(ManeuverType.SHARP_LEFT, result!!.maneuver)
        assertEquals("200 m", result.distanceText)
        assertEquals(200.0, result.distanceMeters!!, 0.1)
    }

    @Test
    fun detectsReroutingState() {
        val payload = RawMapsPayload(
            title = "Rerouting...",
            subText = "14 min · 4.0 mi",
            category = "navigation",
            isOngoing = true
        )

        val result = MapsNavParser.parse(payload)
        assertNotNull(result)
        assertTrue(result!!.isRerouting)
        assertEquals(ManeuverType.REROUTING, result.maneuver)
    }

    @Test
    fun ignoresNonNavigationPromoNotifications() {
        val payload = RawMapsPayload(
            title = "Rate your visit to Joe's Coffee",
            text = "Share your experience with others on Google Maps",
            isOngoing = false
        )

        val result = MapsNavParser.parse(payload)
        assertNull(result)
    }

    @Test
    fun detectsArrivalAndVariousManeuvers() {
        assertEquals(ManeuverType.U_TURN_LEFT, MapsNavParser.matchManeuverKeywords("Make a U-turn at 5th St"))
        assertEquals(ManeuverType.SLIGHT_RIGHT, MapsNavParser.matchManeuverKeywords("Slight right onto the ramp"))
        assertEquals(ManeuverType.KEEP_LEFT, MapsNavParser.matchManeuverKeywords("Keep left at the fork"))
        assertEquals(ManeuverType.MERGE, MapsNavParser.matchManeuverKeywords("Merge onto I-35 N"))
        assertEquals(ManeuverType.EXIT, MapsNavParser.matchManeuverKeywords("Take exit 234B"))
        assertEquals(ManeuverType.ARRIVE, MapsNavParser.matchManeuverKeywords("You have arrived at your destination"))
    }
}
