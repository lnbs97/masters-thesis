package de.swipesight.research.backend.poicatalog.domain

import de.swipesight.research.backend.shared.CategoryVector
import de.swipesight.research.backend.shared.ItemEmbedding
import kotlin.test.Test
import kotlin.test.assertEquals

class SwipeDeckSelectorTest {

    // Unit vector along `axis`: same axis = similarity 1, different axes = 0.
    private fun poi(id: String, popularity: Double, axis: Int) = Poi(
        id = id,
        displayName = id,
        category = PoiCategory.ART,
        location = null,
        popularityScore = popularity,
        categoryVector = CategoryVector(FloatArray(CategoryVector.DIMENSIONS)),
        itemEmbedding = ItemEmbedding(FloatArray(ItemEmbedding.DIMENSIONS).also { it[axis] = 1f })
    )

    @Test
    fun `lambda 1 ranks purely by popularity`() {
        val deck = SwipeDeckSelector.select(
            listOf(poi("b", 20.0, 0), poi("a", 30.0, 0), poi("c", 10.0, 1)), deckSize = 3, lambda = 1.0
        )

        assertEquals(listOf("a", "b", "c"), deck.map { it.id })
    }

    @Test
    fun `prefers a dissimilar POI over a more popular near-duplicate`() {
        val deck = SwipeDeckSelector.select(
            listOf(poi("top", 100.0, 0), poi("twin", 90.0, 0), poi("other", 60.0, 1)), deckSize = 2, lambda = 0.5
        )

        assertEquals(listOf("top", "other"), deck.map { it.id })
    }

    @Test
    fun `result is independent of input order and breaks ties by id`() {
        val pois = listOf(poi("c", 5.0, 0), poi("a", 5.0, 1), poi("b", 5.0, 2))

        val first = SwipeDeckSelector.select(pois, deckSize = 3, lambda = 0.6).map { it.id }
        val second = SwipeDeckSelector.select(pois.reversed(), deckSize = 3, lambda = 0.6).map { it.id }

        assertEquals(listOf("a", "b", "c"), first)
        assertEquals(first, second)
    }

    @Test
    fun `returns all candidates when fewer than the deck size, and nothing for no candidates`() {
        assertEquals(2, SwipeDeckSelector.select(listOf(poi("a", 1.0, 0), poi("b", 2.0, 1)), 30, 0.6).size)
        assertEquals(emptyList(), SwipeDeckSelector.select(emptyList(), 30, 0.6))
    }
}
