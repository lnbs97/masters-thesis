package de.swipesight.research.backend.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class MinMaxNormalizationTest {

    @Test
    fun `spreads values to 0 - 1 with the minimum at 0 and the maximum at 1`() {
        assertEquals(listOf(0.0, 0.5, 1.0), minMaxNormalize(listOf(10.0, 30.0, 50.0)))
    }

    @Test
    fun `uniform values all normalize to 1 - equally worth it, not arbitrarily zero`() {
        assertEquals(listOf(1.0, 1.0, 1.0), minMaxNormalize(listOf(0.4, 0.4, 0.4)))
    }

    @Test
    fun `empty input stays empty`() {
        assertEquals(emptyList(), minMaxNormalize(emptyList()))
    }

    @Test
    fun `a single value normalizes to 1`() {
        assertEquals(listOf(1.0), minMaxNormalize(listOf(0.37)))
    }
}
