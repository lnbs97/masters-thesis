package de.swipesight.research.backend.admin

import de.swipesight.research.backend.admin.application.TraceExplainer
import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.tripplanning.domain.RankingMethod
import de.swipesight.research.backend.tripplanning.domain.RecommendationTrace
import de.swipesight.research.backend.tripplanning.domain.TracedCandidate
import org.geolatte.geom.G2D
import org.geolatte.geom.Point
import org.geolatte.geom.crs.CoordinateReferenceSystems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TraceExplainerTest {
    private fun embedding(axis: Int) =
        ItemEmbedding(FloatArray(ItemEmbedding.DIMENSIONS) { if (it == axis) 1f else 0f })

    private fun poi(id: String, axis: Int, located: Boolean = true) = Poi(
        id = id,
        displayName = id,
        category = PoiCategory.ART,
        location = if (located) Point(G2D(13.4, 52.5), CoordinateReferenceSystems.WGS84) else null,
        popularityScore = 0.0,
        categoryVector = CategoryVector(FloatArray(CategoryVector.DIMENSIONS)),
        itemEmbedding = embedding(axis)
    )

    private fun trace(
        candidates: List<String>,
        selected: List<String>,
        visited: List<String>
    ) = RecommendationTrace(
        rankingMethod = RankingMethod.COSINE_SIMILARITY,
        profileVector = null,
        mmrLambda = 0.7,
        mmrPoolSize = 50,
        candidates = candidates.mapIndexed { index, id -> TracedCandidate(id, 1.0 - index * 0.1) },
        mmrSelectedPoiIds = selected,
        visitedPoiIds = visited
    )

    @Test
    fun `ranks, selection order and visit order are 1-based and independent`() {
        val pois = listOf(poi("a", 0), poi("b", 1), poi("c", 2)).associateBy { it.id }

        val result = TraceExplainer.explain(
            trace(candidates = listOf("a", "b", "c"), selected = listOf("b", "a"), visited = listOf("a")),
            pois
        ).associateBy { it.poi.id }

        assertEquals(1, result.getValue("a").rank)
        assertEquals(2, result.getValue("a").mmrOrder)
        assertEquals(1, result.getValue("a").visitOrder)
        assertEquals(1, result.getValue("b").mmrOrder)
        assertNull(result.getValue("b").visitOrder)
        assertNull(result.getValue("c").mmrOrder)
    }

    @Test
    fun `a discarded candidate points to the most similar selected POI`() {
        // "discarded" shares an axis with "twin" and is orthogonal to "other".
        val pois = listOf(poi("twin", 0), poi("other", 1), poi("discarded", 0)).associateBy { it.id }

        val result = TraceExplainer.explain(
            trace(
                candidates = listOf("twin", "other", "discarded"),
                selected = listOf("twin", "other"),
                visited = emptyList()
            ),
            pois
        ).associateBy { it.poi.id }

        val nearest = assertNotNull(result.getValue("discarded").nearestSelected)
        assertEquals("twin", nearest.poi.id)
        assertEquals(1.0, nearest.similarity, 1e-6)
        assertNull(result.getValue("twin").nearestSelected, "selected candidates have no nearest-selected")
    }

    @Test
    fun `candidates missing from the catalog or without a location are skipped but keep their rank`() {
        val pois = listOf(poi("a", 0), poi("nowhere", 1, located = false), poi("c", 2)).associateBy { it.id }

        val result = TraceExplainer.explain(
            trace(candidates = listOf("a", "gone", "nowhere", "c"), selected = listOf("a"), visited = emptyList()),
            pois
        )

        assertEquals(listOf("a", "c"), result.map { it.poi.id })
        assertEquals(listOf(1, 4), result.map { it.rank })
    }
}
