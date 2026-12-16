package com.koma.reader.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.koma.reader.data.model.PageTransitionStyle
import com.koma.reader.data.model.ReaderBackground
import com.koma.reader.data.model.ReadingDirection
import com.koma.reader.data.model.TapZoneLayout
import com.koma.reader.data.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.komaDataStore: DataStore<Preferences> by preferencesDataStore(name = "koma_preferences")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val oledBlack: Boolean = false,
    val defaultDirection: ReadingDirection = ReadingDirection.RTL,
    val autoCropMargins: Boolean = false,
    val dualPageWhenUnfolded: Boolean = true,
    val autoSplitWideSpreads: Boolean = true,
    val webtoonMaxWidthFraction: Float = 0.72f,
    val volumeKeyNavigation: Boolean = true,
    val keepScreenOn: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val autoDownloadNextCount: Int = 2,
    val autoDeleteAfterRead: Boolean = false,
    val pageTransition: PageTransitionStyle = PageTransitionStyle.SLIDE,
    val tapZoneLayout: TapZoneLayout = TapZoneLayout.STANDARD,
    val readerBackground: ReaderBackground = ReaderBackground.BLACK,
    val extraDimFraction: Float = 0f,
    val warmTintFraction: Float = 0f,
    val contrastBoost: Float = 1f,
    val grayscale: Boolean = false,
    val invertColors: Boolean = false,
    val incognitoMode: Boolean = false
)

