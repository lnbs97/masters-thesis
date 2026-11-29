package de.swipesight.research.backend.tripplanning.application

import de.swipesight.research.backend.poicatalog.application.PoiService
import de.swipesight.research.backend.recommendation.application.RecommendationService
import de.swipesight.research.backend.routing.application.MMR_LAMBDA
import de.swipesight.research.backend.routing.application.MMR_POOL_SIZE
import de.swipesight.research.backend.routing.application.RoutingService
import de.swipesight.research.backend.shared.TripConfiguration
import de.swipesight.research.backend.shared.UserProfileType
import de.swipesight.research.backend.tripplanning.domain.GeneratedRoute
import de.swipesight.research.backend.tripplanning.domain.GeneratedRouteRepository
import de.swipesight.research.backend.tripplanning.domain.RankingMethod
import de.swipesight.research.backend.tripplanning.domain.RecommendationTrace
import de.swipesight.research.backend.tripplanning.domain.TracedCandidate
import de.swipesight.research.backend.tripplanning.domain.toGeneratedRoute
import de.swipesight.research.backend.userprofiling.application.UserProfileService
import org.springframework.stereotype.Service

@Service
class TripPlanningService(
    private val poiService: PoiService,
    private val userProfileService: UserProfileService,
    private val recommendationService: RecommendationService,
    private val routingService: RoutingService,
    private val generatedRouteRepository: GeneratedRouteRepository
) {
    // Candidates (POI Catalog) -> user profile (User Profiling) -> ranking
    // (Recommendation) -> route (Routing). The route is stored, so the study
    // can reference the route of each block (see RouteResult).
    fun generateRoute(userId: String, profileType: UserProfileType, tripConfiguration: TripConfiguration): GeneratedRoute {
        val startedAt = System.nanoTime()
        val candidates = poiService.findNearbyPois(
            lat = tripConfiguration.latitude,
            lon = tripConfiguration.longitude,
            radiusMeters = tripConfiguration.radiusMeters
        )
        val userProfile = when (profileType) {
            // BASELINE study condition: no personalization, rank by popularity.
            UserProfileType.BASELINE -> null
            else -> userProfileService.getUserProfile(userId, profileType)
        }
        val rankedCandidates = if (userProfile == null) {
            recommendationService.rankByPopularity(candidates)
        } else {
            recommendationService.rankCandidates(candidates, userProfile)
        }
        val result = routingService.optimizeRoute(rankedCandidates, tripConfiguration)
        val generationMillis = (System.nanoTime() - startedAt) / 1_000_000
        val trace = RecommendationTrace(
            rankingMethod = if (userProfile == null) RankingMethod.POPULARITY else RankingMethod.COSINE_SIMILARITY,
            profileVector = userProfile?.values?.toList(),
            mmrLambda = MMR_LAMBDA,
            mmrPoolSize = MMR_POOL_SIZE,
            candidates = rankedCandidates.map { TracedCandidate(it.poi.id, it.score) },
            mmrSelectedPoiIds = result.mmrSelection.map { it.poi.id },
            visitedPoiIds = result.visited.map { it.poi.id },
            generationMillis = generationMillis
        )
        return generatedRouteRepository.save(result.route.toGeneratedRoute(userId, profileType, tripConfiguration, trace))
    }
}
