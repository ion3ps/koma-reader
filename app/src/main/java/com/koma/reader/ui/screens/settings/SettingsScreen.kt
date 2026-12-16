package com.koma.reader.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.ImageLoader
import com.koma.reader.data.local.AuthSession
import com.koma.reader.data.local.AuthStore
import com.koma.reader.data.local.PreferencesStore
import com.koma.reader.data.local.UserPreferences
import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.ReadingDirection
import com.koma.reader.data.model.ThemeMode
import com.koma.reader.data.repository.KavitaRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesStore: PreferencesStore,
    private val repository: KavitaRepository,
    private val imageLoader: ImageLoader,
    authStore: AuthStore
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesStore.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val session: StateFlow<AuthSession> = authStore.session

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    fun setDynamicColor(v: Boolean) = viewModelScope.launch { preferencesStore.setDynamicColor(v) }
    fun setOledBlack(v: Boolean) = viewModelScope.launch { preferencesStore.setOledBlack(v) }
    fun setDefaultDirection(d: ReadingDirection) = viewModelScope.launch { preferencesStore.setDefaultDirection(d) }
    fun setAutoCrop(v: Boolean) = viewModelScope.launch { preferencesStore.setAutoCropMargins(v) }
    fun setDualPageUnfolded(v: Boolean) = viewModelScope.launch { preferencesStore.setDualPageWhenUnfolded(v) }
    fun setAutoSplitWideSpreads(v: Boolean) = viewModelScope.launch { preferencesStore.setAutoSplitWideSpreads(v) }
    fun setVolumeKeys(v: Boolean) = viewModelScope.launch { preferencesStore.setVolumeKeyNavigation(v) }
    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { preferencesStore.setKeepScreenOn(v) }
    fun setPageTransition(style: PageTransitionStyle) = viewModelScope.launch { preferencesStore.setPageTransition(style) }
    fun setIncognito(v: Boolean) = viewModelScope.launch { preferencesStore.setIncognitoMode(v) }
    fun setWifiOnly(v: Boolean) = viewModelScope.launch { preferencesStore.setWifiOnlyDownloads(v) }
    fun setAutoDownloadNext(count: Int) = viewModelScope.launch { preferencesStore.setAutoDownloadNextCount(count) }
    fun setAutoDeleteAfterRead(v: Boolean) = viewModelScope.launch { preferencesStore.setAutoDeleteAfterRead(v) }

    fun clearImageCache() {
        viewModelScope.launch(Dispatchers.IO) {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
    }

    fun logout() {
        repository.logout()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsState()
    val session by viewModel.session.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text("Settings", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "account") {
                SettingsGroupCard(title = "Kavita Server") {
                    Text(session.serverUrl, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Signed in as ${session.username}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            viewModel.logout()
                            onLoggedOut()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text("Sign Out")
                    }
                }
            }

            item(key = "appearance") {
                SettingsGroupCard(title = "Appearance") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    GroupDivider()
                    SettingsSwitch(
                        title = "Material You dynamic colors",
                        subtitle = "Match your Samsung One UI wallpaper accent",
                        checked = prefs.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Pure OLED black dark mode",
                        subtitle = "True #000000 surfaces in dark theme",
                        checked = prefs.oledBlack,
                        onCheckedChange = viewModel::setOledBlack
                    )
                }
            }

            item(key = "reader") {
                SettingsGroupCard(title = "Reader & Galaxy Z Fold") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadingDirection.entries.forEach { dir ->
                            FilterChip(
                                selected = prefs.defaultDirection == dir,
                                onClick = { viewModel.setDefaultDirection(dir) },
                                label = { Text(dir.name) }
                            )
                        }
                    }
                    GroupDivider()
                    SettingsSwitch(
                        title = "Dual-page spreads when unfolded",
                        subtitle = "Pair consecutive pages on the Z Fold inner display",
                        checked = prefs.dualPageWhenUnfolded,
                        onCheckedChange = viewModel::setDualPageUnfolded
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Auto-split wide spreads when folded",
                        subtitle = "Split 2-page spreads in reading order on the cover screen",
                        checked = prefs.autoSplitWideSpreads,
                        onCheckedChange = viewModel::setAutoSplitWideSpreads
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Auto-crop margins by default",
                        subtitle = "Trim white or black scanner borders",
                        checked = prefs.autoCropMargins,
                        onCheckedChange = viewModel::setAutoCrop
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Volume keys turn pages",
                        subtitle = "Use hardware volume rocker in reader",
                        checked = prefs.volumeKeyNavigation,
                        onCheckedChange = viewModel::setVolumeKeys
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Keep screen awake while reading",
                        subtitle = "Prevent screen sleep in the reader",
                        checked = prefs.keepScreenOn,
                        onCheckedChange = viewModel::setKeepScreenOn
                    )
                    GroupDivider()
                    SettingsSwitch(
                        title = "Incognito mode",
                        subtitle = "Read without syncing progress to Kavita",
                        checked = prefs.incognitoMode,
                        onCheckedChange = viewModel::setIncognito
                    )
                }
            }

            item(key = "downloads") {
                SettingsGroupCard(title = "Offline Downloads") {
                    SettingsSwitch(
                        title = "Wi-Fi only downloads",
                        subtitle = "Pause chapter downloads on cellular data",
                        checked = prefs.wifiOnlyDownloads,
                        onCheckedChange = viewModel::setWifiOnly
                    )
                    GroupDivider()
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Auto-download next chapters", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (prefs.autoDownloadNextCount == 0) "Off" else "${prefs.autoDownloadNextCount} chapters",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = prefs.autoDownloadNextCount.toFloat(),
                            onValueChange = { viewModel.setAutoDownloadNext(it.roundToInt()) },
                            valueRange = 0f..5f,
                            steps = 4
                        )
                    }
                    GroupDivider()
                    SettingsSwitch(
                        title = "Auto-delete after reading",
                        subtitle = "Remove downloaded chapter files once finished",
                        checked = prefs.autoDeleteAfterRead,
                        onCheckedChange = viewModel::setAutoDeleteAfterRead
                    )
                    GroupDivider()
                    OutlinedButton(
                        onClick = { viewModel.clearImageCache() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Clear Cover & Page Cache")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
