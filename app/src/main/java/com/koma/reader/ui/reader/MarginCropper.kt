package com.koma.reader.ui.reader

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.abs
import kotlin.math.roundToInt

data class CropBounds(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

object MarginCropper {
    /**
     * Scans the outer borders of an image to trim uniform white or black scanner margins.
     * Caps each edge crop to [maxEdgeFraction] so intentional full-bleed white artwork is never lost.
     */
    fun computeCropBounds(
        width: Int,
        height: Int,
        maxEdgeFraction: Float = 0.14f,
        tolerance: Int = 26,
        stride: Int = 4,
        pixelAt: (x: Int, y: Int) -> Int
    ): CropBounds {
        if (width < 32 || height < 32) {
            return CropBounds(0, 0, width, height)
        }

        val maxX = (width * maxEdgeFraction).roundToInt().coerceAtLeast(1)
        val maxY = (height * maxEdgeFraction).roundToInt().coerceAtLeast(1)
        val step = stride.coerceAtLeast(1)

        val bg = dominantCornerColor(width, height, pixelAt)
        if (!isLikelyMarginColor(bg)) {
            return CropBounds(0, 0, width, height)
        }

        var top = 0
        while (top < maxY && isRowUniform(top, width, step, bg, tolerance, pixelAt)) {
            top += step
        }

        var bottom = height - 1
        while (bottom > height - 1 - maxY && bottom > top + 32 &&
            isRowUniform(bottom, width, step, bg, tolerance, pixelAt)
        ) {
            bottom -= step
        }

        var left = 0
        while (left < maxX && isColUniform(left, top, bottom, step, bg, tolerance, pixelAt)) {
            left += step
        }

        var right = width - 1
        while (right > width - 1 - maxX && right > left + 32 &&
            isColUniform(right, top, bottom, step, bg, tolerance, pixelAt)
        ) {
            right -= step
        }

        val cropW = (right - left + 1).coerceIn(1, width - left)
        val cropH = (bottom - top + 1).coerceIn(1, height - top)
        return CropBounds(left = left, top = top, width = cropW, height = cropH)
    }

    private fun dominantCornerColor(width: Int, height: Int, pixelAt: (Int, Int) -> Int): Int {
        val c1 = pixelAt(1, 1)
        val c2 = pixelAt(width - 2, 1)
        val c3 = pixelAt(1, height - 2)
        val c4 = pixelAt(width - 2, height - 2)
        return if (colorClose(c1, c2, 24) || colorClose(c1, c3, 24)) c1 else c4
    }

    private fun isLikelyMarginColor(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val maxDiff = maxOf(abs(r - g), abs(g - b), abs(r - b))
        if (maxDiff > 22) return false
        val luma = (r + g + b) / 3
        return luma >= 225 || luma <= 30
    }

    private fun isRowUniform(
        y: Int,
        width: Int,
        step: Int,
        bg: Int,
        tolerance: Int,
        pixelAt: (Int, Int) -> Int
    ): Boolean {
        var mismatches = 0
        var total = 0
        var x = 0
        while (x < width) {
            total++
            if (!colorClose(pixelAt(x, y), bg, tolerance)) {
                mismatches++
                if (mismatches > (total / 25).coerceAtLeast(2)) return false
            }
            x += step
        }
        return true
    }

    private fun isColUniform(
        x: Int,
        top: Int,
        bottom: Int,
        step: Int,
        bg: Int,
        tolerance: Int,
        pixelAt: (Int, Int) -> Int
    ): Boolean {
        var mismatches = 0
        var total = 0
        var y = top
        while (y <= bottom) {
            total++
            if (!colorClose(pixelAt(x, y), bg, tolerance)) {
                mismatches++
                if (mismatches > (total / 25).coerceAtLeast(2)) return false
            }
            y += step
        }
        return true
    }

    private fun colorClose(c1: Int, c2: Int, tolerance: Int): Boolean {
        val r1 = (c1 shr 16) and 0xFF
        val g1 = (c1 shr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 shr 16) and 0xFF
        val g2 = (c2 shr 8) and 0xFF
        val b2 = c2 and 0xFF
        return abs(r1 - r2) <= tolerance && abs(g1 - g2) <= tolerance && abs(b1 - b2) <= tolerance
    }
}

class AutoCropTransformation : Transformation() {
    override val cacheKey: String = "koma_auto_crop_v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        val pixels = IntArray(w * h)
        input.getPixels(pixels, 0, w, 0, 0, w, h)
        val bounds = MarginCropper.computeCropBounds(w, h) { x, y -> pixels[y * w + x] }
        if (bounds.left == 0 && bounds.top == 0 && bounds.width == w && bounds.height == h) {
            return input
        }
        return Bitmap.createBitmap(input, bounds.left, bounds.top, bounds.width, bounds.height)
    }
}

enum class HorizontalHalf {
    LEFT,
    RIGHT
}

class SplitHalfTransformation(
    private val half: HorizontalHalf
) : Transformation() {
    override val cacheKey: String = "koma_split_half_${half.name}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < 4) return input
        val halfW = w / 2
        val startX = if (half == HorizontalHalf.LEFT) 0 else halfW
        val actualW = if (half == HorizontalHalf.LEFT) halfW else (w - halfW)
        return Bitmap.createBitmap(input, startX, 0, actualW, h)
    }
}
