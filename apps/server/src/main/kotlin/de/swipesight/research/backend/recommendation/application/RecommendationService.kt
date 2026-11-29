package de.swipesight.research.backend.recommendation.application

import de.swipesight.research.backend.poicatalog.domain.Poi
import de.swipesight.research.backend.recommendation.domain.RankedCandidate
import de.swipesight.research.backend.shared.ItemEmbedding
import de.swipesight.research.backend.shared.minMaxNormalize
import org.springframework.stereotype.Service

@Service
class RecommendationService {
    // Cosine similarity between each candidate's embedding and the user
    // profile, highest first; the POI embeddings are not unit length.
    fun rankCandidates(candidates: List<Poi>, userProfile: ItemEmbedding): List<RankedCandidate> =
        candidates
            .map { RankedCandidate(it, it.itemEmbedding.cosineSimilarity(userProfile)) }
            .sortedByDescending { it.score }

    // Popularity ranking for the BASELINE condition: popularityScore min-max
    // normalized to 0..1, the same range as the cosine scores.
    fun rankByPopularity(candidates: List<Poi>): List<RankedCandidate> {
        if (candidates.isEmpty()) return emptyList()
        val normalized = minMaxNormalize(candidates.map { it.popularityScore })
        return candidates.zip(normalized) { poi, score -> RankedCandidate(poi, score) }
            .sortedByDescending { it.score }
    }
}
