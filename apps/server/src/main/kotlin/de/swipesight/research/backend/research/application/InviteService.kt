package de.swipesight.research.backend.research.application

import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.research.domain.TokenStatus
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
class InviteService(
    private val participantRepository: ParticipantRepository,
    @param:Value("\${research.invite.ttl}") private val ttl: Duration
) {

    // Creates a fresh participant with an unguessable single-use invite token.
    fun createInvite(label: String?): Participant {
        val now = Instant.now()
        val participant = Participant(
            id = UUID.randomUUID(),
            inviteToken = UUID.randomUUID().toString(),
            tokenStatus = TokenStatus.ISSUED,
            currentStep = StudyStep.WELCOME,
            label = label,
            expiresAt = now.plus(ttl),
            createdAt = now
        )
        return participantRepository.save(participant)
    }
}
