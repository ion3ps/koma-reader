package com.koma.reader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

@Composable
fun ZoomablePageBox(
    modifier: Modifier = Modifier,
    minScale: Float = 1f,
    maxScale: Float = 4.5f,
    onTap: (xFraction: Float, yFraction: Float) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = ((containerSize.width * targetScale) - containerSize.width) / 2f
        val maxY = ((containerSize.height * targetScale) - containerSize.height) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val target = 2.4f
                            val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
                            val desired = (center - tap) * (target - 1f)
                            scale = target
                            offset = clampOffset(desired, target)
                        }
                    },
                    onTap = { tap ->
                        val width = containerSize.width.coerceAtLeast(1)
                        val height = containerSize.height.coerceAtLeast(1)
                        onTap(tap.x / width.toFloat(), tap.y / height.toFloat())
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pointerCount >= 2) {
                            val newScale = (scale * zoomChange).coerceIn(minScale, maxScale)
                            scale = newScale
                            offset = clampOffset(offset + panChange, newScale)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        } else if (scale > 1.02f) {
                            val maxX = ((containerSize.width * scale) - containerSize.width) / 2f
                            val proposed = offset + panChange
                            val clamped = clampOffset(proposed, scale)
                            val hitHorizontalEdge = abs(proposed.x) > maxX + 12f && abs(panChange.x) > abs(panChange.y)
                            offset = clamped
                            if (!hitHorizontalEdge) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
