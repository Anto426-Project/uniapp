package com.anto426.uniapp.platform

import androidx.compose.runtime.Composable

internal interface AppUninstaller {
    val supportsDirectUninstall: Boolean
    fun requestUninstall(): Boolean
}

@Composable
internal expect fun rememberAppUninstaller(): AppUninstaller
