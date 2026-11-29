package de.swipesight.research.backend.poicatalog.domain

import jakarta.persistence.Embeddable

@Embeddable
data class Photo(
    val url: String,
    val attribution: String? = null
)