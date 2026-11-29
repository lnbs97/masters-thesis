package de.swipesight.research.backend.research.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class BlockOrderAssignmentTest {

    @Test
    fun `order contains each block type exactly once`() {
        assertEquals(BlockType.entries.toSet(), BlockOrderAssignment.order.toSet())
        assertEquals(3, BlockOrderAssignment.order.size)
    }

    @Test
    fun `order is baseline, swipe, slider`() {
        assertEquals(
            listOf(BlockType.BASELINE, BlockType.SWIPE, BlockType.SLIDER),
            BlockOrderAssignment.order
        )
    }
}
