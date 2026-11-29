package de.swipesight.research.backend.research.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface StepCompletionRepository : JpaRepository<StepCompletion, UUID> {
    fun findByParticipantId(participantId: UUID): List<StepCompletion>
}
