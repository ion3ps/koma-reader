package com.koma.reader.ui.screens.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.SubcomposeAsyncImage
import com.koma.reader.data.download.DownloadManager
import com.koma.reader.data.local.CachedChapterEntity
import com.koma.reader.data.local.CachedSeriesEntity
import com.koma.reader.data.model.DownloadStatus
import com.koma.reader.data.remote.KavitaImageUrlProvider
import com.koma.reader.data.repository.KavitaRepository
import com.koma.reader.ui.foldable.LocalFoldPosture
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SeriesDetailUiState(
    val isLoading: Boolean = true,
    val isWantToRead: Boolean = false,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SeriesDetailViewModel @Inject constructor(
    private val repository: KavitaRepository,
    private val downloadManager: DownloadManager,
    val imageUrlProvider: KavitaImageUrlProvider
) : ViewModel() {

    private val seriesIdFlow = MutableStateFlow(0)

    private val _uiState = MutableStateFlow(SeriesDetailUiState())
    val uiState: StateFlow<SeriesDetailUiState> = _uiState.asStateFlow()

    val series: StateFlow<CachedSeriesEntity?> = seriesIdFlow.flatMapLatest { id ->
        if (id > 0) repository.observeSeries(id) else flowOf(null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val chapters: StateFlow<List<CachedChapterEntity>> = seriesIdFlow.flatMapLatest { id ->
        if (id > 0) repository.observeChapters(id) else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun load(seriesId: Int) {
        if (seriesId <= 0) return
        seriesIdFlow.value = seriesId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.loadSeriesFull(seriesId)
                .onSuccess { bundle ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isWantToRead = bundle.isWantToRead,
                            error = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = err.localizedMessage
                        )
                    }
                }
        }
    }

    fun toggleWantToRead() {
        val id = seriesIdFlow.value
        if (id <= 0) return
        val target = !_uiState.value.isWantToRead
        viewModelScope.launch {
            repository.toggleWantToRead(id, target).onSuccess {
                _uiState.update { it.copy(isWantToRead = target) }
            }
        }
    }

    fun downloadChapter(chapter: CachedChapterEntity) {
        viewModelScope.launch {
            when (chapter.downloadStatus) {
                DownloadStatus.DOWNLOADED -> downloadManager.deleteChapter(chapter.seriesId, chapter.id)
                DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> downloadManager.cancelChapter(chapter.id)
                else -> downloadManager.enqueueChapter(chapter.seriesId, chapter.id)
            }
        }
    }

    fun downloadAllUnread() {
        val id = seriesIdFlow.value
        if (id <= 0) return
        val unreadIds = chapters.value
            .filter { it.pagesRead < it.pages && it.downloadStatus != DownloadStatus.DOWNLOADED }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            downloadManager.enqueueChapters(id, unreadIds)
        }
    }

    fun markChapterRead(chapter: CachedChapterEntity, read: Boolean) {
        viewModelScope.launch {
            repository.markChaptersRead(chapter.seriesId, listOf(chapter.id), read)
        }
    }

    fun markSeriesRead(read: Boolean) {
        val id = seriesIdFlow.value
        if (id <= 0) return
        viewModelScope.launch {
            repository.markSeriesRead(id, read)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailScreen(
    seriesId: Int,
    onBack: (() -> Unit)?,
    onOpenReader: (seriesId: Int, chapterId: Int) -> Unit,
    viewModel: SeriesDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(seriesId) {
        viewModel.load(seriesId)
    }

    val state by viewModel.uiState.collectAsState()
    val series by viewModel.series.collectAsState()
    val chapters by viewModel.chapters.collectAsState()
    val foldPosture = LocalFoldPosture.current
    val coverUrl = remember(seriesId) { viewModel.imageUrlProvider.seriesCover(seriesId) }

    val nextUnreadChapter = remember(chapters) {
        chapters.firstOrNull { it.pages > 0 && it.pagesRead < it.pages } ?: chapters.firstOrNull()
    }

    val groupedByVolume = remember(chapters) {
        chapters.groupBy { it.volumeName }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Text(
                        text = series?.name.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleWantToRead() }) {
                        Icon(
                            imageVector = if (state.isWantToRead) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Want to Read",
                            tint = if (state.isWantToRead) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.downloadAllUnread() }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download Unread")
                    }
                    IconButton(onClick = { viewModel.markSeriesRead(true) }) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = "Mark Series Read")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading && series == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (foldPosture.isDualPaneCapable && onBack != null) {
            // Unfolded Galaxy Z Fold 8: crisp 2-pane Master-Detail with atmospheric backdrop
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.40f)
                        .fillMaxHeight()
                ) {
                    CoverArtBackdrop(coverUrl = coverUrl, heightFraction = 0.42f)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(18.dp)
                    ) {
                        SeriesMetadataHeader(
                            series = series,
                            coverUrl = coverUrl,
                            nextChapter = nextUnreadChapter,
                            onReadClick = { ch -> onOpenReader(seriesId, ch.id) },
                            onDownloadUnread = { viewModel.downloadAllUnread() },
                            compact = false
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )

                ChapterListColumn(
                    groupedByVolume = groupedByVolume,
                    onChapterClick = { ch -> onOpenReader(seriesId, ch.id) },
                    onDownloadClick = { viewModel.downloadChapter(it) },
                    onToggleRead = { ch -> viewModel.markChapterRead(ch, ch.pagesRead < ch.pages) },
                    modifier = Modifier
                        .weight(0.60f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Folded / embedded pane layout
            Box(modifier = Modifier.fillMaxSize()) {
                CoverArtBackdrop(coverUrl = coverUrl, heightFraction = 0.34f)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    item(key = "header") {
                        Box(modifier = Modifier.padding(16.dp)) {
                            SeriesMetadataHeader(
                                series = series,
                                coverUrl = coverUrl,
                                nextChapter = nextUnreadChapter,
                                onReadClick = { ch -> onOpenReader(seriesId, ch.id) },
                                onDownloadUnread = { viewModel.downloadAllUnread() },
                                compact = true
                            )
                        }
                    }

                    groupedByVolume.forEach { (volumeName, volumeChapters) ->
                        item(key = "vol_$volumeName") {
                            VolumeSectionHeader(name = volumeName, count = volumeChapters.size)
                        }
                        items(volumeChapters, key = { it.id }) { chapter ->
                            ChapterRowItem(
                                chapter = chapter,
                                onClick = { onOpenReader(seriesId, chapter.id) },
                                onDownloadClick = { viewModel.downloadChapter(chapter) },
                                onToggleRead = { viewModel.markChapterRead(chapter, chapter.pagesRead < chapter.pages) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverArtBackdrop(
    coverUrl: String,
    heightFraction: Float
) {
    val bg = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
    ) {
        SubcomposeAsyncImage(
            model = coverUrl.ifBlank { null },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur(30.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            bg.copy(alpha = 0.62f),
                            bg.copy(alpha = 0.86f),
                            bg
                        )
                    )
                )
        )
    }
}

@Composable
private fun VolumeSectionHeader(name: String, count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$count ch",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChapterListColumn(
    groupedByVolume: Map<String, List<CachedChapterEntity>>,
    onChapterClick: (CachedChapterEntity) -> Unit,
    onDownloadClick: (CachedChapterEntity) -> Unit,
    onToggleRead: (CachedChapterEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        groupedByVolume.forEach { (volumeName, volumeChapters) ->
            item(key = "vol_$volumeName") {
                VolumeSectionHeader(name = volumeName, count = volumeChapters.size)
            }
            items(volumeChapters, key = { it.id }) { chapter ->
                ChapterRowItem(
                    chapter = chapter,
                    onClick = { onChapterClick(chapter) },
                    onDownloadClick = { onDownloadClick(chapter) },
                    onToggleRead = { onToggleRead(chapter) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesMetadataHeader(
    series: CachedSeriesEntity?,
    coverUrl: String,
    nextChapter: CachedChapterEntity?,
    onReadClick: (CachedChapterEntity) -> Unit,
    onDownloadUnread: () -> Unit,
    compact: Boolean
) {
    var expandSummary by remember { mutableStateOf(false) }
    val posterShape = RoundedCornerShape(12.dp)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SubcomposeAsyncImage(
                    model = coverUrl.ifBlank { null },
                    contentDescription = series?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(114.dp)
                        .aspectRatio(2f / 3f)
                        .clip(posterShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), posterShape)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = series?.name.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!series?.writersCsv.isNullOrBlank()) {
                        Text(
                            text = series?.writersCsv.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    if ((series?.releaseYear ?: 0) > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "${series?.releaseYear}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        } else {
            SubcomposeAsyncImage(
                model = coverUrl.ifBlank { null },
                contentDescription = series?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(172.dp)
                    .aspectRatio(2f / 3f)
                    .clip(posterShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), posterShape)
            )
            Text(
                text = series?.name.orEmpty(),
                style = MaterialTheme.typography.headlineSmall
            )
            if (!series?.writersCsv.isNullOrBlank()) {
                Text(
                    text = series?.writersCsv.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { nextChapter?.let(onReadClick) },
                enabled = nextChapter != null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if ((nextChapter?.pagesRead ?: 0) > 0) "Continue Reading" else "Start Reading")
            }
            OutlinedButton(
                onClick = onDownloadUnread,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }

        val genres = series?.genresCsv?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        if (genres.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                genres.take(8).forEach { genre ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        val summary = series?.summary.orEmpty()
        if (summary.isNotBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expandSummary) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { expandSummary = !expandSummary }
            )
        }
    }
}

@Composable
private fun ChapterRowItem(
    chapter: CachedChapterEntity,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onToggleRead: () -> Unit
) {
    val isRead = chapter.pages > 0 && chapter.pagesRead >= chapter.pages

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val progressText = buildString {
                    if (chapter.pages > 0) {
                        if (isRead) append("Read · ${chapter.pages} pages")
                        else if (chapter.pagesRead > 0) append("Page ${chapter.pagesRead + 1} / ${chapter.pages}")
                        else append("${chapter.pages} pages")
                    }
                    when (chapter.downloadStatus) {
                        DownloadStatus.DOWNLOADED -> append(" · Offline")
                        DownloadStatus.DOWNLOADING -> append(" · Downloading ${chapter.downloadedPages}/${chapter.pages}")
                        DownloadStatus.QUEUED -> append(" · Queued")
                        DownloadStatus.FAILED -> append(" · Failed")
                        DownloadStatus.NOT_DOWNLOADED -> Unit
                    }
                }
                if (progressText.isNotBlank()) {
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (chapter.downloadStatus == DownloadStatus.DOWNLOADED) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            IconButton(onClick = onToggleRead) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = if (isRead) "Mark Unread" else "Mark Read",
                    tint = if (isRead) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
            }

            IconButton(onClick = onDownloadClick) {
                when (chapter.downloadStatus) {
                    DownloadStatus.DOWNLOADED -> Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = "Delete Download",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download Chapter",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 18.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    }
}
