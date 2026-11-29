package de.swipesight.research.backend.userprofiling.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface SwipeRepository : JpaRepository<Swipe, UUID> {
    fun findByUserId(userId: String): List<Swipe>
}
