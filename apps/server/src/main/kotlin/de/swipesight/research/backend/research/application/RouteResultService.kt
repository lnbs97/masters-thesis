package de.swipesight.research.backend.research.application

import de.swipesight.research.backend.research.domain.BlockType
import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.domain.RouteResult
import de.swipesight.research.backend.research.domain.RouteResultRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class RouteResultService(
    private val routeResultRepository: RouteResultRepository
) {
    // Records which route a participant was shown for a given study block.
    // Delete + reinsert rather than upsert, same idempotency approach (and
    // same reason for the explicit flush) as QuestionnaireService.saveResponse.
    @Transactional
    fun record(participantId: ParticipantId, blockPosition: Int, blockType: BlockType, routeId: UUID) {
        routeResultRepository.deleteByParticipantIdAndBlockPosition(participantId.value, blockPosition)
        routeResultRepository.flush()
        routeResultRepository.save(
            RouteResult(
                participantId = participantId.value,
                blockPosition = blockPosition,
                blockType = blockType,
                routeId = routeId
            )
        )
    }
}
