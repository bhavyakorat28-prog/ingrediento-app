package com.bhavyakorat.ingrediento.ui

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the timing of the opening animation (the pure functions behind it). */
class OpeningAnimationTest {

    /** 11 letters of INGREDIENTO: the middle one starts first, both ends last and together. */
    @Test
    fun letters_start_from_the_middle() {
        assertEquals(0f, letterStart(5, 11))
        assertEquals(letterStart(0, 11), letterStart(10, 11))
        assertTrue(letterStart(3, 11) < letterStart(1, 11))
    }

    /** Every letter and the version must be fully visible before the zoom starts. */
    @Test
    fun all_words_are_there_at_the_end() {
        for (index in 0 until 11) assertEquals(1f, slice(1f, letterStart(index, 11), 0.5f), 0.001f)
        assertEquals(1f, slice(1f, 0.5f, 0.5f), 0.001f)
        assertEquals(0f, slice(0f, 0.5f, 0.5f), 0.001f)
    }

    /** At the end of the zoom no green may be left in the corners, on a phone or a tablet. */
    @Test
    fun the_leaf_grows_bigger_than_the_screen() {
        for (screen in listOf(Size(720f, 1440f), Size(1080f, 2400f), Size(1600f, 2560f))) {
            val halfDiagonal = screen.getDistanceToCorner()
            assertTrue(leafZoomToCover(screen, unit = 6f) * 7.8f * 6f > halfDiagonal)
        }
    }

    private fun Size.getDistanceToCorner() = kotlin.math.hypot(width, height) / 2f
}
