package com.koma.reader

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.koma.reader.data.local.AuthStore
import com.koma.reader.data.local.PreferencesStore
import com.koma.reader.data.local.UserPreferences
import com.koma.reader.ui.foldable.ProvideFoldPosture
import com.koma.reader.ui.navigation.KomaApp
import com.koma.reader.ui.theme.KomaTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var authStore: AuthStore

    @Inject
    lateinit var preferencesStore: PreferencesStore

    private var volumeKeyHandler: ((isVolumeUp: Boolean) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs by preferencesStore.preferences.collectAsState(initial = UserPreferences())
            KomaTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
                oledBlack = prefs.oledBlack
            ) {
                ProvideFoldPosture(activity = this) {
                    KomaApp(
                        authStore = authStore,
                        registerVolumeHandler = { handler -> volumeKeyHandler = handler }
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = volumeKeyHandler
        if (handler != null && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> if (handler(true)) return true
                KeyEvent.KEYCODE_VOLUME_DOWN -> if (handler(false)) return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
