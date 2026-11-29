package de.swipesight.research.backend.recommendation

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.poicatalog.domain.PoiCategory
import de.swipesight.research.backend.recommendation.application.RecommendationService
import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import kotlin.test.Test
import kotlin.test.assertEquals

class RecommendationServiceTest {

    private val service = RecommendationService()

    private fun poi(id: String, popularity: Double) = Poi(
        id = id,
        displayName = id,
        category = PoiCategory.ART,
        location = null,
        popularityScore = popularity,
        categoryVector = CategoryVector(FloatArray(CategoryVector.DIMENSIONS)),
        itemEmbedding = ItemEmbedding(FloatArray(ItemEmbedding.DIMENSIONS))
    )

    @Test
    fun `rankByPopularity orders by popularity descending and min-max normalizes scores to 0 - 1`() {
        val ranked = service.rankByPopularity(
            listOf(poi("low", 10.0), poi("high", 30.0), poi("mid", 20.0))
        )

        assertEquals(listOf("high", "mid", "low"), ranked.map { it.poi.id })
        assertEquals(1.0, ranked[0].score)
        assertEquals(0.5, ranked[1].score)
        assertEquals(0.0, ranked[2].score)
    }

    @Test
    fun `rankByPopularity gives every candidate score 1 when popularity is uniform`() {
        val ranked = service.rankByPopularity(listOf(poi("a", 0.0), poi("b", 0.0), poi("c", 0.0)))

        assertEquals(listOf("a", "b", "c"), ranked.map { it.poi.id })
        assertEquals(listOf(1.0, 1.0, 1.0), ranked.map { it.score })
    }

    @Test
    fun `rankByPopularity on no candidates is empty`() {
        assertEquals(emptyList(), service.rankByPopularity(emptyList()))
    }
}
