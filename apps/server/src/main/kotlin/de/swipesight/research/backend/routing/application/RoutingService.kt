package de.swipesight.research.backend.routing.application

import de.swipesight.research.backend.recommendation.domain.RankedCandidate
import de.swipesight.research.backend.routing.domain.Leg
import de.swipesight.research.backend.routing.domain.Location
import de.swipesight.research.backend.routing.domain.Route
import de.swipesight.research.backend.routing.domain.RoutingResult
import de.swipesight.research.backend.routing.domain.Waypoint
import de.swipesight.research.backend.routing.infrastructure.optimization.RouteOptimizer
import de.swipesight.research.backend.routing.infrastructure.osrm.OsrmClient
import de.swipesight.research.backend.shared.TripConfiguration
import de.swipesight.research.backend.shared.minMaxNormalize
import org.springframework.stereotype.Service
import java.time.Instant
import kotlin.math.roundToInt

internal const val MMR_POOL_SIZE = 50
private const val DEFAULT_VISIT_DURATION_MINUTES = 30
private const val DEPOT = 0

// The skip penalty scales with the longest visit duration among the
// candidates, so that a perfect match (score 1.0) outweighs its own visit plus
// a detour. Too small a scale visits nothing, too large a scale includes every
// candidate with a positive score.
private const val VISIT_DURATION_HEADROOM_FACTOR = 2L

// Weight of relevance against redundancy in selectByMmr (1.0 = plain top-k).
internal const val MMR_LAMBDA = 0.7

// Maximal Marginal Relevance: greedily picks up to `count` candidates that
// are relevant but not too similar to the ones already picked, since the best
// matches tend to be near-duplicates in embedding space.
internal fun selectByMmr(rankedCandidates: List<RankedCandidate>, count: Int): List<RankedCandidate> {
    if (rankedCandidates.isEmpty()) return emptyList()
    val remaining = rankedCandidates.toMutableList()
    val selected = mutableListOf<RankedCandidate>()

    val mostRelevant = remaining.maxBy { it.score }
    selected += mostRelevant
    remaining -= mostRelevant

    while (selected.size < count && remaining.isNotEmpty()) {
        val next = remaining.maxBy { candidate ->
            val redundancy = selected.maxOf { candidate.poi.itemEmbedding.cosineSimilarity(it.poi.itemEmbedding) }
            MMR_LAMBDA * candidate.score - (1 - MMR_LAMBDA) * redundancy
        }
        selected += next
        remaining -= next
    }
    return selected
}

