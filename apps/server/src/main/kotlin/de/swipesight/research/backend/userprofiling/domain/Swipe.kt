package de.swipesight.research.backend.userprofiling.domain

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "swipe", schema = "user_profiling")
class Swipe(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,
    val userId: String,
    val poiId: String,
    @Enumerated(EnumType.STRING)
    val type: SwipeType,
    val swipedAt: Instant = Instant.now()
)
