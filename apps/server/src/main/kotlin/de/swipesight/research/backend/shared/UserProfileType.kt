package de.swipesight.research.backend.shared

// Selects how Trip Planning ranks candidates for a route:
// - SLIDER  profiles are built from attribute sliders and compared via
//   CategoryVector -> ItemEmbedding projection,
// - SWIPE   profiles are built from swipe history via the Rocchio procedure
//   directly in ItemEmbedding space,
// - BASELINE applies no personalization at all - candidates are ranked by
//   popularity only (the study's comparison anchor). It is handled in
//   TripPlanningService and never reaches the ItemEmbedding path.
enum class UserProfileType { SWIPE, SLIDER, BASELINE }
