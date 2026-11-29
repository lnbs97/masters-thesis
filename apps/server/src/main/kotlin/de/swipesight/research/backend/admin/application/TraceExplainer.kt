package de.swipesight.research.backend.admin.application

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.tripplanning.domain.RecommendationTrace

// The selected candidate a discarded one is most similar to (item-embedding cosine).
data class NearestSelected(val poi: Poi, val similarity: Double)

// One candidate of a stored trace, resolved against the POI catalog.
data class ExplainedCandidate(
    val poi: Poi,
    // 1-based position in the ranking (best first).
    val rank: Int,
    val score: Double,
    // 1-based position in the MMR selection; null if MMR discarded the candidate.
    val mmrOrder: Int?,
    // 1-based stop number on the final route; null if the route does not visit it.
    val visitOrder: Int?,
    // Only for candidates MMR discarded: the most similar selected POI, which
    // is what the redundancy penalty reacted to.
    val nearestSelected: NearestSelected?
)

// Turns the ids and scores of a stored trace into something showable. Embeddings
// are static catalog data, so similarities are recomputed here instead of being
// stored in the trace. Candidates whose POI has since left the
// catalog (or lost its location) are skipped.
object TraceExplainer {
    fun explain(trace: RecommendationTrace, poisById: Map<String, Poi>): List<ExplainedCandidate> {
        val mmrOrder = trace.mmrSelectedPoiIds.withIndex().associate { (index, id) -> id to index + 1 }
        val visitOrder = trace.visitedPoiIds.withIndex().associate { (index, id) -> id to index + 1 }
        val selectedPois = trace.mmrSelectedPoiIds.mapNotNull { poisById[it] }

        return trace.candidates.mapIndexedNotNull { index, candidate ->
            val poi = poisById[candidate.poiId]?.takeIf { it.location != null } ?: return@mapIndexedNotNull null
            val nearest = if (candidate.poiId in mmrOrder) null else nearestSelected(poi, selectedPois)
            ExplainedCandidate(
                poi = poi,
                rank = index + 1,
                score = candidate.score,
                mmrOrder = mmrOrder[candidate.poiId],
                visitOrder = visitOrder[candidate.poiId],
                nearestSelected = nearest
            )
        }
    }

    private fun nearestSelected(poi: Poi, selected: List<Poi>): NearestSelected? =
        selected
            .map { NearestSelected(it, poi.itemEmbedding.cosineSimilarity(it.itemEmbedding)) }
            .maxByOrNull { it.similarity }
}
