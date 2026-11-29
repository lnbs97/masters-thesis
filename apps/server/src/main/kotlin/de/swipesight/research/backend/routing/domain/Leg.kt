package de.swipesight.research.backend.routing.domain

// fromWaypointIndex null means this leg starts at the route's
// startLocation rather than a waypoint; toWaypointIndex null means it
// ends at endLocation. Both are non-null only for a waypoint-to-waypoint
// leg in the middle of the route.
data class Leg(
    val fromWaypointIndex: Int?,
    val toWaypointIndex: Int?,
    val distanceMeters: Double,
    val travelDurationMinutes: Int,
    val geometry: String? = null // encoded polyline from OSRM, for map rendering
)
