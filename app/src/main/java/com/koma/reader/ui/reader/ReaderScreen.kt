package com.koma.reader.ui.reader

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.transformations
import com.koma.reader.data.local.PageBookmarkEntity
import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.ReaderBackground
import com.koma.reader.data.model.ReadingDirection
import com.koma.reader.data.model.TapZoneLayout
import com.koma.reader.ui.foldable.LocalFoldPosture
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    registerVolumeHandler: (((Boolean) -> Boolean)?) -> Unit = {},
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val bookmarks by viewModel.seriesBookmarks.collectAsState()
    val foldPosture = LocalFoldPosture.current
    val context = LocalContext.current
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isCurrentPageBookmarked = remember(bookmarks, state.chapterId, state.currentPage) {
        bookmarks.any { it.chapterId == state.chapterId && it.pageIndex == state.currentPage }
    }

    val colorFilter = remember(state.warmTintFraction, state.contrastBoost, state.grayscale, state.invertColors) {
        ReaderEffects.buildColorFilter(
            warmTintFraction = state.warmTintFraction,
            contrastBoost = state.contrastBoost,
            grayscale = state.grayscale,
            invertColors = state.invertColors
        )
    }

    val canvasBackground = remember(state.readerBackground) {
        ReaderEffects.backgroundColor(state.readerBackground)
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    DisposableEffect(state.keepScreenOn, state.isHudVisible) {
        val activity = context as? Activity
        val window = activity?.window
        if (window != null) {
            if (state.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (state.isHudVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val w = (context as? Activity)?.window
            w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (w != null) {
                WindowCompat.getInsetsController(w, w.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val slots = remember(
        state.totalPages,
        state.widePages,
        state.direction,
        foldPosture.isUnfoldedOrWide,
        state.dualPageWhenUnfolded,
        state.autoSplitWideSpreads,
        state.spreadOffset
    ) {
        SpreadLayoutEngine.buildSlots(
            pageCount = state.totalPages,
            widePages = state.widePages,
            direction = state.direction,
            isUnfolded = foldPosture.isUnfoldedOrWide,
            dualPageWhenUnfolded = state.dualPageWhenUnfolded,
            autoSplitWideSpreads = state.autoSplitWideSpreads,
            spreadOffset = state.spreadOffset
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground)
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            state.error != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.error.orEmpty(),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onBack) {
                        Text("Go Back")
                    }
                }
            }

            state.direction == ReadingDirection.WEBTOON -> {
                WebtoonReaderCanvas(
                    state = state,
                    isUnfolded = foldPosture.isUnfoldedOrWide,
                    colorFilter = colorFilter,
                    viewModel = viewModel,
                    registerVolumeHandler = registerVolumeHandler
                )
            }

            else -> {
                PagedReaderCanvas(
                    state = state,
                    slots = slots,
                    hingeGapDp = foldPosture.hingeGapDp,
                    colorFilter = colorFilter,
                    viewModel = viewModel,
                    registerVolumeHandler = registerVolumeHandler
                )
            }
        }

        // Extra-dim OLED night overlay (below Android system minimum brightness)
        if (state.extraDimFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = state.extraDimFraction))
            )
        }

        // Subtle always-visible page indicator when HUD is hidden
        if (!state.isHudVisible && !state.isLoading && state.totalPages > 0) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(12.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.64f),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.incognitoMode) {
                        Text(
                            text = "INCOGNITO",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(
                        text = "${state.currentPage + 1} / ${state.totalPages}",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // Top floating pill HUD
        AnimatedVisibility(
            visible = state.isHudVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.seriesName.ifBlank { "Reader" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.incognitoMode) "${state.chapterTitle} · Incognito" else state.chapterTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { viewModel.toggleCurrentPageBookmark() }) {
                        Icon(
                            imageVector = if (isCurrentPageBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark Page",
                            tint = if (isCurrentPageBookmarked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.toggleAutoCrop() }) {
                        Icon(
                            imageVector = Icons.Rounded.Crop,
                            contentDescription = "Auto-Crop Margins",
                            tint = if (state.autoCropMargins) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (foldPosture.isUnfoldedOrWide && state.direction != ReadingDirection.WEBTOON) {
                        IconButton(onClick = { viewModel.toggleSpreadOffset() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = "Shift Dual-Page Offset",
                                tint = if (state.spreadOffset) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Reader Settings",
                            tint = if (showSettingsSheet) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Bottom floating pill HUD
        AnimatedVisibility(
            visible = state.isHudVisible && state.totalPages > 0,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = { viewModel.openPreviousChapter() },
                            enabled = state.previousChapterId != null
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous Chapter")
                        }

                        Slider(
                            value = state.currentPage.toFloat(),
                            onValueChange = { viewModel.onPageChanged(it.roundToInt()) },
                            valueRange = 0f..(state.totalPages - 1).coerceAtLeast(1).toFloat(),
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = { viewModel.openNextChapter() },
                            enabled = state.nextChapterId != null
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next Chapter")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Page ${state.currentPage + 1} / ${state.totalPages}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showSettingsSheet = true }) {
                                Icon(
                                    Icons.Rounded.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Layout", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { showBookmarksSheet = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Bookmarks,
                                    contentDescription = "Bookmarks",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.saveCurrentPageToGallery() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.SaveAlt,
                                    contentDescription = "Save Page",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.shareCurrentPage() },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = "Share Page",
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 72.dp)
        )

        // In-screen animated Settings Sheet (no separate Dialog window, zero immersive-bar flicker)
        ReaderOverlaySheet(
            visible = showSettingsSheet,
            title = "Reader Settings",
            onDismiss = { showSettingsSheet = false }
        ) {
            ReaderSettingsSheetContent(
                state = state,
                isUnfolded = foldPosture.isUnfoldedOrWide,
                viewModel = viewModel
            )
        }

        // In-screen animated Bookmarks Sheet
        ReaderOverlaySheet(
            visible = showBookmarksSheet,
            title = "Bookmarked Pages",
            onDismiss = { showBookmarksSheet = false }
        ) {
            BookmarksSheetContent(
                bookmarks = bookmarks,
                onSelect = { bm ->
                    showBookmarksSheet = false
                    viewModel.jumpToBookmark(bm)
                },
                onDelete = { viewModel.deleteBookmark(it) }
            )
        }
    }
}

@Composable
private fun ReaderOverlaySheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = title, style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                    content()
                }
            }
        }
    }
}

@Composable
private fun PagedReaderCanvas(
    state: ReaderUiState,
    slots: List<ReaderSlot>,
    hingeGapDp: Dp,
    colorFilter: ColorFilter?,
    viewModel: ReaderViewModel,
    registerVolumeHandler: (((Boolean) -> Boolean)?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val initialSlot = remember(state.chapterId, slots.size) {
        SpreadLayoutEngine.findSlotIndexForPage(slots, state.currentPage)
    }
    val pagerState = rememberPagerState(
        initialPage = initialSlot.coerceIn(0, (slots.size - 1).coerceAtLeast(0)),
        pageCount = { slots.size.coerceAtLeast(1) }
    )

    LaunchedEffect(slots, state.currentPage) {
        if (slots.isEmpty()) return@LaunchedEffect
        val targetSlot = SpreadLayoutEngine.findSlotIndexForPage(slots, state.currentPage)
        val currentSlot = pagerState.currentPage
        if (currentSlot !in slots.indices || state.currentPage !in slots[currentSlot].containedPages) {
            pagerState.scrollToPage(targetSlot)
        }
    }

    LaunchedEffect(pagerState, slots) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { slotIdx ->
                val slot = slots.getOrNull(slotIdx) ?: return@collect
                viewModel.onPageChanged(slot.primaryPageIndex)
            }
    }

    fun navigateToSlot(target: Int) {
        scope.launch {
            if (state.pageTransition == PageTransitionStyle.NONE) {
                pagerState.scrollToPage(target)
            } else {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    fun stepForward() {
        val next = pagerState.currentPage + 1
        if (next < slots.size) {
            navigateToSlot(next)
        } else if (state.nextChapterId != null) {
            viewModel.openNextChapter()
        }
    }

    fun stepBackward() {
        val prev = pagerState.currentPage - 1
        if (prev >= 0) {
            navigateToSlot(prev)
        } else if (state.previousChapterId != null) {
            viewModel.openPreviousChapter()
        }
    }

    DisposableEffect(state.volumeKeyNavigation, slots.size, state.pageTransition) {
        if (state.volumeKeyNavigation) {
            registerVolumeHandler { isVolumeUp ->
                if (isVolumeUp) stepBackward() else stepForward()
                true
            }
        } else {
            registerVolumeHandler(null)
        }
        onDispose { registerVolumeHandler(null) }
    }

    val isRtl = state.direction == ReadingDirection.RTL
    val canvasBg = remember(state.readerBackground) { ReaderEffects.backgroundColor(state.readerBackground) }

    HorizontalPager(
        state = pagerState,
        reverseLayout = isRtl,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize()
    ) { slotIndex ->
        val slot = slots.getOrNull(slotIndex) ?: return@HorizontalPager

        ZoomablePageBox(
            modifier = Modifier
                .pageTransitionEffect(
                    pagerState = pagerState,
                    page = slotIndex,
                    isRtl = isRtl,
                    style = state.pageTransition
                )
                .background(canvasBg)
                .clipToBounds(),
            onTap = { xFrac, yFrac ->
                when (ReaderEffects.resolveTapAction(xFrac, yFrac, state.tapZoneLayout, isRtl)) {
                    TapAction.TOGGLE_HUD -> viewModel.toggleHud()
                    TapAction.NEXT -> stepForward()
                    TapAction.PREVIOUS -> stepBackward()
                }
            }
        ) {
            when (slot) {
                is ReaderSlot.SinglePage -> {
                    ReaderPageImage(
                        pageIndex = slot.pageIndex,
                        model = viewModel.pageModel(slot.pageIndex),
                        autoCrop = state.autoCropMargins,
                        splitHalf = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        onDimensions = { w, h -> viewModel.reportPageDimensions(slot.pageIndex, w, h) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is ReaderSlot.WideSinglePage -> {
                    ReaderPageImage(
                        pageIndex = slot.pageIndex,
                        model = viewModel.pageModel(slot.pageIndex),
                        autoCrop = state.autoCropMargins,
                        splitHalf = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        onDimensions = { w, h -> viewModel.reportPageDimensions(slot.pageIndex, w, h) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is ReaderSlot.SplitSpreadHalf -> {
                    ReaderPageImage(
                        pageIndex = slot.pageIndex,
                        model = viewModel.pageModel(slot.pageIndex),
                        autoCrop = false,
                        splitHalf = slot.half,
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        onDimensions = { w, h -> viewModel.reportPageDimensions(slot.pageIndex, w, h) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is ReaderSlot.DualPage -> {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReaderPageImage(
                            pageIndex = slot.leftPageIndex,
                            model = viewModel.pageModel(slot.leftPageIndex),
                            autoCrop = state.autoCropMargins,
                            splitHalf = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = colorFilter,
                            alignment = Alignment.CenterEnd,
                            onDimensions = { w, h -> viewModel.reportPageDimensions(slot.leftPageIndex, w, h) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        if (hingeGapDp > 0.dp) {
                            Spacer(modifier = Modifier.width(hingeGapDp))
                        }
                        ReaderPageImage(
                            pageIndex = slot.rightPageIndex,
                            model = viewModel.pageModel(slot.rightPageIndex),
                            autoCrop = state.autoCropMargins,
                            splitHalf = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = colorFilter,
                            alignment = Alignment.CenterStart,
                            onDimensions = { w, h -> viewModel.reportPageDimensions(slot.rightPageIndex, w, h) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebtoonReaderCanvas(
    state: ReaderUiState,
    isUnfolded: Boolean,
    colorFilter: ColorFilter?,
    viewModel: ReaderViewModel,
    registerVolumeHandler: (((Boolean) -> Boolean)?) -> Unit
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentPage)
    val scope = rememberCoroutineScope()

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx < state.totalPages) {
                    viewModel.onPageChanged(idx)
                }
            }
    }

    DisposableEffect(state.volumeKeyNavigation, state.totalPages) {
        if (state.volumeKeyNavigation) {
            registerVolumeHandler { isVolumeUp ->
                val target = if (isVolumeUp) {
                    (listState.firstVisibleItemIndex - 1).coerceAtLeast(0)
                } else {
                    (listState.firstVisibleItemIndex + 1).coerceAtMost((state.totalPages - 1).coerceAtLeast(0))
                }
                scope.launch { listState.animateScrollToItem(target) }
                true
            }
        } else {
            registerVolumeHandler(null)
        }
        onDispose { registerVolumeHandler(null) }
    }

    val widthFraction = if (isUnfolded) state.webtoonMaxWidthFraction else 1f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { viewModel.toggleHud() },
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(widthFraction),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(count = state.totalPages, key = { "${state.chapterId}_$it" }) { pageIndex ->
                ReaderPageImage(
                    pageIndex = pageIndex,
                    model = viewModel.pageModel(pageIndex),
                    autoCrop = state.autoCropMargins,
                    splitHalf = null,
                    contentScale = ContentScale.FillWidth,
                    colorFilter = colorFilter,
                    onDimensions = { _, _ -> },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (state.nextChapterId != null) {
                item(key = "next_chapter_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(onClick = { viewModel.openNextChapter() }) {
                            Text("Next Chapter")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPageImage(
    pageIndex: Int,
    model: Any,
    autoCrop: Boolean,
    splitHalf: HorizontalHalf?,
    contentScale: ContentScale,
    colorFilter: ColorFilter?,
    onDimensions: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center
) {
    val context = LocalContext.current
    val request = remember(model, autoCrop, splitHalf) {
        ImageRequest.Builder(context)
            .data(model)
            .apply {
                val transforms = buildList {
                    if (autoCrop && splitHalf == null) add(AutoCropTransformation())
                    if (splitHalf != null) add(SplitHalfTransformation(splitHalf))
                }
                if (transforms.isNotEmpty()) {
                    transformations(transforms)
                }
            }
            .build()
    }

    SubcomposeAsyncImage(
        model = request,
        contentDescription = "Page ${pageIndex + 1}",
        contentScale = contentScale,
        alignment = alignment,
        colorFilter = colorFilter,
        modifier = modifier,
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        },
        onSuccess = { success ->
            val size = success.painter.intrinsicSize
            if (size.width > 0f && size.height > 0f && splitHalf == null) {
                onDimensions(size.width.roundToInt(), size.height.roundToInt())
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderSettingsSheetContent(
    state: ReaderUiState,
    isUnfolded: Boolean,
    viewModel: ReaderViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Layout") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Visuals") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Controls") })
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    Text("Reading Mode (per series)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadingDirection.entries.forEach { dir ->
                            FilterChip(
                                selected = state.direction == dir,
                                onClick = { viewModel.setDirection(dir) },
                                label = {
                                    Text(
                                        when (dir) {
                                            ReadingDirection.RTL -> "Manga (RTL)"
                                            ReadingDirection.LTR -> "Comic (LTR)"
                                            ReadingDirection.WEBTOON -> "Webtoon"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    if (state.direction != ReadingDirection.WEBTOON) {
                        Text("Page Flip Animation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PageTransitionStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = state.pageTransition == style,
                                    onClick = { viewModel.setPageTransition(style) },
                                    label = {
                                        Text(
                                            when (style) {
                                                PageTransitionStyle.BOOK_FLIP -> "Book Flip 3D"
                                                PageTransitionStyle.DEPTH -> "Depth Stack"
                                                PageTransitionStyle.SLIDE -> "Slide"
                                                PageTransitionStyle.FADE -> "Fade"
                                                PageTransitionStyle.NONE -> "Instant"
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    SettingToggleRow(
                        title = "Auto-crop margins",
                        subtitle = "Trims white/black borders on scans",
                        checked = state.autoCropMargins,
                        onCheckedChange = { viewModel.toggleAutoCrop() }
                    )

                    if (state.direction != ReadingDirection.WEBTOON) {
                        SettingToggleRow(
                            title = "Dual-page spreads when unfolded",
                            subtitle = "Pairs single pages on Galaxy Z Fold inner screen",
                            checked = state.dualPageWhenUnfolded,
                            onCheckedChange = { viewModel.toggleDualPageWhenUnfolded() }
                        )
                        if (isUnfolded && state.dualPageWhenUnfolded) {
                            SettingToggleRow(
                                title = "Shift spread offset",
                                subtitle = "Show page 1 solo so 2-page spreads align",
                                checked = state.spreadOffset,
                                onCheckedChange = { viewModel.toggleSpreadOffset() }
                            )
                        }
                    } else if (isUnfolded) {
                        LabeledSlider(
                            label = "Unfolded Webtoon Width",
                            valueLabel = "${(state.webtoonMaxWidthFraction * 100).roundToInt()}%",
                            value = state.webtoonMaxWidthFraction,
                            range = 0.45f..1.0f,
                            onChange = viewModel::setWebtoonWidthFraction
                        )
                    }
                }

                1 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Background Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { viewModel.resetVisualFilters() }) {
                            Text("Reset Filters")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReaderBackground.entries.forEach { bg ->
                            FilterChip(
                                selected = state.readerBackground == bg,
                                onClick = { viewModel.setReaderBackground(bg) },
                                label = {
                                    Text(
                                        when (bg) {
                                            ReaderBackground.BLACK -> "OLED Black"
                                            ReaderBackground.DARK_GRAY -> "Dark Gray"
                                            ReaderBackground.SEPIA -> "Warm Paper"
                                            ReaderBackground.WHITE -> "White"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    LabeledSlider(
                        label = "Extra Dim (Night OLED)",
                        valueLabel = "${(state.extraDimFraction * 100).roundToInt()}%",
                        value = state.extraDimFraction,
                        range = 0f..0.75f,
                        onChange = viewModel::setExtraDim
                    )
                    LabeledSlider(
                        label = "Warmth / Blue-Light Filter",
                        valueLabel = "${(state.warmTintFraction * 100).roundToInt()}%",
                        value = state.warmTintFraction,
                        range = 0f..0.65f,
                        onChange = viewModel::setWarmTint
                    )
                    LabeledSlider(
                        label = "Scan Contrast Boost",
                        valueLabel = "${(state.contrastBoost * 100).roundToInt()}%",
                        value = state.contrastBoost,
                        range = 0.8f..1.5f,
                        onChange = viewModel::setContrastBoost
                    )

                    SettingToggleRow(
                        title = "Grayscale / E-Ink Mode",
                        subtitle = "Render pages in clean monochrome",
                        checked = state.grayscale,
                        onCheckedChange = { viewModel.toggleGrayscale() }
                    )
                    SettingToggleRow(
                        title = "Invert Colors",
                        subtitle = "Dark-mode manga (turns white pages black)",
                        checked = state.invertColors,
                        onCheckedChange = { viewModel.toggleInvertColors() }
                    )
                }

                2 -> {
                    Text("Tap Zone Layout", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TapZoneLayout.entries.forEach { layout ->
                            FilterChip(
                                selected = state.tapZoneLayout == layout,
                                onClick = { viewModel.setTapZoneLayout(layout) },
                                label = {
                                    Text(
                                        when (layout) {
                                            TapZoneLayout.STANDARD -> "Standard"
                                            TapZoneLayout.L_SHAPED -> "L-Shaped (One-Hand)"
                                            TapZoneLayout.EDGE -> "Edges Only"
                                            TapZoneLayout.DISABLED -> "Disabled"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    SettingToggleRow(
                        title = "Incognito Mode",
                        subtitle = "Pause reading progress sync with Kavita",
                        checked = state.incognitoMode,
                        onCheckedChange = { viewModel.toggleIncognito() }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BookmarksSheetContent(
    bookmarks: List<PageBookmarkEntity>,
    onSelect: (PageBookmarkEntity) -> Unit,
    onDelete: (PageBookmarkEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (bookmarks.isEmpty()) {
            Text(
                text = "Tap the bookmark icon in the reader bar to save favorite panels or pages.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 20.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                items(bookmarks, key = { it.id }) { bm ->
                    ListItem(
                        headlineContent = { Text("${bm.chapterTitle} · Page ${bm.pageIndex + 1}") },
                        trailingContent = {
                            IconButton(onClick = { onDelete(bm) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Bookmark")
                            }
                        },
                        modifier = Modifier.clickable { onSelect(bm) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
