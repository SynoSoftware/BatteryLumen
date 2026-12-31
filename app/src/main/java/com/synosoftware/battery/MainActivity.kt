package com.synosoftware.battery

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.synosoftware.battery.ui.BatteryAppRoot
import com.synosoftware.battery.ui.BatteryViewModel
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.ui.theme.BatteryTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BatteryViewModel by viewModels {
        (application as BatteryApp).container.batteryViewModelFactory
    }

    /** The theme on the screen. Null until the settings are read, and the phone's theme counts meanwhile. */
    private var shownDark: Boolean? = null

    // The library keeps the style of its first call and applies it again when the window changes,
    // so this one style asks for the theme each time.
    private val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { resources ->
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        shownDark ?: (nightMode == Configuration.UI_MODE_NIGHT_YES)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(barStyle, barStyle)
        setContent {
            val loadedState by viewModel.uiState.collectAsStateWithLifecycle()
            val state = loadedState ?: return@setContent
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.preferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(darkTheme) {
                shownDark = darkTheme
                enableEdgeToEdge(barStyle, barStyle)
            }

            BatteryTheme(darkTheme = darkTheme) {
                BatteryAppRoot(viewModel, state)
            }
        }
    }
}
