package com.koma.reader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarginCropperTest {

    @Test
    fun trimsUniformWhiteMarginsAroundDarkPanel() {
        val width = 200
        val height = 300
        val white = 0xFFFFFFFF.toInt()
        val ink = 0xFF1A1A1A.toInt()

        val bounds = MarginCropper.computeCropBounds(
            width = width,
            height = height,
            maxEdgeFraction = 0.14f,
            stride = 1
        ) { x, y ->
            if (x in 20 until 180 && y in 30 until 270) ink else white
        }

        assertEquals(20, bounds.left)
        assertEquals(30, bounds.top)
        assertEquals(160, bounds.width)
        assertEquals(240, bounds.height)
    }

    @Test
    fun respectsMaxEdgeCropCapOnFullWhiteImage() {
        val width = 200
        val height = 200
        val white = 0xFFFFFFFF.toInt()

        val bounds = MarginCropper.computeCropBounds(
            width = width,
            height = height,
            maxEdgeFraction = 0.14f,
            stride = 2
        ) { _, _ -> white }

        assertTrue(bounds.left <= 30)
        assertTrue(bounds.top <= 30)
        assertTrue(bounds.width >= 140)
        assertTrue(bounds.height >= 140)
    }
}
