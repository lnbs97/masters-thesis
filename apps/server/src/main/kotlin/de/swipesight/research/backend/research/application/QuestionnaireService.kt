package de.swipesight.research.backend.research.application

import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.domain.ParticipantRepository
import de.swipesight.research.backend.research.domain.QuestionnaireAnswer
import de.swipesight.research.backend.research.domain.QuestionnaireAnswerRepository
import de.swipesight.research.backend.research.domain.QuestionnaireItem
import de.swipesight.research.backend.research.domain.blockNumber
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class QuestionnaireService(
    private val questionnaireAnswerRepository: QuestionnaireAnswerRepository,
    private val participantRepository: ParticipantRepository
) {
    // Answers must cover exactly the 7 ResQue items, no more, no less - same
    // validation style as SliderProfileService.saveSliderValues.
    @Transactional
    fun saveResponse(participantId: ParticipantId, answers: List<Pair<QuestionnaireItem, Int>>) {
        val byItem = answers.toMap()
        require(byItem.size == answers.size && byItem.keys == QuestionnaireItem.entries.toSet()) {
            "Questionnaire answers must cover exactly the ${QuestionnaireItem.entries.size} items, " +
                "got ${answers.map { it.first }}"
        }

        val participant = participantRepository.findById(participantId.value)
            .orElseThrow { IllegalStateException("no participant for id ${participantId.value}") }
        val blockPosition = participant.currentStep.blockNumber()
            ?: error("not on a questionnaire step: ${participant.currentStep}")
        val blockType = participant.blockOrder[blockPosition - 1]

        // Delete + reinsert rather than per-item upsert: simplest way to stay
        // idempotent for a page-reload resubmission. The explicit flush is
        // required - Hibernate otherwise orders all pending inserts before
        // deletes at flush time regardless of call order, which would violate
        // the (participantId, blockPosition, item) unique constraint here.
        questionnaireAnswerRepository.deleteByParticipantIdAndBlockPosition(participantId.value, blockPosition)
        questionnaireAnswerRepository.flush()
        questionnaireAnswerRepository.saveAll(
            byItem.map { (item, value) ->
                QuestionnaireAnswer(
                    participantId = participantId.value,
                    blockPosition = blockPosition,
                    blockType = blockType,
                    item = item,
                    value = value
                )
            }
        )
    }
}