@Singleton
class PreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.komaDataStore

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[KEY_THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
            oledBlack = prefs[KEY_OLED_BLACK] ?: false,
            defaultDirection = prefs[KEY_DEFAULT_DIRECTION]?.let {
                runCatching { ReadingDirection.valueOf(it) }.getOrNull()
            } ?: ReadingDirection.RTL,
            autoCropMargins = prefs[KEY_AUTO_CROP] ?: false,
            dualPageWhenUnfolded = prefs[KEY_DUAL_PAGE_UNFOLDED] ?: true,
            autoSplitWideSpreads = prefs[KEY_AUTO_SPLIT_SPREADS] ?: true,
            webtoonMaxWidthFraction = prefs[KEY_WEBTOON_WIDTH] ?: 0.72f,
            volumeKeyNavigation = prefs[KEY_VOLUME_KEYS] ?: true,
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            wifiOnlyDownloads = prefs[KEY_WIFI_ONLY] ?: true,
            autoDownloadNextCount = prefs[KEY_AUTO_DOWNLOAD_NEXT] ?: 2,
            autoDeleteAfterRead = prefs[KEY_AUTO_DELETE_READ] ?: false,
            pageTransition = prefs[KEY_PAGE_TRANSITION]?.let {
                runCatching { PageTransitionStyle.valueOf(it) }.getOrNull()
            } ?: PageTransitionStyle.SLIDE,
            tapZoneLayout = prefs[KEY_TAP_ZONE_LAYOUT]?.let {
                runCatching { TapZoneLayout.valueOf(it) }.getOrNull()
            } ?: TapZoneLayout.STANDARD,
            readerBackground = prefs[KEY_READER_BG]?.let {
                runCatching { ReaderBackground.valueOf(it) }.getOrNull()
            } ?: ReaderBackground.BLACK,
            extraDimFraction = prefs[KEY_EXTRA_DIM] ?: 0f,
            warmTintFraction = prefs[KEY_WARM_TINT] ?: 0f,
            contrastBoost = prefs[KEY_CONTRAST] ?: 1f,
            grayscale = prefs[KEY_GRAYSCALE] ?: false,
            invertColors = prefs[KEY_INVERT_COLORS] ?: false,
            incognitoMode = prefs[KEY_INCOGNITO] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it[KEY_THEME_MODE] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = update { it[KEY_DYNAMIC_COLOR] = enabled }
    suspend fun setOledBlack(enabled: Boolean) = update { it[KEY_OLED_BLACK] = enabled }
    suspend fun setDefaultDirection(direction: ReadingDirection) = update { it[KEY_DEFAULT_DIRECTION] = direction.name }
    suspend fun setAutoCropMargins(enabled: Boolean) = update { it[KEY_AUTO_CROP] = enabled }
    suspend fun setDualPageWhenUnfolded(enabled: Boolean) = update { it[KEY_DUAL_PAGE_UNFOLDED] = enabled }
    suspend fun setAutoSplitWideSpreads(enabled: Boolean) = update { it[KEY_AUTO_SPLIT_SPREADS] = enabled }
    suspend fun setWebtoonMaxWidthFraction(fraction: Float) = update { it[KEY_WEBTOON_WIDTH] = fraction.coerceIn(0.45f, 1.0f) }
    suspend fun setVolumeKeyNavigation(enabled: Boolean) = update { it[KEY_VOLUME_KEYS] = enabled }
    suspend fun setKeepScreenOn(enabled: Boolean) = update { it[KEY_KEEP_SCREEN_ON] = enabled }
    suspend fun setWifiOnlyDownloads(enabled: Boolean) = update { it[KEY_WIFI_ONLY] = enabled }
    suspend fun setAutoDownloadNextCount(count: Int) = update { it[KEY_AUTO_DOWNLOAD_NEXT] = count.coerceIn(0, 10) }
    suspend fun setAutoDeleteAfterRead(enabled: Boolean) = update { it[KEY_AUTO_DELETE_READ] = enabled }
    suspend fun setPageTransition(style: PageTransitionStyle) = update { it[KEY_PAGE_TRANSITION] = style.name }
    suspend fun setTapZoneLayout(layout: TapZoneLayout) = update { it[KEY_TAP_ZONE_LAYOUT] = layout.name }
    suspend fun setReaderBackground(bg: ReaderBackground) = update { it[KEY_READER_BG] = bg.name }
    suspend fun setExtraDimFraction(value: Float) = update { it[KEY_EXTRA_DIM] = value.coerceIn(0f, 0.75f) }
    suspend fun setWarmTintFraction(value: Float) = update { it[KEY_WARM_TINT] = value.coerceIn(0f, 0.65f) }
    suspend fun setContrastBoost(value: Float) = update { it[KEY_CONTRAST] = value.coerceIn(0.8f, 1.5f) }
    suspend fun setGrayscale(enabled: Boolean) = update { it[KEY_GRAYSCALE] = enabled }
    suspend fun setInvertColors(enabled: Boolean) = update { it[KEY_INVERT_COLORS] = enabled }
    suspend fun setIncognitoMode(enabled: Boolean) = update { it[KEY_INCOGNITO] = enabled }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        private val KEY_OLED_BLACK = booleanPreferencesKey("oled_black")
        private val KEY_DEFAULT_DIRECTION = stringPreferencesKey("default_direction")
        private val KEY_AUTO_CROP = booleanPreferencesKey("auto_crop")
        private val KEY_DUAL_PAGE_UNFOLDED = booleanPreferencesKey("dual_page_unfolded")
        private val KEY_AUTO_SPLIT_SPREADS = booleanPreferencesKey("auto_split_spreads")
        private val KEY_WEBTOON_WIDTH = floatPreferencesKey("webtoon_width")
        private val KEY_VOLUME_KEYS = booleanPreferencesKey("volume_keys")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only")
        private val KEY_AUTO_DOWNLOAD_NEXT = intPreferencesKey("auto_download_next")
        private val KEY_AUTO_DELETE_READ = booleanPreferencesKey("auto_delete_read")
        private val KEY_PAGE_TRANSITION = stringPreferencesKey("page_transition")
        private val KEY_TAP_ZONE_LAYOUT = stringPreferencesKey("tap_zone_layout")
        private val KEY_READER_BG = stringPreferencesKey("reader_bg")
        private val KEY_EXTRA_DIM = floatPreferencesKey("extra_dim")
        private val KEY_WARM_TINT = floatPreferencesKey("warm_tint")
        private val KEY_CONTRAST = floatPreferencesKey("contrast")
        private val KEY_GRAYSCALE = booleanPreferencesKey("grayscale")
        private val KEY_INVERT_COLORS = booleanPreferencesKey("invert_colors")
        private val KEY_INCOGNITO = booleanPreferencesKey("incognito")
    }
}
