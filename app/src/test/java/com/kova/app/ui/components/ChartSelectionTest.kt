package com.kova.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartSelectionTest {
    @Test fun clampsDragOutsidePlot() {
        assertEquals(0, findNearestIndex(-5f, 160f, 8))
        assertEquals(7, findNearestIndex(170f, 160f, 8))
    }

    @Test fun snapsToNearestSessionEvenInLongHistories() {
        assertEquals(2, findNearestIndex(49f, 100f, 5))
        assertEquals(999, findNearestIndex(99.9f, 100f, 1001))
    }

    @Test fun handlesSingleSessionAndZeroWidth() {
        assertEquals(0, findNearestIndex(77f, 100f, 1))
        assertEquals(0, findNearestIndex(77f, 0f, 8))
    }
}
