package com.koma.reader.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koma.reader.data.local.CachedSeriesEntity
import com.koma.reader.data.model.RecentlyAddedItemDto
import com.koma.reader.data.model.SeriesDto
import com.koma.reader.data.remote.KavitaImageUrlProvider
import com.koma.reader.data.repository.KavitaRepository
import com.koma.reader.ui.components.ContinueReadingSpotlightCard
import com.koma.reader.ui.components.KomaBrandMark
import com.koma.reader.ui.components.SectionHeader
import com.koma.reader.ui.components.SeriesCoverCard
import com.koma.reader.ui.foldable.LocalFoldPosture
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val onDeck: List<SeriesDto> = emptyList(),
    val recentlyUpdated: List<RecentlyAddedItemDto> = emptyList(),
    val recentlyAdded: List<SeriesDto> = emptyList(),
    val wantToRead: List<SeriesDto> = emptyList()
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: KavitaRepository,
    val imageUrlProvider: KavitaImageUrlProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val downloadedSeries: StateFlow<List<CachedSeriesEntity>> =
        repository.observeDownloadedSeries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> =
        repository.observePendingSyncCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        refresh(initial = true)
    }

    fun refresh(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = initial && it.onDeck.isEmpty() && it.recentlyAdded.isEmpty(),
                    isRefreshing = !initial
                )
            }
            repository.loadHomeFeed()
                .onSuccess { feed ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isOffline = false,
                            onDeck = feed.onDeck,
                            recentlyUpdated = feed.recentlyUpdated,
                            recentlyAdded = feed.recentlyAdded,
                            wantToRead = feed.wantToRead
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isOffline = true
                        )
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onSeriesClick: (Int) -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val downloaded by viewModel.downloadedSeries.collectAsState()
    val pendingSync by viewModel.pendingSyncCount.collectAsState()
    val foldPosture = LocalFoldPosture.current
    val cardWidth = if (foldPosture.isUnfoldedOrWide) 140.dp else 122.dp

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KomaBrandMark(size = 24.dp)
                        Text("Koma", style = MaterialTheme.typography.titleLarge)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.isOffline || pendingSync > 0) {
                        item(key = "status_banner") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = when {
                                        state.isOffline && pendingSync > 0 ->
                                            "Offline mode · $pendingSync reading updates queued to sync"
                                        state.isOffline ->
                                            "Offline mode · Showing downloaded library"
                                        else ->
                                            "$pendingSync reading updates queued to sync"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Featured spotlight for the #1 Continue Reading series
                    val spotlight = state.onDeck.firstOrNull()
                    if (spotlight != null) {
                        item(key = "spotlight") {
                            ContinueReadingSpotlightCard(
                                title = spotlight.name,
                                coverUrl = viewModel.imageUrlProvider.seriesCover(spotlight.id),
                                progressFraction = spotlight.progressFraction,
                                pagesRead = spotlight.pagesRead,
                                totalPages = spotlight.pages,
                                onClick = { onSeriesClick(spotlight.id) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    val remainingOnDeck = state.onDeck.drop(1)
                    if (remainingOnDeck.isNotEmpty()) {
                        item(key = "on_deck") {
                            SectionHeader(title = "On Deck", trailing = "${remainingOnDeck.size}")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(remainingOnDeck, key = { it.id }) { series ->
                                    SeriesCoverCard(
                                        title = series.name,
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(series.id),
                                        progressFraction = series.progressFraction,
                                        unreadBadge = if (series.unreadPages > 0) "${(series.progressFraction * 100).toInt()}%" else null,
                                        onClick = { onSeriesClick(series.id) },
                                        cardWidth = cardWidth
                                    )
                                }
                            }
                        }
                    }

                    if (state.recentlyUpdated.isNotEmpty()) {
                        item(key = "recently_updated") {
                            SectionHeader(title = "Recently Updated")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.recentlyUpdated, key = { "${it.seriesId}_${it.chapterId}" }) { item ->
                                    SeriesCoverCard(
                                        title = item.seriesName,
                                        subtitle = item.title.ifBlank { null },
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(item.seriesId),
                                        progressFraction = 0f,
                                        onClick = { onSeriesClick(item.seriesId) },
                                        cardWidth = cardWidth
                                    )
                                }
                            }
                        }
                    }

                    if (state.recentlyAdded.isNotEmpty()) {
                        item(key = "recently_added") {
                            SectionHeader(title = "Recently Added")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.recentlyAdded, key = { it.id }) { series ->
                                    SeriesCoverCard(
                                        title = series.name,
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(series.id),
                                        progressFraction = series.progressFraction,
                                        onClick = { onSeriesClick(series.id) },
                                        cardWidth = cardWidth
                                    )
                                }
                            }
                        }
                    }

                    if (state.wantToRead.isNotEmpty()) {
                        item(key = "want_to_read") {
                            SectionHeader(title = "Want to Read", trailing = "${state.wantToRead.size}")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.wantToRead, key = { it.id }) { series ->
                                    SeriesCoverCard(
                                        title = series.name,
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(series.id),
                                        progressFraction = series.progressFraction,
                                        onClick = { onSeriesClick(series.id) },
                                        cardWidth = cardWidth
                                    )
                                }
                            }
                        }
                    }

                    if (downloaded.isNotEmpty()) {
                        item(key = "downloaded_offline") {
                            SectionHeader(title = "Downloaded on Device", trailing = "${downloaded.size}")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(downloaded, key = { it.id }) { series ->
                                    val progress = if (series.pages > 0) {
                                        series.pagesRead.toFloat() / series.pages.toFloat()
                                    } else 0f
                                    SeriesCoverCard(
                                        title = series.name,
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(series.id),
                                        progressFraction = progress,
                                        unreadBadge = "Offline",
                                        onClick = { onSeriesClick(series.id) },
                                        cardWidth = cardWidth
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
