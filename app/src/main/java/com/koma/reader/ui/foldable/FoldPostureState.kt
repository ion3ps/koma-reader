package com.koma.reader.ui.foldable

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

data class FoldPostureState(
    val screenWidthDp: Int = 400,
    val screenHeightDp: Int = 800,
    val isUnfoldedOrWide: Boolean = false,
    val isDualPaneCapable: Boolean = false,
    val isTabletop: Boolean = false,
    val isBookPosture: Boolean = false,
    val hingeGapDp: Dp = 0.dp
) {
    val coverGridColumns: Int
        get() = when {
            screenWidthDp >= 900 -> 6
            screenWidthDp >= 600 -> 4
            screenWidthDp >= 420 -> 3
            else -> 3
        }
}

val LocalFoldPosture = staticCompositionLocalOf { FoldPostureState() }

@Composable
fun ProvideFoldPosture(
    activity: Activity,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    var foldingFeature by remember { mutableStateOf<FoldingFeature?>(null) }

    LaunchedEffect(activity) {
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .collect { info ->
                foldingFeature = info.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .firstOrNull()
            }
    }

    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    val feature = foldingFeature
    val isWide = widthDp >= 600
    val isBook = feature != null &&
        feature.state == FoldingFeature.State.HALF_OPENED &&
        feature.orientation == FoldingFeature.Orientation.VERTICAL
    val isTabletop = feature != null &&
        feature.state == FoldingFeature.State.HALF_OPENED &&
        feature.orientation == FoldingFeature.Orientation.HORIZONTAL

    val hingeGapDp = if (feature != null && feature.isSeparating && feature.orientation == FoldingFeature.Orientation.VERTICAL) {
        with(density) { feature.bounds.width().toDp() }
    } else {
        0.dp
    }

    val state = FoldPostureState(
        screenWidthDp = widthDp,
        screenHeightDp = heightDp,
        isUnfoldedOrWide = isWide || isBook,
        isDualPaneCapable = widthDp >= 640,
        isTabletop = isTabletop,
        isBookPosture = isBook,
        hingeGapDp = hingeGapDp
    )

    CompositionLocalProvider(LocalFoldPosture provides state) {
        content()
    }
}
