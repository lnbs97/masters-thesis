package de.swipesight.research.backend.shared

// Rescales values to 0..1 by the set's own min and max, so that scores with
// different ranges become comparable. Equal values all map to 1.0.
fun minMaxNormalize(values: List<Double>): List<Double> {
    if (values.isEmpty()) return values
    val min = values.min()
    val range = values.max() - min
    return values.map { if (range == 0.0) 1.0 else (it - min) / range }
}
