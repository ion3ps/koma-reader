package com.koma.reader.ui.reader

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.ReaderBackground
import com.koma.reader.data.model.TapZoneLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class TapAction {
    NEXT,
    PREVIOUS,
    TOGGLE_HUD
}

object ReaderEffects {

    fun backgroundColor(bg: ReaderBackground): Color = when (bg) {
        ReaderBackground.BLACK -> Color.Black
        ReaderBackground.DARK_GRAY -> Color(0xFF1A1C1F)
        ReaderBackground.SEPIA -> Color(0xFFF3EAD8)
        ReaderBackground.WHITE -> Color.White
    }

    fun resolveTapAction(
        xFraction: Float,
        yFraction: Float,
        layout: TapZoneLayout,
        isRtl: Boolean
    ): TapAction {
        val x = xFraction.coerceIn(0f, 1f)
        val y = yFraction.coerceIn(0f, 1f)

        return when (layout) {
            TapZoneLayout.DISABLED -> TapAction.TOGGLE_HUD

            TapZoneLayout.STANDARD -> when {
                x < 0.28f -> if (isRtl) TapAction.NEXT else TapAction.PREVIOUS
                x > 0.72f -> if (isRtl) TapAction.PREVIOUS else TapAction.NEXT
                else -> TapAction.TOGGLE_HUD
            }

            TapZoneLayout.EDGE -> when {
                x < 0.18f -> if (isRtl) TapAction.NEXT else TapAction.PREVIOUS
                x > 0.82f -> if (isRtl) TapAction.PREVIOUS else TapAction.NEXT
                else -> TapAction.TOGGLE_HUD
            }

            TapZoneLayout.L_SHAPED -> {
                // Center box opens HUD; top strip goes back; bottom + side advances for easy one-handed reading
                if (x in 0.30f..0.70f && y in 0.30f..0.68f) {
                    TapAction.TOGGLE_HUD
                } else if (y < 0.30f) {
                    TapAction.PREVIOUS
                } else if (y > 0.68f) {
                    TapAction.NEXT
                } else {
                    if (x < 0.30f) {
                        if (isRtl) TapAction.NEXT else TapAction.PREVIOUS
                    } else {
                        if (isRtl) TapAction.PREVIOUS else TapAction.NEXT
                    }
                }
            }
        }
    }

    /**
     * Composes a GPU ColorFilter for scan contrast enhancement, sepia/warmth, grayscale, and invert.
     * Returns null when all filters are at neutral defaults so zero extra shader work is performed.
     */
    fun buildColorFilter(
        warmTintFraction: Float,
        contrastBoost: Float,
        grayscale: Boolean,
        invertColors: Boolean
    ): ColorFilter? {
        val warm = warmTintFraction.coerceIn(0f, 0.65f)
        val contrast = contrastBoost.coerceIn(0.8f, 1.5f)
        if (warm < 0.01f && abs(contrast - 1f) < 0.01f && !grayscale && !invertColors) {
            return null
        }

        val combined = ColorMatrix()

        if (grayscale) {
            val sat = ColorMatrix().apply { setToSaturation(0f) }
            combined.timesAssign(sat)
        }

        if (abs(contrast - 1f) >= 0.01f) {
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val cMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.timesAssign(cMatrix)
        }

        if (warm >= 0.01f) {
            // Soft warm paper / blue-light reduction
            val gScale = 1f - (warm * 0.14f)
            val bScale = 1f - (warm * 0.38f)
            val warmMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.timesAssign(warmMatrix)
        }

        if (invertColors) {
            val inv = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            combined.timesAssign(inv)
        }

        return ColorFilter.colorMatrix(combined)
    }
}

data class PageTransitionFrame(
    val alpha: Float = 1f,
    val translationXFraction: Float = 0f,
    val scale: Float = 1f,
    val rotationY: Float = 0f,
    val pivotX: Float = 0.5f,
    val zIndex: Float = 0f
)

