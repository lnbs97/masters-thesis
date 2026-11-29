package de.swipesight.research.backend.routing

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.recommendation.domain.RankedCandidate
import de.swipesight.research.backend.routing.application.RoutingService
import de.swipesight.research.backend.routing.application.selectByMmr
import de.swipesight.research.backend.routing.domain.DistanceMatrix
import de.swipesight.research.backend.routing.infrastructure.optimization.RouteOptimizer
import de.swipesight.research.backend.routing.infrastructure.osrm.OsrmClient
import de.swipesight.research.backend.shared.TransportMode
import de.swipesight.research.backend.shared.TripConfiguration
import org.geolatte.geom.G2D
import org.geolatte.geom.Point
import org.geolatte.geom.crs.CoordinateReferenceSystems
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import kotlin.test.Test
import kotlin.test.assertEquals

class RoutingServiceTest {

    // Unit vector along `axis`, orthogonal (cosine similarity 0) to every
    // other axis, and identical (cosine similarity 1) to another embedding
    // built from the same axis.
    private fun embedding(axis: Int) =
        ItemEmbedding(FloatArray(ItemEmbedding.DIMENSIONS) { if (it == axis) 1f else 0f })

    private fun candidate(id: String, score: Double, axis: Int) = RankedCandidate(
        poi = Poi(
            id = id,
            displayName = id,
            category = PoiCategory.ART,
            location = null,
            popularityScore = 0.0,
            categoryVector = CategoryVector(FloatArray(CategoryVector.DIMENSIONS)),
            itemEmbedding = embedding(axis)
        ),
        score = score
    )

    @Test
    fun `selectByMmr prefers a diverse lower-scoring candidate over a redundant higher-scoring one`() {
        val mostRelevant = candidate("most-relevant", score = 1.0, axis = 0)
        val redundant = candidate("redundant", score = 0.95, axis = 0) // same direction as mostRelevant
        val diverse = candidate("diverse", score = 0.9, axis = 1) // orthogonal to mostRelevant

        val selected = selectByMmr(listOf(mostRelevant, redundant, diverse), count = 2)

        assertEquals(listOf("most-relevant", "diverse"), selected.map { it.poi.id })
    }

    @Test
    fun `selectByMmr with count 1 returns only the highest-scoring candidate`() {
        val candidates = listOf(
            candidate("low", score = 0.1, axis = 0),
            candidate("high", score = 0.9, axis = 0)
        )

        val selected = selectByMmr(candidates, count = 1)

        assertEquals(listOf("high"), selected.map { it.poi.id })
    }

    @Test
    fun `selectByMmr returns every candidate when count covers the whole set`() {
        val candidates = listOf(
            candidate("a", score = 0.5, axis = 0),
            candidate("b", score = 0.9, axis = 0),
            candidate("c", score = 0.1, axis = 1)
        )

        val selected = selectByMmr(candidates, count = 10)

        assertEquals(setOf("a", "b", "c"), selected.map { it.poi.id }.toSet())
    }

    @Test
    fun `selectByMmr on no candidates is empty`() {
        assertEquals(emptyList(), selectByMmr(emptyList(), count = 5))
    }

    // Offline OSRM stand-in: nodes sit on a line, 60 s apart.
    private val lineOsrm = object : OsrmClient("", "", "") {
        override fun distanceMatrix(
            transportMode: TransportMode,
            locations: List<Pair<Double, Double>>
        ): DistanceMatrix {
            val seconds = locations.indices.map { from ->
                locations.indices.map { to -> Math.abs(from - to) * 60.0 }
            }
            return DistanceMatrix(distancesMeters = seconds, durationsSeconds = seconds)
        }

        override fun routeGeometry(
            transportMode: TransportMode,
            from: Pair<Double, Double>,
            to: Pair<Double, Double>
        ) = "geometry"
    }

    private fun locatedCandidate(id: String, score: Double, axis: Int, lat: Double) =
        candidate(id, score, axis).also {
            it.poi.location = Point(G2D(13.4, lat), CoordinateReferenceSystems.WGS84)
            it.poi.visitDurationMinutes = 10
        }

    // Characterization test: pins the route produced for a fixed ranked input,
    // so refactors of optimizeRoute (e.g. exposing intermediate results for the
    // recommendation trace) cannot silently change what participants see.
    @Test
    fun `optimizeRoute visits the expected POIs for a fixed ranking`() {
        val ranked = listOf(
            locatedCandidate("a", score = 0.9, axis = 0, lat = 52.501),
            locatedCandidate("b", score = 0.8, axis = 1, lat = 52.502),
            locatedCandidate("c", score = 0.1, axis = 2, lat = 52.503),
            locatedCandidate("d", score = 0.7, axis = 3, lat = 52.504)
        )
        val config = TripConfiguration(52.5, 13.4, 2000.0, TransportMode.FOOT, 60)

        val result = RoutingService(lineOsrm, RouteOptimizer()).optimizeRoute(ranked, config)

        // "c" has the lowest score (skip penalty 0), so the optimizer drops it.
        assertEquals(listOf("a", "b", "d"), result.route.waypoints.map { it.name })
        assertEquals(listOf("a", "b", "d"), result.visited.map { it.poi.id })
        assertEquals(setOf("a", "b", "c", "d"), result.mmrSelection.map { it.poi.id }.toSet())
    }
}
