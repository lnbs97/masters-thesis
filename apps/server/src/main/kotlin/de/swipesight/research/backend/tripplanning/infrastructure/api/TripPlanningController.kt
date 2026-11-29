package de.swipesight.research.backend.tripplanning.infrastructure.api

import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.infrastructure.api.CurrentParticipant
import de.swipesight.research.backend.routing.domain.Leg
import de.swipesight.research.backend.routing.domain.Location
import de.swipesight.research.backend.shared.TransportMode
import de.swipesight.research.backend.shared.TripConfiguration
import de.swipesight.research.backend.shared.UserProfileType
import de.swipesight.research.backend.tripplanning.application.TripPlanningService
import de.swipesight.research.backend.tripplanning.domain.GeneratedRoute
import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

data class TripConfigurationRequest(
    val latitude: Double,
    val longitude: Double,
    @field:Positive val radiusMeters: Double,
    val transportMode: TransportMode,
    @field:Positive val durationMinutes: Int
) {
    fun toDomain(): TripConfiguration =
        TripConfiguration(latitude, longitude, radiusMeters, transportMode, durationMinutes)
}

data class GenerateRouteRequest(
    val profileType: UserProfileType,
    @field:Valid val tripConfiguration: TripConfigurationRequest
)

data class WaypointResponse(
    val name: String,
    val photo: String?,
    val description: String?,
    val latitude: Double,
    val longitude: Double,
    val estimatedArrival: Instant,
    val visitDurationMinutes: Int
)

data class LegResponse(
    val fromWaypointIndex: Int?,
    val toWaypointIndex: Int?,
    val distanceMeters: Double,
    val travelDurationMinutes: Int,
    val geometry: String?
)

data class LocationResponse(
    val latitude: Double,
    val longitude: Double
)

data class GenerateRouteResponse(
    val routeId: UUID,
    val waypoints: List<WaypointResponse>,
    val legs: List<LegResponse>,
    val startLocation: LocationResponse,
    val endLocation: LocationResponse,
    val startTime: Instant,
    val finishTime: Instant,
    val actualTripDurationMinutes: Int,
    val totalTripDistanceMeters: Double
)

private fun Location.toResponse(): LocationResponse = LocationResponse(latitude, longitude)

internal fun GeneratedRoute.toResponse(): GenerateRouteResponse = GenerateRouteResponse(
    routeId = checkNotNull(id) { "generated route was not persisted" },
    waypoints = waypoints.map {
        WaypointResponse(
            name = it.name,
            photo = it.photoUrl,
            description = it.description,
            latitude = it.latitude,
            longitude = it.longitude,
            estimatedArrival = it.estimatedArrival,
            visitDurationMinutes = it.visitDurationMinutes
        )
    },
    legs = legs.map {
        LegResponse(
            fromWaypointIndex = it.fromWaypointIndex,
            toWaypointIndex = it.toWaypointIndex,
            distanceMeters = it.distanceMeters,
            travelDurationMinutes = it.travelDurationMinutes,
            geometry = it.geometry
        )
    },
    startLocation = Location(startLatitude, startLongitude).toResponse(),
    endLocation = Location(endLatitude, endLongitude).toResponse(),
    startTime = startTime,
    finishTime = finishTime,
    actualTripDurationMinutes = actualDurationMinutes,
    totalTripDistanceMeters = totalDistanceMeters
)

@RestController
class TripPlanningController(
    private val tripPlanningService: TripPlanningService
) {
    // POST /api/trips - triggers the "Route generieren" Ablauf (candidate
    // lookup -> user profile -> ranking -> route optimization).
    @PostMapping("/api/trips")
    fun generateRoute(
        @CurrentParticipant participantId: ParticipantId,
        @Valid @RequestBody request: GenerateRouteRequest
    ): GenerateRouteResponse =
        tripPlanningService.generateRoute(
            userId = participantId.asUserId(),
            profileType = request.profileType,
            tripConfiguration = request.tripConfiguration.toDomain()
        ).toResponse()
}
