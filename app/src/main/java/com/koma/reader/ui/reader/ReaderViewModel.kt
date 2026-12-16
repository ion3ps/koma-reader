package com.koma.reader.ui.reader

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.transformations
import com.koma.reader.data.download.DownloadManager
import com.koma.reader.data.download.DownloadStorage
import com.koma.reader.data.local.BookmarkDao
import com.koma.reader.data.local.CachedChapterEntity
import com.koma.reader.data.local.PageBookmarkEntity
import com.koma.reader.data.local.PreferencesStore
import com.koma.reader.data.local.SeriesReaderSettingsEntity
import com.koma.reader.data.local.UserPreferences
import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.ReaderBackground
import com.koma.reader.data.model.ReadingDirection
import com.koma.reader.data.model.TapZoneLayout
import com.koma.reader.data.remote.KavitaImageUrlProvider
import com.koma.reader.data.repository.KavitaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val seriesId: Int = 0,
    val libraryId: Int = 0,
    val volumeId: Int = 0,
    val chapterId: Int = 0,
    val seriesName: String = "",
    val chapterTitle: String = "",
    val totalPages: Int = 0,
    val currentPage: Int = 0,
    val widePages: Set<Int> = emptySet(),
    val direction: ReadingDirection = ReadingDirection.RTL,
    val autoCropMargins: Boolean = false,
    val dualPageWhenUnfolded: Boolean = true,
    val autoSplitWideSpreads: Boolean = true,
    val spreadOffset: Boolean = false,
    val webtoonMaxWidthFraction: Float = 0.72f,
    val keepScreenOn: Boolean = true,
    val volumeKeyNavigation: Boolean = true,
    val pageTransition: PageTransitionStyle = PageTransitionStyle.BOOK_FLIP,
    val tapZoneLayout: TapZoneLayout = TapZoneLayout.STANDARD,
    val readerBackground: ReaderBackground = ReaderBackground.BLACK,
    val extraDimFraction: Float = 0f,
    val warmTintFraction: Float = 0f,
    val contrastBoost: Float = 1f,
    val grayscale: Boolean = false,
    val invertColors: Boolean = false,
    val incognitoMode: Boolean = false,
    val previousChapterId: Int? = null,
    val nextChapterId: Int? = null,
    val isHudVisible: Boolean = true,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val appContext: Context,
    private val repository: KavitaRepository,
    private val preferencesStore: PreferencesStore,
    private val downloadStorage: DownloadStorage,
    private val downloadManager: DownloadManager,
    private val bookmarkDao: BookmarkDao,
    private val imageUrlProvider: KavitaImageUrlProvider,
    val imageLoader: ImageLoader
) : ViewModel() {

    private val initialSeriesId: Int = savedStateHandle["seriesId"] ?: 0
    private val initialChapterId: Int = savedStateHandle["chapterId"] ?: 0

    private val _uiState = MutableStateFlow(
        ReaderUiState(seriesId = initialSeriesId, chapterId = initialChapterId)
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private val seriesIdFlow = MutableStateFlow(initialSeriesId)

    val seriesBookmarks: StateFlow<List<PageBookmarkEntity>> = seriesIdFlow.flatMapLatest { id ->
        if (id > 0) bookmarkDao.observeForSeries(id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var seriesChapters: List<CachedChapterEntity> = emptyList()
    private var saveProgressJob: Job? = null
    private var autoDownloadTriggeredForChapter: Int = -1
    private var finishedHandledForChapter: Int = -1

    init {
        loadChapter(initialSeriesId, initialChapterId)
    }

    fun loadChapter(seriesId: Int, chapterId: Int, startPageOverride: Int? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, chapterId = chapterId, widePages = emptySet()) }

            val globalPrefs: UserPreferences = preferencesStore.preferences.first()
            val seriesSettings = repository.observeSeriesReaderSettings(seriesId).first()

            val info = repository.getChapterInfoOrCached(chapterId)
            if (info == null || info.pages <= 0) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Unable to load chapter pages. Check connection or download chapter first."
                    )
                }
                return@launch
            }

            seriesIdFlow.value = info.seriesId

            val localChapters = repository.observeChapters(info.seriesId).first()
            if (localChapters.isEmpty()) {
                repository.loadSeriesFull(info.seriesId)
            }
            seriesChapters = repository.observeChapters(info.seriesId).first()
            val idx = seriesChapters.indexOfFirst { it.id == chapterId }
            val prevId = if (idx > 0) seriesChapters[idx - 1].id else null
            val nextId = if (idx >= 0 && idx < seriesChapters.lastIndex) seriesChapters[idx + 1].id else null

            val savedPage = (startPageOverride ?: repository.getChapterProgress(chapterId))
                .coerceIn(0, (info.pages - 1).coerceAtLeast(0))

            val title = buildString {
                if (info.chapterTitle.isNotBlank()) {
                    append(info.chapterTitle)
                } else if (info.chapterNumber.isNotBlank() && info.chapterNumber != "-100000") {
                    append("Chapter ${info.chapterNumber}")
                } else {
                    append("Chapter $chapterId")
                }
            }

            val inferredDirection = when (info.libraryType) {
                1, 4 -> ReadingDirection.LTR // Kavita Comic / ComicVine libraries
                else -> globalPrefs.defaultDirection
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = null,
                    seriesId = info.seriesId,
                    libraryId = info.libraryId,
                    volumeId = info.volumeId,
                    chapterId = chapterId,
                    seriesName = info.seriesName,
                    chapterTitle = title,
                    totalPages = info.pages,
                    currentPage = savedPage,
                    direction = seriesSettings?.readingDirection ?: inferredDirection,
                    autoCropMargins = seriesSettings?.autoCropMargins ?: globalPrefs.autoCropMargins,
                    dualPageWhenUnfolded = seriesSettings?.dualPageWhenUnfolded ?: globalPrefs.dualPageWhenUnfolded,
                    autoSplitWideSpreads = globalPrefs.autoSplitWideSpreads,
                    spreadOffset = seriesSettings?.spreadOffset ?: false,
                    webtoonMaxWidthFraction = seriesSettings?.webtoonMaxWidthFraction ?: globalPrefs.webtoonMaxWidthFraction,
                    keepScreenOn = globalPrefs.keepScreenOn,
                    volumeKeyNavigation = globalPrefs.volumeKeyNavigation,
                    pageTransition = globalPrefs.pageTransition,
                    tapZoneLayout = globalPrefs.tapZoneLayout,
                    readerBackground = globalPrefs.readerBackground,
                    extraDimFraction = globalPrefs.extraDimFraction,
                    warmTintFraction = globalPrefs.warmTintFraction,
                    contrastBoost = globalPrefs.contrastBoost,
                    grayscale = globalPrefs.grayscale,
                    invertColors = globalPrefs.invertColors,
                    incognitoMode = globalPrefs.incognitoMode,
                    previousChapterId = prevId,
                    nextChapterId = nextId,
                    isHudVisible = false
                )
            }

            prefetchAround(savedPage)
            triggerAutoDownloadIfNeeded(info.seriesId, chapterId)
        }
    }

    fun pageModel(pageIndex: Int): Any {
        val state = _uiState.value
        val localFile = downloadStorage.getLocalPageIfExists(state.seriesId, state.chapterId, pageIndex)
        return localFile ?: imageUrlProvider.readerPage(state.chapterId, pageIndex)
    }

    fun onPageChanged(pageIndex: Int) {
        val state = _uiState.value
        if (state.totalPages <= 0) return
        val clamped = pageIndex.coerceIn(0, state.totalPages - 1)
        if (clamped != state.currentPage) {
            _uiState.update { it.copy(currentPage = clamped) }
        }

        prefetchAround(clamped)

        if (state.incognitoMode) return

        saveProgressJob?.cancel()
        saveProgressJob = viewModelScope.launch {
            delay(350)
            val s = _uiState.value
            if (s.incognitoMode) return@launch
            val reportedPage = if (clamped >= s.totalPages - 1) s.totalPages else clamped
            repository.saveProgress(
                seriesId = s.seriesId,
                volumeId = s.volumeId,
                chapterId = s.chapterId,
                libraryId = s.libraryId,
                pageNum = reportedPage
            )
            if (clamped >= s.totalPages - 1 && finishedHandledForChapter != s.chapterId) {
                finishedHandledForChapter = s.chapterId
                seriesChapters.firstOrNull { it.id == s.chapterId }?.let { entity ->
                    downloadManager.handleChapterFinished(entity)
                }
            }
        }
    }

    fun reportPageDimensions(pageIndex: Int, width: Int, height: Int) {
        if (SpreadLayoutEngine.isWideSpread(width, height)) {
            if (pageIndex !in _uiState.value.widePages) {
                _uiState.update { it.copy(widePages = it.widePages + pageIndex) }
            }
        }
    }

    fun toggleHud() = _uiState.update { it.copy(isHudVisible = !it.isHudVisible) }

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    fun setDirection(direction: ReadingDirection) {
        _uiState.update { it.copy(direction = direction) }
        persistSeriesSettings()
    }

    fun toggleAutoCrop() {
        _uiState.update { it.copy(autoCropMargins = !it.autoCropMargins) }
        persistSeriesSettings()
    }

    fun toggleDualPageWhenUnfolded() {
        _uiState.update { it.copy(dualPageWhenUnfolded = !it.dualPageWhenUnfolded) }
        persistSeriesSettings()
    }

    fun toggleSpreadOffset() {
        _uiState.update { it.copy(spreadOffset = !it.spreadOffset) }
        persistSeriesSettings()
    }

    fun setWebtoonWidthFraction(fraction: Float) {
        val clamped = fraction.coerceIn(0.45f, 1.0f)
        _uiState.update { it.copy(webtoonMaxWidthFraction = clamped) }
        persistSeriesSettings()
    }

    fun setPageTransition(style: PageTransitionStyle) {
        _uiState.update { it.copy(pageTransition = style) }
        viewModelScope.launch { preferencesStore.setPageTransition(style) }
    }

    fun setTapZoneLayout(layout: TapZoneLayout) {
        _uiState.update { it.copy(tapZoneLayout = layout) }
        viewModelScope.launch { preferencesStore.setTapZoneLayout(layout) }
    }

    fun setReaderBackground(bg: ReaderBackground) {
        _uiState.update { it.copy(readerBackground = bg) }
        viewModelScope.launch { preferencesStore.setReaderBackground(bg) }
    }

    fun setExtraDim(value: Float) {
        val clamped = value.coerceIn(0f, 0.75f)
        _uiState.update { it.copy(extraDimFraction = clamped) }
        viewModelScope.launch { preferencesStore.setExtraDimFraction(clamped) }
    }

    fun setWarmTint(value: Float) {
        val clamped = value.coerceIn(0f, 0.65f)
        _uiState.update { it.copy(warmTintFraction = clamped) }
        viewModelScope.launch { preferencesStore.setWarmTintFraction(clamped) }
    }

    fun setContrastBoost(value: Float) {
        val clamped = value.coerceIn(0.8f, 1.5f)
        _uiState.update { it.copy(contrastBoost = clamped) }
        viewModelScope.launch { preferencesStore.setContrastBoost(clamped) }
    }

    fun toggleGrayscale() {
        val next = !_uiState.value.grayscale
        _uiState.update { it.copy(grayscale = next) }
        viewModelScope.launch { preferencesStore.setGrayscale(next) }
    }

    fun toggleInvertColors() {
        val next = !_uiState.value.invertColors
        _uiState.update { it.copy(invertColors = next) }
        viewModelScope.launch { preferencesStore.setInvertColors(next) }
    }

    fun toggleIncognito() {
        val next = !_uiState.value.incognitoMode
        _uiState.update {
            it.copy(
                incognitoMode = next,
                statusMessage = if (next) "Incognito ON — progress won't sync" else "Incognito OFF"
            )
        }
        viewModelScope.launch { preferencesStore.setIncognitoMode(next) }
    }

    fun resetVisualFilters() {
        _uiState.update {
            it.copy(
                extraDimFraction = 0f,
                warmTintFraction = 0f,
                contrastBoost = 1f,
                grayscale = false,
                invertColors = false
            )
        }
        viewModelScope.launch {
            preferencesStore.setExtraDimFraction(0f)
            preferencesStore.setWarmTintFraction(0f)
            preferencesStore.setContrastBoost(1f)
            preferencesStore.setGrayscale(false)
            preferencesStore.setInvertColors(false)
        }
    }

    fun toggleCurrentPageBookmark() {
        val s = _uiState.value
        if (s.seriesId <= 0 || s.chapterId <= 0) return
        val existing = seriesBookmarks.value.any { it.chapterId == s.chapterId && it.pageIndex == s.currentPage }
        viewModelScope.launch {
            if (existing) {
                bookmarkDao.delete(s.chapterId, s.currentPage)
                _uiState.update { it.copy(statusMessage = "Bookmark removed") }
            } else {
                bookmarkDao.insert(
                    PageBookmarkEntity(
                        seriesId = s.seriesId,
                        chapterId = s.chapterId,
                        chapterTitle = s.chapterTitle,
                        pageIndex = s.currentPage
                    )
                )
                _uiState.update { it.copy(statusMessage = "Bookmarked Page ${s.currentPage + 1}") }
            }
        }
    }

    fun deleteBookmark(bookmark: PageBookmarkEntity) {
        viewModelScope.launch {
            bookmarkDao.delete(bookmark.chapterId, bookmark.pageIndex)
        }
    }

    fun jumpToBookmark(bookmark: PageBookmarkEntity) {
        val s = _uiState.value
        if (bookmark.chapterId == s.chapterId) {
            onPageChanged(bookmark.pageIndex)
        } else {
            loadChapter(bookmark.seriesId, bookmark.chapterId, startPageOverride = bookmark.pageIndex)
        }
    }

    fun saveCurrentPageToGallery() {
        val s = _uiState.value
        viewModelScope.launch {
            val prefix = "${s.seriesName}_p${s.currentPage + 1}"
            PageExporter.savePageToGallery(appContext, imageLoader, pageModel(s.currentPage), prefix)
                .onSuccess { msg -> _uiState.update { it.copy(statusMessage = msg) } }
                .onFailure { err -> _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Save failed") } }
        }
    }

    fun shareCurrentPage() {
        val s = _uiState.value
        viewModelScope.launch {
            val prefix = "${s.seriesName}_p${s.currentPage + 1}"
            PageExporter.sharePage(appContext, imageLoader, pageModel(s.currentPage), prefix)
                .onFailure { err -> _uiState.update { it.copy(statusMessage = err.localizedMessage ?: "Share failed") } }
        }
    }

    fun openNextChapter() {
        val s = _uiState.value
        val nextId = s.nextChapterId ?: return
        loadChapter(s.seriesId, nextId)
    }

    fun openPreviousChapter() {
        val s = _uiState.value
        val prevId = s.previousChapterId ?: return
        loadChapter(s.seriesId, prevId)
    }

    private fun persistSeriesSettings() {
        val s = _uiState.value
        if (s.seriesId <= 0) return
        viewModelScope.launch {
            repository.saveSeriesReaderSettings(
                SeriesReaderSettingsEntity(
                    seriesId = s.seriesId,
                    readingDirection = s.direction,
                    autoCropMargins = s.autoCropMargins,
                    dualPageWhenUnfolded = s.dualPageWhenUnfolded,
                    spreadOffset = s.spreadOffset,
                    webtoonMaxWidthFraction = s.webtoonMaxWidthFraction
                )
            )
        }
    }

    private fun prefetchAround(currentPage: Int) {
        val state = _uiState.value
        if (state.totalPages <= 0) return
        val targets = ((currentPage - 1)..(currentPage + 4))
            .filter { it in 0 until state.totalPages && it != currentPage }

        for (page in targets) {
            val builder = ImageRequest.Builder(appContext)
                .data(pageModel(page))
            if (state.autoCropMargins) {
                builder.transformations(AutoCropTransformation())
            }
            imageLoader.enqueue(builder.build())
        }
    }

    private fun triggerAutoDownloadIfNeeded(seriesId: Int, chapterId: Int) {
        if (autoDownloadTriggeredForChapter == chapterId) return
        autoDownloadTriggeredForChapter = chapterId
        viewModelScope.launch {
            downloadManager.autoDownloadNextChapters(seriesId, chapterId)
        }
    }
}