@Service
class RoutingService(
    private val osrmClient: OsrmClient,
    private val routeOptimizer: RouteOptimizer
) {
    // Node 0 (DEPOT) is the start location, nodes 1..n the MMR selection. The
    // result also carries the selection and the visited candidates for the trace.
    fun optimizeRoute(rankedCandidates: List<RankedCandidate>, tripConfiguration: TripConfiguration): RoutingResult {
        val startLocation = Location(tripConfiguration.latitude, tripConfiguration.longitude)
        val topCandidates = selectByMmr(rankedCandidates, MMR_POOL_SIZE)
        if (topCandidates.isEmpty()) {
            return RoutingResult(emptyRoute(startLocation), emptyList(), emptyList())
        }

        val locations = listOf(tripConfiguration.latitude to tripConfiguration.longitude) +
            topCandidates.map {
                // PoiCandidateService already filters out POIs without a
                // location before they ever become candidates.
                val position = it.poi.location!!.position
                position.lat to position.lon
            }
        val distanceMatrix = osrmClient.distanceMatrix(tripConfiguration.transportMode, locations)

        val visitDurationsSeconds = listOf(0L) + topCandidates.map { visitDurationSeconds(it) }
        // Normalized over exactly the set the optimizer chooses from, so the
        // score spread is meaningful even though raw cosine similarities are
        // compressed into a narrow, always-positive band.
        val scores = listOf(0.0) + minMaxNormalize(topCandidates.map { it.score })

        val longestVisitSeconds = topCandidates.maxOf { visitDurationSeconds(it) }
        val solution = routeOptimizer.solve(
            distanceMatrix = distanceMatrix,
            visitDurationsSeconds = visitDurationsSeconds,
            scores = scores,
            maxTotalDurationSeconds = tripConfiguration.durationMinutes * 60L,
            scoreScale = longestVisitSeconds * VISIT_DURATION_HEADROOM_FACTOR
        )

        val visitedPoiNodes = solution.visitedNodes.drop(1) // excludes the depot (trip start)
        if (visitedPoiNodes.isEmpty()) {
            return RoutingResult(emptyRoute(startLocation), topCandidates, emptyList())
        }

        val startTime = Instant.now()
        var elapsedSeconds = 0L
        var previousNode = DEPOT
        val waypoints = visitedPoiNodes.map { node ->
            elapsedSeconds += distanceMatrix.durationsSeconds[previousNode][node].toLong()
            val arrival = startTime.plusSeconds(elapsedSeconds)
            elapsedSeconds += visitDurationsSeconds[node]
            previousNode = node

            val candidate = topCandidates[node - 1]
            val position = candidate.poi.location!!.position
            Waypoint(
                name = candidate.poi.displayName ?: candidate.poi.id,
                photoUrl = candidate.poi.photos.firstOrNull()?.url,
                description = candidate.poi.description,
                latitude = position.lat,
                longitude = position.lon,
                estimatedArrival = arrival,
                visitDurationMinutes = (visitDurationsSeconds[node] / 60).toInt()
            )
        }

        fun legBetween(fromWaypointIndex: Int?, toWaypointIndex: Int?, fromNode: Int, toNode: Int) = Leg(
            fromWaypointIndex = fromWaypointIndex,
            toWaypointIndex = toWaypointIndex,
            distanceMeters = distanceMatrix.distancesMeters[fromNode][toNode],
            travelDurationMinutes = (distanceMatrix.durationsSeconds[fromNode][toNode] / 60).roundToInt(),
            geometry = osrmClient.routeGeometry(tripConfiguration.transportMode, locations[fromNode], locations[toNode])
        )

        // Legs cover the whole loop: start location -> first waypoint,
        // waypoint-to-waypoint in between, and last waypoint -> end
        // location (== startLocation, since the route is circular).
        val firstNode = visitedPoiNodes.first()
        val lastNode = visitedPoiNodes.last()
        val legs = buildList {
            add(legBetween(fromWaypointIndex = null, toWaypointIndex = 0, fromNode = DEPOT, toNode = firstNode))
            addAll(
                visitedPoiNodes.zipWithNext().mapIndexed { index, (fromNode, toNode) ->
                    legBetween(fromWaypointIndex = index, toWaypointIndex = index + 1, fromNode = fromNode, toNode = toNode)
                }
            )
            add(legBetween(fromWaypointIndex = waypoints.lastIndex, toWaypointIndex = null, fromNode = lastNode, toNode = DEPOT))
        }

        val totalDistanceMeters = legs.sumOf { it.distanceMeters }
        // Circular by default: travel back from the last waypoint to the
        // start location - already reflected in the last leg above.
        elapsedSeconds += distanceMatrix.durationsSeconds[lastNode][DEPOT].toLong()

        val route = Route(
            waypoints = waypoints,
            legs = legs,
            startLocation = startLocation,
            endLocation = startLocation,
            startTime = startTime,
            finishTime = startTime.plusSeconds(elapsedSeconds),
            actualDurationMinutes = (elapsedSeconds / 60).toInt(),
            totalDistanceMeters = totalDistanceMeters
        )
        return RoutingResult(route, topCandidates, visitedPoiNodes.map { topCandidates[it - 1] })
    }

    private fun visitDurationSeconds(candidate: RankedCandidate): Long =
        (candidate.poi.visitDurationMinutes ?: DEFAULT_VISIT_DURATION_MINUTES) * 60L

    // No candidates to visit at all - either none were found, or none fit
    // the time budget even as a single stop-and-return.
    private fun emptyRoute(startLocation: Location): Route {
        val now = Instant.now()
        return Route(
            waypoints = emptyList(),
            legs = emptyList(),
            startLocation = startLocation,
            endLocation = startLocation,
            startTime = now,
            finishTime = now,
            actualDurationMinutes = 0,
            totalDistanceMeters = 0.0
        )
    }
}
