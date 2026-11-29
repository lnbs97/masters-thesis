package de.swipesight.research.backend.routing.domain

import java.time.Instant

data class Route(
    val waypoints: List<Waypoint>,
    val legs: List<Leg>,
    // Circular by default: endLocation equals startLocation, since the
    // route always returns to where the trip began (see RouteOptimizer).
    val startLocation: Location,
    val endLocation: Location,
    val startTime: Instant,
    val finishTime: Instant,
    val actualDurationMinutes: Int,
    val totalDistanceMeters: Double
)
