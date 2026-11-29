package de.swipesight.research.backend.poicatalog.application

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiRepository
import de.swipesight.research.backend.poicatalog.domain.SwipeDeckSelector
import org.springframework.stereotype.Service

@Service
class PoiService(
    private val poiRepository: PoiRepository
) {
    fun findNearbyPois(lat: Double, lon: Double, radiusMeters: Double): List<Poi> =
        poiRepository.findWithinRadius(lat, lon, radiusMeters).filter { it.location != null }

    // The same deck for every participant: all POIs in the radius, diversified
    // by MMR on the item embedding and weighted by popularity.
    fun buildSwipeDeck(lat: Double, lon: Double, radiusMeters: Double): List<Poi> =
        SwipeDeckSelector.select(findNearbyPois(lat, lon, radiusMeters), SWIPE_DECK_SIZE, MMR_LAMBDA)

    companion object {
        const val SWIPE_DECK_SIZE = 30
        const val MMR_LAMBDA = 0.6
    }
}
