package de.swipesight.research.backend.research.application

import de.swipesight.research.backend.research.domain.InvalidInviteTokenException
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.StepCompletion
import de.swipesight.research.backend.research.domain.StepCompletionRepository
import de.swipesight.research.backend.research.domain.StudyStep
import de.swipesight.research.backend.research.domain.TokenStatus
import de.swipesight.research.backend.research.domain.blockNumber
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class StudySessionService(
    private val participantRepository: ParticipantRepository,
    private val routeResultService: RouteResultService,
    private val stepCompletionRepository: StepCompletionRepository
) {

    // Validates the invite token and binds it to the technical auth session.
    // Single-use: a USED token can never start another session. Callers pass the
    // already-created session id; setting the session attribute stays in the web
    // layer.
    fun redeem(token: String, sessionId: String): Participant {
        val participant = participantRepository.findByInviteToken(token)
            ?: throw InvalidInviteTokenException(InvalidInviteTokenException.Reason.NOT_FOUND)

        if (participant.tokenStatus == TokenStatus.USED) {
            throw InvalidInviteTokenException(InvalidInviteTokenException.Reason.ALREADY_USED)
        }
        if (participant.tokenStatus == TokenStatus.EXPIRED || participant.expiresAt.isBefore(Instant.now())) {
            participant.tokenStatus = TokenStatus.EXPIRED
            participantRepository.save(participant)
            throw InvalidInviteTokenException(InvalidInviteTokenException.Reason.EXPIRED)
        }

        participant.tokenStatus = TokenStatus.USED
        participant.sessionId = sessionId
        return participantRepository.save(participant)
    }

    fun progressOf(id: ParticipantId): Participant = load(id)

    // routeId is only sent (and only recorded) for a BLOCK_n_ROUTE step - see
    // RouteResultService. The completion time is stored for the analysis of the
    // study, see StepCompletion.
    @Transactional
    fun advance(id: ParticipantId, completedStep: StudyStep, routeId: UUID? = null): Participant {
        val participant = load(id)
        if (routeId != null) {
            val blockPosition = completedStep.blockNumber()
                ?: error("not on a block step: $completedStep")
            routeResultService.record(id, blockPosition, participant.blockOrder[blockPosition - 1], routeId)
        }
        participant.advance(completedStep)
        stepCompletionRepository.save(StepCompletion(participantId = id.value, step = completedStep))
        return participantRepository.save(participant)
    }

    private fun load(id: ParticipantId): Participant =
        participantRepository.findById(id.value).orElseThrow {
            // A resolved ParticipantId always comes from a live session, so a
            // missing row means the participant was deleted mid-study.
            IllegalStateException("no participant for id ${id.value}")
        }
}
