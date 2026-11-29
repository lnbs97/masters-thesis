package de.swipesight.research.backend.tripplanning.domain

// Snapshot of the recommendation pipeline for one generated route, stored as
// JSON on GeneratedRoute. Candidates and scores cannot be
// reproduced exactly later (catalog or parameter changes, non-deterministic
// solver), so they are captured at generation time. POIs are referenced by id.
data class RecommendationTrace(
    val rankingMethod: RankingMethod,
    // Null for POPULARITY: BASELINE ranks without a profile.
    val profileVector: List<Float>?,
    val mmrLambda: Double,
    val mmrPoolSize: Int,
    // All candidates in the radius, rank order (best first).
    val candidates: List<TracedCandidate>,
    // MMR selection, in selection order.
    val mmrSelectedPoiIds: List<String>,
    // Final route, in visiting order.
    val visitedPoiIds: List<String>,
    // Time from the candidate lookup to the finished route, without saving it.
    // Null for routes generated before this field existed.
    val generationMillis: Long? = null
)

data class TracedCandidate(val poiId: String, val score: Double)

enum class RankingMethod { COSINE_SIMILARITY, POPULARITY }
