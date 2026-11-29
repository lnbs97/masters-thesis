package de.swipesight.research.backend.research.domain

// Linear progress markers through the study protocol. The BLOCK_n_ prefix is
// positional (1st, 2nd, 3rd block the participant sees), independent of which
// BlockType sits in that position. A BASELINE block skips its
// BLOCK_n_PERSONALIZATION step - see Participant.stepSequence().
enum class StudyStep {
    WELCOME,
    BLOCK_1_PERSONALIZATION,
    BLOCK_1_ROUTE,
    BLOCK_1_QUESTIONNAIRE,
    BLOCK_2_PERSONALIZATION,
    BLOCK_2_ROUTE,
    BLOCK_2_QUESTIONNAIRE,
    BLOCK_3_PERSONALIZATION,
    BLOCK_3_ROUTE,
    BLOCK_3_QUESTIONNAIRE,
    FINAL_COMPARISON,
    FINISHED
}

private val BLOCK_STEP = Regex("^BLOCK_(\\d)_(PERSONALIZATION|ROUTE|QUESTIONNAIRE)$")

// 1 | 2 | 3 for a block step, null for WELCOME / FINAL_COMPARISON / FINISHED.
// Mirrors blockNumber() in apps/web/src/study/steps.ts.
fun StudyStep.blockNumber(): Int? = BLOCK_STEP.find(name)?.groupValues?.get(1)?.toInt()
