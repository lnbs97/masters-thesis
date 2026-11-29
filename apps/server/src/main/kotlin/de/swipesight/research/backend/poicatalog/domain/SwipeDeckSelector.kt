package de.swipesight.research.backend.poicatalog.domain

import de.swipesight.research.backend.shared.minMaxNormalize

// Builds the swipe deck with Maximal Marginal Relevance (Carbonell & Goldstein,
// 1998): greedily picks the POI that maximizes
//   lambda * popularity - (1 - lambda) * max cosine similarity to the deck so far
// Popularity is min-max normalized over the candidate set so it is on the same
// 0..1 scale as the similarity term. Similarity is computed on the ItemEmbedding.
//
// Deterministic: candidates are ordered by popularity (desc), then id, so ties
// always resolve the same way and every participant gets the identical deck.
object SwipeDeckSelector {

    fun select(candidates: List<Poi>, deckSize: Int, lambda: Double): List<Poi> {
        require(lambda in 0.0..1.0) { "lambda must be within 0..1, got $lambda" }
        if (deckSize <= 0 || candidates.isEmpty()) return emptyList()

        val ordered = candidates.sortedWith(compareByDescending<Poi> { it.popularityScore }.thenBy { it.id })
        val relevance = minMaxNormalize(ordered.map { it.popularityScore })
        val maxSimilarity = DoubleArray(ordered.size) // 0.0 until the first pick
        val remaining = ordered.indices.toMutableList()
        val deck = mutableListOf<Poi>()

        while (deck.size < deckSize && remaining.isNotEmpty()) {
            // maxByOrNull keeps the first maximum, i.e. the more popular / lower-id candidate.
            val best = remaining.maxByOrNull { lambda * relevance[it] - (1 - lambda) * maxSimilarity[it] }!!
            remaining.remove(best)
            val picked = ordered[best]
            deck += picked
            for (i in remaining) {
                val similarity = picked.itemEmbedding.cosineSimilarity(ordered[i].itemEmbedding)
                if (similarity > maxSimilarity[i]) maxSimilarity[i] = similarity
            }
        }
        return deck
    }
}
