package com.notekoi.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SegmentedPillLayoutTest {

    @Test
    fun twoTabs_firstSelected_halfWidthAtOrigin() {
        val layout = computeSegmentedPillLayout(
            trackWidthPx = 360f,
            horizontalPaddingPx = 4f,
            tabCount = 2,
            slideFraction = 0f,
        )
        // (360 - 8) / 2 = 176
        assertEquals(176f, layout.pillWidthPx, 0.001f)
        assertEquals(0f, layout.pillOffsetPx, 0.001f)
    }

    @Test
    fun twoTabs_secondSelected_halfWidthAtExactSecondHalf() {
        val layout = computeSegmentedPillLayout(
            trackWidthPx = 360f,
            horizontalPaddingPx = 4f,
            tabCount = 2,
            slideFraction = 1f,
        )
        val innerWidth = 360f - 8f
        assertEquals(176f, layout.pillWidthPx, 0.001f)
        assertEquals(176f, layout.pillOffsetPx, 0.001f)
        // Right edge aligns exactly with the padded inner track width
        assertEquals(innerWidth, layout.pillOffsetPx + layout.pillWidthPx, 0.001f)
    }

    @Test
    fun threeTabs_middleSelected_oneThirdWidth() {
        val layout = computeSegmentedPillLayout(
            trackWidthPx = 316f,
            horizontalPaddingPx = 8f,
            tabCount = 3,
            slideFraction = 1f,
        )
        // (316 - 16) / 3 = 100
        assertEquals(100f, layout.pillWidthPx, 0.001f)
        assertEquals(100f, layout.pillOffsetPx, 0.001f)
    }

    @Test
    fun zeroOrTinyTrack_clampsSafelyToZero() {
        val layout = computeSegmentedPillLayout(
            trackWidthPx = 4f,
            horizontalPaddingPx = 4f,
            tabCount = 2,
            slideFraction = 1f,
        )
        assertEquals(0f, layout.pillWidthPx, 0.001f)
        assertEquals(0f, layout.pillOffsetPx, 0.001f)
    }

    @Test
    fun overshoot_isAllowedWithinSmallGuard() {
        val layout = computeSegmentedPillLayout(
            trackWidthPx = 360f,
            horizontalPaddingPx = 4f,
            tabCount = 2,
            slideFraction = 1.05f,
        )
        assertEquals(176f, layout.pillWidthPx, 0.001f)
        assertEquals(176f * 1.05f, layout.pillOffsetPx, 0.001f)
    }
}
