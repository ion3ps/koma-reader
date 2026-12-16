package com.koma.reader.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koma.reader.data.model.CollectionDto
import com.koma.reader.data.model.LibraryDto
import com.koma.reader.data.model.ReadingListDto
import com.koma.reader.data.model.SeriesDto
import com.koma.reader.data.remote.KavitaImageUrlProvider
import com.koma.reader.data.repository.KavitaRepository
import com.koma.reader.ui.components.SeriesCoverCard
import com.koma.reader.ui.foldable.LocalFoldPosture
import com.koma.reader.ui.screens.detail.SeriesDetailScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val isLoading: Boolean = true,
    val libraries: List<LibraryDto> = emptyList(),
    val selectedLibraryId: Int? = null,
    val selectedCollectionId: Int? = null,
    val series: List<SeriesDto> = emptyList(),
    val collections: List<CollectionDto> = emptyList(),
    val readingLists: List<ReadingListDto> = emptyList(),
    val sortField: Int = 1, // 1=SortName, 2=Created, 3=LastModified, 5=TimeToRead, 6=ReleaseYear
    val ascending: Boolean = true,
    val readStatusFilter: Int? = null, // null=All, 1=Unread, 2=InProgress, 3=Completed
    val error: String? = null
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: KavitaRepository,
    val imageUrlProvider: KavitaImageUrlProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    init {
        loadInitial()
    }

    fun loadInitial() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val libs = repository.getLibraries().getOrDefault(emptyList())
            val cols = repository.getCollections().getOrDefault(emptyList())
            val lists = repository.getReadingLists().getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    libraries = libs,
                    collections = cols,
                    readingLists = lists
                )
            }
            loadSeries()
        }
    }

    fun selectLibrary(libraryId: Int?) {
        _uiState.update { it.copy(selectedLibraryId = libraryId, selectedCollectionId = null) }
        loadSeries()
    }

    fun selectCollection(collectionId: Int?) {
        _uiState.update { it.copy(selectedCollectionId = collectionId, selectedLibraryId = null) }
        loadSeries()
    }

    fun updateSort(sortField: Int, ascending: Boolean) {
        _uiState.update { it.copy(sortField = sortField, ascending = ascending) }
        loadSeries()
    }

    fun updateReadFilter(filter: Int?) {
        _uiState.update { it.copy(readStatusFilter = filter) }
        loadSeries()
    }

    private fun loadSeries() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.getLibrarySeries(
                libraryId = s.selectedLibraryId,
                sortField = s.sortField,
                ascending = s.ascending,
                readStatusFilter = s.readStatusFilter,
                collectionId = s.selectedCollectionId
            ).onSuccess { list ->
                _uiState.update { it.copy(isLoading = false, series = list) }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, error = err.localizedMessage) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onSeriesClick: (Int) -> Unit,
    onOpenReader: (seriesId: Int, chapterId: Int) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val foldPosture = LocalFoldPosture.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedDualPaneSeriesId by remember { mutableStateOf<Int?>(null) }

    val openSeries: (Int) -> Unit = { id ->
        if (foldPosture.isDualPaneCapable) {
            selectedDualPaneSeriesId = id
        } else {
            onSeriesClick(id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Libraries") },
                actions = {
                    if (activeTab == 0) {
                        IconButton(onClick = { showFilterSheet = true }) {
                            Icon(Icons.Rounded.FilterList, contentDescription = "Sort and Filter")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .weight(if (foldPosture.isDualPaneCapable && selectedDualPaneSeriesId != null) 0.52f else 1f)
                    .fillMaxHeight()
            ) {
                TabRow(selectedTabIndex = activeTab) {
                    Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Series") })
                    Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Collections") })
                    Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Reading Lists") })
                }

                when (activeTab) {
                    0 -> {
                        if (state.libraries.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "all_libs") {
                                    FilterChip(
                                        selected = state.selectedLibraryId == null && state.selectedCollectionId == null,
                                        onClick = { viewModel.selectLibrary(null) },
                                        label = { Text("All") }
                                    )
                                }
                                items(state.libraries, key = { it.id }) { lib ->
                                    FilterChip(
                                        selected = state.selectedLibraryId == lib.id,
                                        onClick = { viewModel.selectLibrary(lib.id) },
                                        label = { Text(lib.name) }
                                    )
                                }
                            }
                        }

                        if (state.isLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else if (state.series.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = state.error ?: "No series found.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val columns = if (foldPosture.isDualPaneCapable && selectedDualPaneSeriesId != null) {
                                3
                            } else {
                                foldPosture.coverGridColumns
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                contentPadding = PaddingValues(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(state.series, key = { it.id }) { series ->
                                    SeriesCoverCard(
                                        title = series.name,
                                        coverUrl = viewModel.imageUrlProvider.seriesCover(series.id),
                                        progressFraction = series.progressFraction,
                                        onClick = { openSeries(series.id) }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.collections.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No collections found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(state.collections, key = { it.id }) { col ->
                                    ListItem(
                                        headlineContent = { Text(col.title) },
                                        supportingContent = col.summary?.takeIf { it.isNotBlank() }?.let {
                                            { Text(it, maxLines = 2) }
                                        },
                                        modifier = Modifier.clickable {
                                            viewModel.selectCollection(col.id)
                                            activeTab = 0
                                        }
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        if (state.readingLists.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No reading lists found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(state.readingLists, key = { it.id }) { list ->
                                    ListItem(
                                        headlineContent = { Text(list.title) },
                                        supportingContent = list.summary?.takeIf { it.isNotBlank() }?.let {
                                            { Text(it, maxLines = 2) }
                                        },
                                        trailingContent = if (list.itemCount > 0) {
                                            { Text("${list.itemCount} items", style = MaterialTheme.typography.labelSmall) }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unfolded Galaxy Z Fold 8: live 2-pane Series Detail right alongside the grid
            val previewId = selectedDualPaneSeriesId
            if (foldPosture.isDualPaneCapable && previewId != null) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                )
                Box(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                ) {
                    SeriesDetailScreen(
                        seriesId = previewId,
                        onBack = null,
                        onOpenReader = onOpenReader
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Sort & Filter", style = MaterialTheme.typography.titleLarge)

                Text("Sort By", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.sortField == 1,
                        onClick = { viewModel.updateSort(1, true) },
                        label = { Text("Name") }
                    )
                    FilterChip(
                        selected = state.sortField == 2,
                        onClick = { viewModel.updateSort(2, false) },
                        label = { Text("Date Added") }
                    )
                    FilterChip(
                        selected = state.sortField == 3,
                        onClick = { viewModel.updateSort(3, false) },
                        label = { Text("Last Updated") }
                    )
                }

                Text("Read Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.readStatusFilter == null,
                        onClick = { viewModel.updateReadFilter(null) },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = state.readStatusFilter == 1,
                        onClick = { viewModel.updateReadFilter(1) },
                        label = { Text("Unread") }
                    )
                    FilterChip(
                        selected = state.readStatusFilter == 3,
                        onClick = { viewModel.updateReadFilter(3) },
                        label = { Text("Completed") }
                    )
                }
            }
        }
    }
}
