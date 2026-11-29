package de.swipesight.research.backend.routing.domain

import de.swipesight.research.backend.recommendation.domain.RankedCandidate

// What RoutingService.optimizeRoute produced, with the intermediate results
// needed to explain it: the candidates MMR kept (selection order) and the ones
// the optimizer actually visits (route order).
data class RoutingResult(
    val route: Route,
    val mmrSelection: List<RankedCandidate>,
    val visited: List<RankedCandidate>
)
