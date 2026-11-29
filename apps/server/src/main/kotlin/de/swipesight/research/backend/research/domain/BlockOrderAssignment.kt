package de.swipesight.research.backend.research.domain

// The study block order is fixed for every participant: baseline, then
// swipe, then slider. (Previously counterbalanced across a 6-permutation
// rotation keyed on invite sequence number -- see git history if that's
// needed again.)
object BlockOrderAssignment {
    val order: List<BlockType> = listOf(BlockType.BASELINE, BlockType.SWIPE, BlockType.SLIDER)
}
