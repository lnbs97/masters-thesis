package de.swipesight.research.backend.research.domain

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface QuestionnaireAnswerRepository : JpaRepository<QuestionnaireAnswer, UUID> {
    fun findByParticipantId(participantId: UUID): List<QuestionnaireAnswer>

    fun deleteByParticipantIdAndBlockPosition(participantId: UUID, blockPosition: Int)
}
