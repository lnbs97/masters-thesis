package de.swipesight.research.backend.research.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

// Aggregate root: identifies a participant and tracks their progress through the
// study protocol. Holds no domain data from other contexts (no slider values, no
// swipes, no routes). `id` doubles as the `userId` those contexts persist.
@Entity
@Table(name = "participant", schema = "research")
class Participant(
    @Id
    val id: UUID,

    @Column(name = "invite_token", unique = true)
    val inviteToken: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "token_status")
    var tokenStatus: TokenStatus,

    @Enumerated(EnumType.STRING)
    @Column(name = "current_step")
    var currentStep: StudyStep,

    // Technical auth session id, set on first (and only) token redemption.
    @Column(name = "session_id")
    var sessionId: String? = null,

    val label: String? = null,

    @Column(name = "expires_at")
    val expiresAt: Instant,

    @Column(name = "created_at")
    val createdAt: Instant,

    @Column(name = "completed_at")
    var completedAt: Instant? = null
) {

    // Fixed for every participant, so not persisted.
    val blockOrder: List<BlockType> get() = BlockOrderAssignment.order

    // The exact ordered steps this participant walks through. WELCOME, then per
    // block: PERSONALIZATION (skipped for BASELINE), ROUTE, QUESTIONNAIRE; then
    // the final comparison and FINISHED.
    fun stepSequence(): List<StudyStep> = buildList {
        add(StudyStep.WELCOME)
        blockOrder.forEachIndexed { index, blockType ->
            val block = index + 1
            if (blockType != BlockType.BASELINE) add(personalizationStep(block))
            add(routeStep(block))
            add(questionnaireStep(block))
        }
        add(StudyStep.FINAL_COMPARISON)
        add(StudyStep.FINISHED)
    }

    // Everything before the current step - progress is strictly linear and the
    // advance guard forbids skips, so the prefix is exactly what's done.
    fun completedSteps(): Set<StudyStep> =
        stepSequence().takeWhile { it != currentStep }.toSet()

    // Marks `completedStep` as done and moves to the next step in the sequence.
    // Rejects anything other than the step the participant is currently on, and
    // any advance once FINISHED is reached.
    fun advance(completedStep: StudyStep) {
        if (completedStep != currentStep || currentStep == StudyStep.FINISHED) {
            throw UnexpectedStepException(expected = currentStep, received = completedStep)
        }
        val sequence = stepSequence()
        currentStep = sequence[sequence.indexOf(currentStep) + 1]
        if (currentStep == StudyStep.FINISHED) {
            completedAt = Instant.now()
        }
    }

    private fun personalizationStep(block: Int) = when (block) {
        1 -> StudyStep.BLOCK_1_PERSONALIZATION
        2 -> StudyStep.BLOCK_2_PERSONALIZATION
        else -> StudyStep.BLOCK_3_PERSONALIZATION
    }

    private fun routeStep(block: Int) = when (block) {
        1 -> StudyStep.BLOCK_1_ROUTE
        2 -> StudyStep.BLOCK_2_ROUTE
        else -> StudyStep.BLOCK_3_ROUTE
    }

    private fun questionnaireStep(block: Int) = when (block) {
        1 -> StudyStep.BLOCK_1_QUESTIONNAIRE
        2 -> StudyStep.BLOCK_2_QUESTIONNAIRE
        else -> StudyStep.BLOCK_3_QUESTIONNAIRE
    }
}
