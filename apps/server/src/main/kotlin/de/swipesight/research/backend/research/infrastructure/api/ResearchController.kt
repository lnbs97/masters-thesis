package de.swipesight.research.backend.research.infrastructure.api

import de.swipesight.research.backend.research.application.QuestionnaireService
import de.swipesight.research.backend.research.application.StudySessionService
import de.swipesight.research.backend.research.domain.Participant
import de.swipesight.research.backend.research.domain.ParticipantId
import de.swipesight.research.backend.research.domain.QuestionnaireItem
import de.swipesight.research.backend.research.domain.StudyStep
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class ProgressResponse(
    val currentStep: StudyStep,
    val completedSteps: Set<StudyStep>
)

// routeId is set only when completing a BLOCK_n_ROUTE step, so the route the
// participant was just shown can be linked to that block - see RouteResult.
data class AdvanceRequest(val completedStep: StudyStep, val routeId: UUID? = null)

data class QuestionnaireItemAnswerRequest(
    val item: QuestionnaireItem,
    @field:Min(1) @field:Max(5) val value: Int
)

data class SaveQuestionnaireResponseRequest(
    @field:NotEmpty @field:Valid val answers: List<QuestionnaireItemAnswerRequest>
)

private fun Participant.toProgressResponse() =
    ProgressResponse(currentStep, completedSteps())

@RestController
class ResearchController(
    private val studySessionService: StudySessionService,
    private val questionnaireService: QuestionnaireService
) {
    // GET /api/research/progress - the frontend calls this on every step change
    // / reload to decide which screen to render.
    @GetMapping("/api/research/progress")
    fun progress(@CurrentParticipant participantId: ParticipantId): ProgressResponse =
        studySessionService.progressOf(participantId).toProgressResponse()

    // POST /api/research/progress/advance - marks the reported step complete and
    // moves to the next one. 409 if it isn't the step the participant is on.
    @PostMapping("/api/research/progress/advance")
    fun advance(
        @CurrentParticipant participantId: ParticipantId,
        @RequestBody request: AdvanceRequest
    ): ProgressResponse =
        studySessionService.advance(participantId, request.completedStep, request.routeId).toProgressResponse()

    // POST /api/research/questionnaire - saves the 7-item ResQue-based
    // post-phase questionnaire for whichever block the participant is
    // currently on. Resubmitting replaces the previous answers for that block.
    @PostMapping("/api/research/questionnaire")
    fun saveQuestionnaire(
        @CurrentParticipant participantId: ParticipantId,
        @Valid @RequestBody request: SaveQuestionnaireResponseRequest
    ) {
        questionnaireService.saveResponse(participantId, request.answers.map { it.item to it.value })
    }
}
