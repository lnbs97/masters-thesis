package de.swipesight.research.backend.research.domain

// The 7 ResQue-derived constructs from the post-phase questionnaire
// (see apps/thesis/content/05_study/02_questionnaire.md). Fixed by the study
// instrument - adding/removing one needs a migration widening the `item`
// CHECK constraint on research.questionnaire_answer.
enum class QuestionnaireItem {
    MATCHES_INTERESTS,
    NOVELTY,
    TRUST,
    INTERACTION_ADEQUACY,
    PERCEIVED_CONTROL,
    SATISFACTION,
    BEHAVIORAL_INTENTION
}
