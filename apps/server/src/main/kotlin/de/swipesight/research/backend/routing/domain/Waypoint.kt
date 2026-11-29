package de.swipesight.research.backend.routing.domain

import java.time.Instant

data class Waypoint(
    val name: String,
    val photoUrl: String?,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    val estimatedArrival: Instant,
    val visitDurationMinutes: Int
)
