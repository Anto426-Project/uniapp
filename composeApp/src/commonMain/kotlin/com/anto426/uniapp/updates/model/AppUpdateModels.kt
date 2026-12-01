package com.anto426.uniapp.updates.model

import com.anto426.uniapp.app.info.AppInfo
import com.anto426.uniapp.app.info.AppModuleInfo
import kotlinx.serialization.Serializable

typealias UniAppModuleBuildInfo = AppModuleInfo
typealias InstalledAppBuild = AppInfo

@Serializable
data class UniAppUpdateManifest(
    val latestVersion: String,
    val latestVersionCode: Int? = null,
    val minSupportedVersion: String? = null,
    val minSupportedVersionCode: Int? = null,
    val isUpdateAvailable: Boolean = false,
    val isMandatory: Boolean = false,
    val downloadUrl: String? = null,
    val notes: String? = null,
    val publishedAt: String? = null,
    val channel: String? = null,
)

enum class AppUpdatePhase {
    Idle,
    Checking,
    UpToDate,
    Available,
    Downloading,
    Verifying,
    Installing,
    Failed,
}

data class AppUpdateState(
    val installedBuild: InstalledAppBuild,
    val phase: AppUpdatePhase = AppUpdatePhase.Idle,
    val updateInfo: UniAppUpdateManifest? = null,
    val message: String? = null,
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val debugMandatorySimulation: Boolean = false,
) {
    val isBusy: Boolean
        get() = phase in setOf(
            AppUpdatePhase.Checking,
            AppUpdatePhase.Downloading,
            AppUpdatePhase.Verifying,
            AppUpdatePhase.Installing,
        )

    val canStartUpdate: Boolean
        get() = phase == AppUpdatePhase.Available && updateInfo?.isUpdateAvailable == true && downloadUrl != null

    val isDebugMandatorySimulationActive: Boolean
        get() = installedBuild.isDebuggable && debugMandatorySimulation

    val isMandatory: Boolean
        get() =
            (!installedBuild.isDebuggable || isDebugMandatorySimulationActive) &&
                updateInfo?.isMandatory == true &&
                phase != AppUpdatePhase.UpToDate

    val downloadUrl: String?
        get() = updateInfo?.downloadUrl?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) && it.length > 8 && it.none(Char::isWhitespace)
        }
}
