package com.anto426.uniapp

import androidx.compose.runtime.Composable
import com.anto426.uniapp.settings.presentation.ThemeUiState
import com.anto426.uniapp.ui.farewell.AppFarewellScreen
import com.anto426.uniapp.ui.theme.UniTheme

/**
 * Temporary sunset entry point: preserves the full codebase intact while displaying
 * a single thank-you screen with an uninstall action.
 */
@Composable
fun UniApp() {
    UniTheme(state = ThemeUiState()) {
        AppFarewellScreen()
    }
}
