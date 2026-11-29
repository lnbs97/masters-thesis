package de.swipesight.research.backend.poicatalog.infrastructure.api

import de.swipesight.research.backend.poicatalog.application.PoiService
import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.poicatalog.domain.PoiRepository
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

// Deliberately separate from the Poi JPA entity - never return the
// aggregate itself over REST. Metadata plus the single lead photo (used by
// the swipe deck); no vectors, no full photo set.
data class PoiSummaryResponse(
    val id: String,
    val displayName: String?,
    val category: PoiCategory,
    val latitude: Double,
    val longitude: Double,
    val popularityScore: Double,
    val visitDurationMinutes: Int?,
    val description: String?,
    val photoUrl: String?,
    val photoAttribution: String?
)

private fun Poi.toSummaryResponse(): PoiSummaryResponse? {
    // A POI without a location can't be placed on the map or included in a
    // radius query result in any meaningful way - filtered out rather than
    // returned with fake/zero coordinates.
    val position = location?.position ?: return null
    val leadPhoto = photos.firstOrNull()
    return PoiSummaryResponse(
        id = id,
        displayName = displayName,
        category = category,
        latitude = position.lat,
        longitude = position.lon,
        popularityScore = popularityScore,
        visitDurationMinutes = visitDurationMinutes,
        description = description,
        photoUrl = leadPhoto?.url,
        photoAttribution = leadPhoto?.attribution
    )
}

@RestController
class PoiController(
    private val poiRepository: PoiRepository,
    private val poiService: PoiService
) {
    // GET /api/pois?lat=51.22...&lon=6.77...&radiusMeters=5000
    @GetMapping("/api/pois")
    fun findNearby(
        @RequestParam lat: Double,
        @RequestParam lon: Double,
        @RequestParam(defaultValue = "5000") radiusMeters: Double
    ): List<PoiSummaryResponse> =
        poiRepository.findWithinRadius(lat, lon, radiusMeters).mapNotNull { it.toSummaryResponse() }

    // GET /api/pois/swipe-deck?lat=51.22...&lon=6.77...&radiusMeters=5000
    // Deterministic, popularity-weighted and diversified (MMR) - identical for
    // every request with the same parameters, in swipe order.
    @GetMapping("/api/pois/swipe-deck")
    fun swipeDeck(
        @RequestParam lat: Double,
        @RequestParam lon: Double,
        @RequestParam(defaultValue = "5000") radiusMeters: Double
    ): List<PoiSummaryResponse> =
        poiService.buildSwipeDeck(lat, lon, radiusMeters).mapNotNull { it.toSummaryResponse() }
}
