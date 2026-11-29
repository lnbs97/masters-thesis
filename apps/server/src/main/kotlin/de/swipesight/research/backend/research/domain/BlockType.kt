package de.swipesight.research.backend.research.domain

// The three study conditions each participant goes through. BASELINE has no
// personalization step (popularity-only route); SLIDER / SWIPE map to the
// matching UserProfileType when Trip Planning is asked for that block's route.
enum class BlockType { BASELINE, SLIDER, SWIPE }
