package com.koma.reader.ui.reader

import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.TapZoneLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderEffectsTest {

    @Test
    fun standardTapZonesRespectRtlAndLtr() {
        assertEquals(TapAction.NEXT, ReaderEffects.resolveTapAction(0.10f, 0.50f, TapZoneLayout.STANDARD, isRtl = true))
        assertEquals(TapAction.PREVIOUS, ReaderEffects.resolveTapAction(0.90f, 0.50f, TapZoneLayout.STANDARD, isRtl = true))
        assertEquals(TapAction.TOGGLE_HUD, ReaderEffects.resolveTapAction(0.50f, 0.50f, TapZoneLayout.STANDARD, isRtl = true))

        assertEquals(TapAction.PREVIOUS, ReaderEffects.resolveTapAction(0.10f, 0.50f, TapZoneLayout.STANDARD, isRtl = false))
        assertEquals(TapAction.NEXT, ReaderEffects.resolveTapAction(0.90f, 0.50f, TapZoneLayout.STANDARD, isRtl = false))
    }

    @Test
    fun lShapedTapZonesSupportOneHandedBottomAdvanceAndTopBack() {
        assertEquals(TapAction.PREVIOUS, ReaderEffects.resolveTapAction(0.50f, 0.15f, TapZoneLayout.L_SHAPED, isRtl = true))
        assertEquals(TapAction.NEXT, ReaderEffects.resolveTapAction(0.50f, 0.85f, TapZoneLayout.L_SHAPED, isRtl = true))
        assertEquals(TapAction.TOGGLE_HUD, ReaderEffects.resolveTapAction(0.50f, 0.50f, TapZoneLayout.L_SHAPED, isRtl = true))
    }

    @Test
    fun disabledTapZonesAlwaysToggleHud() {
        assertEquals(TapAction.TOGGLE_HUD, ReaderEffects.resolveTapAction(0.05f, 0.50f, TapZoneLayout.DISABLED, isRtl = true))
        assertEquals(TapAction.TOGGLE_HUD, ReaderEffects.resolveTapAction(0.95f, 0.50f, TapZoneLayout.DISABLED, isRtl = false))
    }

    @Test
    fun neutralColorFilterReturnsNullAndActiveFilterReturnsNonNull() {
        assertNull(ReaderEffects.buildColorFilter(0f, 1f, grayscale = false, invertColors = false))
        assertNotNull(ReaderEffects.buildColorFilter(0.25f, 1f, grayscale = false, invertColors = false))
        assertNotNull(ReaderEffects.buildColorFilter(0f, 1.2f, grayscale = true, invertColors = false))
    }

    @Test
    fun offscreenPagesNeverGhostOrOverlapInAnyTransitionStyle() {
        val animatedStyles = listOf(
            PageTransitionStyle.BOOK_FLIP,
            PageTransitionStyle.DEPTH,
            PageTransitionStyle.FADE
        )
        for (style in animatedStyles) {
            for (isRtl in listOf(false, true)) {
                val resting = computePageTransitionFrame(0f, isRtl, style)
                assertEquals(1f, resting.alpha, 0.001f)
                assertEquals(0f, resting.translationXFraction, 0.001f)
                assertEquals(0f, resting.rotationY, 0.001f)

                for (offscreen in listOf(-2f, -1f, 1f, 2f)) {
                    val frame = computePageTransitionFrame(offscreen, isRtl, style)
                    assertEquals("Offscreen $offscreen in $style must be invisible", 0f, frame.alpha, 0.001f)
                }
            }
        }
    }
}
