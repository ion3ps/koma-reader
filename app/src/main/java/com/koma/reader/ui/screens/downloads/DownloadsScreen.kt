package com.koma.reader.ui.screens.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koma.reader.data.download.DownloadManager
import com.koma.reader.data.local.CachedChapterEntity
import com.koma.reader.data.local.CachedSeriesEntity
import com.koma.reader.data.repository.KavitaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    repository: KavitaRepository,
    private val downloadManager: DownloadManager
) : ViewModel() {

    val activeDownloads: StateFlow<List<CachedChapterEntity>> =
        repository.observeActiveDownloads()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedSeries: StateFlow<List<CachedSeriesEntity>> =
        repository.observeDownloadedSeries()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedChapters: StateFlow<List<CachedChapterEntity>> =
        repository.observeDownloadedChapters()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalBytes: StateFlow<Long> =
        repository.observeTotalDownloadedBytes()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    fun cancelChapter(chapterId: Int) {
        viewModelScope.launch { downloadManager.cancelChapter(chapterId) }
    }

    fun deleteSeriesDownloads(seriesId: Int) {
        viewModelScope.launch { downloadManager.deleteSeriesDownloads(seriesId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onSeriesClick: (Int) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val active by viewModel.activeDownloads.collectAsState()
    val seriesList by viewModel.downloadedSeries.collectAsState()
    val chapters by viewModel.downloadedChapters.collectAsState()
    val totalBytes by viewModel.totalBytes.collectAsState()

    val chaptersBySeries = chapters.groupBy { it.seriesId }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Downloads") })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "storage_summary") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Offline Storage", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${chapters.size} chapters across ${seriesList.size} series",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatBytes(totalBytes),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (active.isNotEmpty()) {
                item(key = "active_header") {
                    Text(
                        text = "Queue (${active.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(active, key = { "q_${it.id}" }) { ch ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${ch.downloadStatus.name} · ${ch.downloadedPages}/${ch.pages} pages",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.cancelChapter(ch.id) }) {
                                Icon(Icons.Rounded.Cancel, contentDescription = "Cancel")
                            }
                        }
                        if (ch.pages > 0) {
                            LinearProgressIndicator(
                                progress = { (ch.downloadedPages.toFloat() / ch.pages.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (seriesList.isEmpty() && active.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No downloaded chapters yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (seriesList.isNotEmpty()) {
                item(key = "downloaded_header") {
                    Text(
                        text = "Downloaded Library",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                items(seriesList, key = { "s_${it.id}" }) { series ->
                    val sChapters = chaptersBySeries[series.id].orEmpty()
                    val sBytes = sChapters.sumOf { it.sizeBytes }
                    ListItem(
                        headlineContent = { Text(series.name) },
                        supportingContent = {
                            Text("${sChapters.size} chapters · ${formatBytes(sBytes)}")
                        },
                        trailingContent = {
                            IconButton(onClick = { viewModel.deleteSeriesDownloads(series.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Series Downloads")
                            }
                        },
                        modifier = Modifier.clickable { onSeriesClick(series.id) }
                    )
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format("%.2f GB", mb / 1024.0)
    } else {
        String.format("%.1f MB", mb)
    }
}
