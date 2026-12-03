package com.anto426.uniapp.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString

@Composable
internal actual fun rememberAppUninstaller(): AppUninstaller =
    remember { IosAppUninstaller() }

private class IosAppUninstaller : AppUninstaller {
    override val supportsDirectUninstall: Boolean = false

    override fun requestUninstall(): Boolean {
        val settingsUrl = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return false
        UIApplication.sharedApplication.openURL(
            url = settingsUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = null,
        )
        return true
    }
}
