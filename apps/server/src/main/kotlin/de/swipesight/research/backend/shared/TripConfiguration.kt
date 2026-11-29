package de.swipesight.research.backend.shared

// Standort, Radius, Verkehrsmittel und Dauer for one "Route generieren"
// request - drives both the POI Catalog candidate lookup (location +
// radius) and the Routing step (transportMode + durationMinutes). Lives
// in shared because both Trip Planning (orchestration) and Routing
// (route optimization) depend on it.
data class TripConfiguration(
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val transportMode: TransportMode,
    val durationMinutes: Int
)
