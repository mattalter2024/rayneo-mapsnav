package com.rayneo.mapsnav.maps

import com.rayneo.mapsnav.data.ManeuverType
import com.rayneo.mapsnav.data.NavInstruction

object DemoRouteSimulator {

    fun sampleRoute(): List<NavInstruction> = listOf(
        NavInstruction(
            maneuver = ManeuverType.STRAIGHT,
            distanceText = "0.4 mi",
            distanceMeters = 643.7,
            primaryInstruction = "Head north on Congress Ave",
            secondaryText = "Toward W 6th St",
            etaSummary = "9 min · 2.8 mi · 10:42 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.TURN_RIGHT,
            distanceText = "500 ft",
            distanceMeters = 152.4,
            primaryInstruction = "Turn right onto W 6th St",
            secondaryText = "Use right lane",
            etaSummary = "8 min · 2.4 mi · 10:42 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.TURN_RIGHT,
            distanceText = "150 ft",
            distanceMeters = 45.7,
            primaryInstruction = "Turn right onto W 6th St",
            secondaryText = "Then slight left onto Red River St",
            etaSummary = "8 min · 2.3 mi · 10:42 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.ROUNDABOUT,
            distanceText = "0.2 mi",
            distanceMeters = 321.8,
            primaryInstruction = "At roundabout, take 2nd exit",
            secondaryText = "Onto Cesar Chavez St",
            etaSummary = "6 min · 1.7 mi · 10:42 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.MERGE,
            distanceText = "400 ft",
            distanceMeters = 121.9,
            primaryInstruction = "Merge onto I-35 North",
            secondaryText = "Stay in center lane",
            etaSummary = "4 min · 1.2 mi · 10:42 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.EXIT,
            distanceText = "0.2 mi",
            distanceMeters = 321.8,
            primaryInstruction = "Take exit 234B toward Downtown",
            secondaryText = "Keep right at the fork",
            etaSummary = "2 min · 0.4 mi · 10:41 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.TURN_LEFT,
            distanceText = "120 ft",
            distanceMeters = 36.5,
            primaryInstruction = "Turn left onto Brazos St",
            secondaryText = "Destination will be on the right",
            etaSummary = "1 min · 0.1 mi · 10:41 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        ),
        NavInstruction(
            maneuver = ManeuverType.ARRIVE,
            distanceText = "Now",
            distanceMeters = 0.0,
            primaryInstruction = "Arrived at Destination",
            secondaryText = "Brazos St — on your right",
            etaSummary = "Arrived · 10:41 AM",
            isDemo = true,
            sourceSummary = "Demo Route"
        )
    )
}
