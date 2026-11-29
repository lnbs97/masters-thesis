package de.swipesight.research.backend.routing.domain

// Square matrices over the same node order (index 0 = trip start,
// 1..n = candidates). Lists rather than arrays so equality/hashing work
// out of the box - this is a plain in-memory transfer object, never an
// entity or embeddable.
data class DistanceMatrix(
    val distancesMeters: List<List<Double>>,
    val durationsSeconds: List<List<Double>>
)