fun computePageTransitionFrame(
    rawOffset: Float,
    isRtl: Boolean,
    style: PageTransitionStyle
): PageTransitionFrame {
    if (style == PageTransitionStyle.SLIDE || style == PageTransitionStyle.NONE) {
        return PageTransitionFrame()
    }

    val absOffset = abs(rawOffset)
    if (absOffset >= 0.999f) {
        return PageTransitionFrame(alpha = 0f, zIndex = -1f)
    }
    if (absOffset < 0.0005f) {
        return PageTransitionFrame(alpha = 1f, zIndex = 1f)
    }

    val dirSign = if (isRtl) -1f else 1f
    return when (style) {
        PageTransitionStyle.BOOK_FLIP -> {
            if (rawOffset > 0f) {
                // Outgoing page stays pinned at spine and rotates 90 degrees away
                PageTransitionFrame(
                    alpha = if (rawOffset > 0.94f) ((1f - rawOffset) / 0.06f).coerceIn(0f, 1f) else 1f,
                    translationXFraction = rawOffset * dirSign,
                    scale = 1f,
                    rotationY = (-90f * rawOffset * dirSign).coerceIn(-90f, 90f),
                    pivotX = if (isRtl) 1f else 0f,
                    zIndex = 2f
                )
            } else {
                // Incoming page sits flat underneath and subtly scales up into focus
                PageTransitionFrame(
                    alpha = 1f,
                    translationXFraction = rawOffset * dirSign,
                    scale = 0.96f + 0.04f * (1f - absOffset),
                    rotationY = 0f,
                    pivotX = 0.5f,
                    zIndex = 1f
                )
            }
        }

        PageTransitionStyle.DEPTH -> {
            if (rawOffset <= 0f) {
                // Incoming page slides smoothly over the outgoing page
                PageTransitionFrame(
                    alpha = 1f,
                    translationXFraction = 0f,
                    scale = 1f,
                    zIndex = 2f
                )
            } else {
                // Outgoing page stays anchored, recedes slightly, and fades out
                PageTransitionFrame(
                    alpha = (1f - absOffset).coerceIn(0f, 1f),
                    translationXFraction = rawOffset * dirSign,
                    scale = 1f - (0.08f * absOffset),
                    zIndex = 1f
                )
            }
        }

        PageTransitionStyle.FADE -> {
            PageTransitionFrame(
                alpha = (1f - absOffset).coerceIn(0f, 1f),
                translationXFraction = rawOffset * dirSign,
                zIndex = if (rawOffset >= 0f) 2f else 1f
            )
        }

        else -> PageTransitionFrame()
    }
}

fun Modifier.pageTransitionEffect(
    pagerState: PagerState,
    page: Int,
    isRtl: Boolean,
    style: PageTransitionStyle
): Modifier {
    if (style == PageTransitionStyle.SLIDE || style == PageTransitionStyle.NONE) {
        return this
    }

    val staticZ = when (style) {
        PageTransitionStyle.BOOK_FLIP -> if (page == pagerState.currentPage) 2f else 1f
        PageTransitionStyle.DEPTH -> if (page == pagerState.currentPage) 1f else 2f
        else -> if (page == pagerState.currentPage) 2f else 1f
    }

    return this
        .zIndex(staticZ)
        .graphicsLayer {
            val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val frame = computePageTransitionFrame(rawOffset, isRtl, style)
            cameraDistance = 18f * density
            alpha = frame.alpha
            translationX = size.width * frame.translationXFraction
            scaleX = frame.scale
            scaleY = frame.scale
            rotationY = frame.rotationY
            transformOrigin = TransformOrigin(frame.pivotX, 0.5f)
        }
}

object PageExporter {
    suspend fun savePageToGallery(
        context: Context,
        imageLoader: ImageLoader,
        model: Any,
        fileNamePrefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeBitmap(context, imageLoader, model)
            val safeName = fileNamePrefix.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val fileName = "${safeName}_${System.currentTimeMillis()}.png"

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Koma")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create gallery entry")

            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: error("Could not write image")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }

            "Saved to Pictures/Koma"
        }
    }

    suspend fun sharePage(
        context: Context,
        imageLoader: ImageLoader,
        model: Any,
        fileNamePrefix: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeBitmap(context, imageLoader, model)
            val shareDir = File(context.cacheDir, "shared_pages").apply { mkdirs() }
            val safeName = fileNamePrefix.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val file = File(shareDir, "${safeName}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Page").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private suspend fun decodeBitmap(
        context: Context,
        imageLoader: ImageLoader,
        model: Any
    ): Bitmap {
        val request = ImageRequest.Builder(context)
            .data(model)
            .allowHardware(false)
            .build()
        val result = imageLoader.execute(request)
        val image = result.image ?: error("Failed to load page image")
        return image.toBitmap()
    }
}
