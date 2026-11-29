package de.swipesight.research.backend.recommendation.domain

import de.swipesight.research.backend.poicatalog.domain.Poi

data class RankedCandidate(
    val poi: Poi,
    val score: Double
)
