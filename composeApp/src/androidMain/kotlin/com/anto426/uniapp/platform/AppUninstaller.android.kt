package com.anto426.uniapp.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberAppUninstaller(): AppUninstaller {
    val context = LocalContext.current
    return remember(context) {
        AndroidAppUninstaller(context)
    }
}

private class AndroidAppUninstaller(
    private val context: Context,
) : AppUninstaller {
    override val supportsDirectUninstall: Boolean = true

    override fun requestUninstall(): Boolean {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        val activity = context.findActivity()
        val launcherContext = activity ?: context.applicationContext

        val deleteIntent = Intent(Intent.ACTION_DELETE, packageUri).apply {
            if (activity == null) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val launchedDelete = runCatching {
            launcherContext.startActivity(deleteIntent)
        }.isSuccess
        if (launchedDelete) return true

        val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri).apply {
            if (activity == null) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            launcherContext.startActivity(detailsIntent)
        }.isSuccess
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
