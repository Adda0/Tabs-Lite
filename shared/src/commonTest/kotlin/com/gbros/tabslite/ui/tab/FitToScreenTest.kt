package com.gbros.tabslite.ui.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FitToScreenTest {
    @Test
    fun findsTheLargestSizeThatFits() {
        val fitted = largestFittingFontSize(6f, 42f) { it <= 17.6f }
        assertTrue(fitted <= 17.6f, "$fitted is too big")
        assertTrue(fitted > 17.6f - 0.25f, "$fitted is further than the precision from the limit")
    }

    @Test
    fun takesTheLargestSizeWhenEverythingFits() {
        assertEquals(42f, largestFittingFontSize(6f, 42f) { true })
    }

    @Test
    fun fallsBackToTheSmallestSizeWhenNothingFits() {
        assertEquals(6f, largestFittingFontSize(6f, 42f) { false })
    }

    @Test
    fun anEmptyRangeGivesTheSmallestSize() {
        assertEquals(6f, largestFittingFontSize(6f, 4f) { true })
    }
}
