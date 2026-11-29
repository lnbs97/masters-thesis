package de.swipesight.research.backend.research.domain

import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParticipantTest {

    private fun participant(step: StudyStep = StudyStep.WELCOME) = Participant(
        id = UUID.randomUUID(),
        inviteToken = UUID.randomUUID().toString(),
        tokenStatus = TokenStatus.USED,
        currentStep = step,
        expiresAt = Instant.now().plusSeconds(3600),
        createdAt = Instant.now()
    )

    @Test
    fun `step sequence skips the personalization step of a BASELINE block only`() {
        val sequence = participant().stepSequence()

        assertEquals(
            listOf(
                StudyStep.WELCOME,
                StudyStep.BLOCK_1_ROUTE, StudyStep.BLOCK_1_QUESTIONNAIRE,
                StudyStep.BLOCK_2_PERSONALIZATION, StudyStep.BLOCK_2_ROUTE, StudyStep.BLOCK_2_QUESTIONNAIRE,
                StudyStep.BLOCK_3_PERSONALIZATION, StudyStep.BLOCK_3_ROUTE, StudyStep.BLOCK_3_QUESTIONNAIRE,
                StudyStep.FINAL_COMPARISON, StudyStep.FINISHED
            ),
            sequence
        )
        assertFalse(StudyStep.BLOCK_1_PERSONALIZATION in sequence)
    }

    @Test
    fun `advance moves to the next step in the sequence`() {
        val p = participant()

        p.advance(StudyStep.WELCOME)

        assertEquals(StudyStep.BLOCK_1_ROUTE, p.currentStep)
    }

    @Test
    fun `advance rejects a step that is not the current one`() {
        val p = participant()

        assertFailsWith<UnexpectedStepException> { p.advance(StudyStep.BLOCK_1_ROUTE) }
        assertEquals(StudyStep.WELCOME, p.currentStep)
    }

    @Test
    fun `advance is rejected once FINISHED is reached`() {
        val p = participant(StudyStep.FINISHED)

        assertFailsWith<UnexpectedStepException> { p.advance(StudyStep.FINISHED) }
    }

    @Test
    fun `reaching FINISHED stamps completedAt`() {
        val p = participant(StudyStep.FINAL_COMPARISON)
        assertNull(p.completedAt)

        p.advance(StudyStep.FINAL_COMPARISON)

        assertEquals(StudyStep.FINISHED, p.currentStep)
        assertNotNull(p.completedAt)
    }

    @Test
    fun `completedSteps is the prefix of the sequence before the current step`() {
        val p = participant(StudyStep.BLOCK_2_ROUTE)

        assertEquals(
            setOf(
                StudyStep.WELCOME,
                StudyStep.BLOCK_1_ROUTE,
                StudyStep.BLOCK_1_QUESTIONNAIRE,
                StudyStep.BLOCK_2_PERSONALIZATION
            ),
            p.completedSteps()
        )
    }
}
