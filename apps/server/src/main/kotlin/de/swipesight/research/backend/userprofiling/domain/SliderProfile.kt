package de.swipesight.research.backend.userprofiling.domain

import de.swipesight.research.backend.shared.CategoryVector
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "slider_profile", schema = "user_profiling")
class SliderProfile(
    @Id
    val userId: String,
    @Embedded
    var categoryVector: CategoryVector
)
