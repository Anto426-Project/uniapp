package com.anto426.uniapp.updates.data

import com.anto426.uniapp.app.info.APP_CHANNEL_STABLE
import com.anto426.uniapp.app.info.APP_TRACK_DEBUG
import com.anto426.uniapp.app.info.APP_TRACK_RELEASE
import com.anto426.uniapp.data.UniUpdateManifestLoader
import com.anto426.uniapp.updates.model.InstalledAppBuild
import com.anto426.uniapp.updates.model.UniAppUpdateManifest
import com.anto426.uniapp.updates.platform.resolvePreferredUpdateDownloadUrl
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal class UniUpdateManifestClient(
    private val client: HttpClient = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
    },
    private val ownsClient: Boolean = true,
    private val manifestUrl: String = DEFAULT_MANIFEST_URL,
) : UniUpdateManifestLoader {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun load(installedBuild: InstalledAppBuild): UniAppUpdateManifest? {
        val response = client.get(manifestUrl) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
            header(HttpHeaders.UserAgent, "UniApp")
            header("X-GitHub-Api-Version", "2022-11-28")
        }
        if (response.status.value !in 200..299) {
            return null
        }
        val root = runCatching { json.parseToJsonElement(response.bodyAsText()) as? JsonObject }.getOrNull()
            ?: return null
        return parseUpdateManifest(root = root, installedBuild = installedBuild)
    }

    fun close() {
        if (ownsClient) {
            client.close()
        }
    }

    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://raw.githubusercontent.com/Anto426-Project/UniappUpstream/refs/heads/main/update.json"
    }
}

internal fun parseUpdateManifest(
    root: JsonObject,
    installedBuild: InstalledAppBuild,
): UniAppUpdateManifest? {
    val platform = installedBuild.platform
    val platformPayload = root.objectOrNull("platforms")?.objectOrNull(platform)
    // Legacy manifests describe Android APK builds only. Never compare those codes with iOS.
    val payload = platformPayload ?: if (platform == "ios") return null else root

    val channel = APP_CHANNEL_STABLE
    val track = normalizeUpdateTrack(installedBuild.buildType)
    val scopedPayload = resolveScopedUpdatePayload(payload, channel = channel, track = track)

    val latestVersion = scopedPayload
        .firstString("latestVersion", "latest_version", "version", "latest")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val latestVersionCode = scopedPayload.firstInt(
        "latestVersionCode",
        "latest_version_code",
        "versionCode",
        "version_code",
        "buildNumber",
        "build_number",
    )
    val minSupportedVersion = scopedPayload
        .firstString(
            "minSupportedVersion",
            "min_supported_version",
            "minRelease",
            "min_release",
            "minimumVersion",
            "minimum_version",
            "minVersion",
        )
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    val minSupportedVersionCode = scopedPayload.firstInt(
        "minSupportedVersionCode",
        "min_supported_version_code",
        "minReleaseCode",
        "min_release_code",
        "minimumVersionCode",
        "minimum_version_code",
        "minVersionCode",
        "min_version_code",
    )

    val currentVersion = installedBuild.versionName
    val currentVersionCode = installedBuild.versionCode
    val updateFlag = isInstalledBuildBelowLatest(
        installedVersion = currentVersion,
        installedVersionCode = currentVersionCode,
        latestVersion = latestVersion,
        latestVersionCode = latestVersionCode,
    )
    val forceFromManifest = scopedPayload.firstBoolean(
        "mandatory",
        "forceUpdate",
        "force_update",
        "required",
    ) == true
    val forcedByMinVersion =
        if (currentVersionCode != null && currentVersionCode > 0 &&
            minSupportedVersionCode != null && minSupportedVersionCode > 0
        ) {
            currentVersionCode < minSupportedVersionCode
        } else {
            isInstalledVersionBelowMinimum(currentVersion, minSupportedVersion)
        }

    val fallbackDownloadUrl = scopedPayload.firstString(
        "downloadUrl",
        "download_url",
        "url",
        "apkUrl",
        "apk_url",
        "releaseUrl",
        "release_url",
    )
    val downloadUrlsByAbi = scopedPayload.firstStringMap(
        "downloadUrlsByAbi",
        "download_urls_by_abi",
        "downloadsByAbi",
        "downloads_by_abi",
        "apkUrlsByAbi",
        "apk_urls_by_abi",
    )
    val resolvedDownloadUrl = resolvePreferredUpdateDownloadUrl(
        defaultUrl = fallbackDownloadUrl,
        downloadUrlsByAbi = downloadUrlsByAbi,
        appStoreUrl = installedBuild.appStoreUrl,
    )

    return UniAppUpdateManifest(
        latestVersion = latestVersion,
        latestVersionCode = latestVersionCode,
        minSupportedVersion = minSupportedVersion,
        minSupportedVersionCode = minSupportedVersionCode,
        isUpdateAvailable = updateFlag,
        isMandatory = updateFlag && (forcedByMinVersion || forceFromManifest),
        downloadUrl = resolvedDownloadUrl,
        notes = scopedPayload.firstString("notes", "changelog", "message", "description"),
        publishedAt = scopedPayload.firstString("publishedAt", "published_at", "date"),
        channel = channel,
    )
}

private val NON_DIGIT_SPLIT_REGEX = Regex("[^0-9]+")

internal fun compareSemanticVersion(left: String, right: String): Int {
    val leftParts = semanticVersionParts(left)
    val rightParts = semanticVersionParts(right)
    val maxSize = kotlin.math.max(leftParts.size, rightParts.size)
    for (index in 0 until maxSize) {
        val leftValue = leftParts.getOrElse(index) { 0 }
        val rightValue = rightParts.getOrElse(index) { 0 }
        if (leftValue != rightValue) {
            return if (leftValue < rightValue) -1 else 1
        }
    }
    return 0
}

private fun semanticVersionParts(raw: String): List<Int> {
    val normalized = raw.trim().removePrefix("v").removePrefix("V")
    return normalized.split(NON_DIGIT_SPLIT_REGEX).filter { it.isNotBlank() }.map { part ->
        part.toIntOrNull() ?: 0
    }
}

internal fun isInstalledVersionBelowMinimum(
    installedVersion: String?,
    minSupportedVersion: String?,
): Boolean {
    val installed = installedVersion?.trim()?.takeIf { it.any(Char::isDigit) } ?: return false
    val minimum = minSupportedVersion?.trim()?.takeIf { it.any(Char::isDigit) } ?: return false
    return compareSemanticVersion(installed, minimum) < 0
}

private fun isInstalledBuildBelowLatest(
    installedVersion: String?,
    installedVersionCode: Int?,
    latestVersion: String?,
    latestVersionCode: Int?,
): Boolean {
    if (
        installedVersionCode != null && installedVersionCode > 0 &&
        latestVersionCode != null && latestVersionCode > 0
    ) {
        return installedVersionCode < latestVersionCode
    }
    val installed = installedVersion?.trim()?.takeIf { it.any(Char::isDigit) } ?: return false
    val latest = latestVersion?.trim()?.takeIf { it.any(Char::isDigit) } ?: return false
    return compareSemanticVersion(installed, latest) < 0
}

private fun normalizeUpdateTrack(raw: String?): String =
    if (raw?.trim()?.lowercase() == APP_TRACK_DEBUG) APP_TRACK_DEBUG else APP_TRACK_RELEASE

private fun resolveScopedUpdatePayload(
    root: JsonObject,
    channel: String,
    track: String,
): JsonObject {
    val channelsNode = root.objectOrNull("channels") ?: root.objectOrNull("channel") ?: return root
    val channelNode = channelsNode.objectOrNull(channel)
        ?: channelsNode.objectOrNull(APP_CHANNEL_STABLE)
        ?: return root
    return channelNode.objectOrNull(track)
        ?: channelNode.objectOrNull(APP_TRACK_RELEASE)
        ?: channelNode
}

private fun JsonObject.objectOrNull(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.firstString(vararg keys: String): String? {
    for (key in keys) {
        val value = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()
        if (!value.isNullOrEmpty() && !value.equals("null", ignoreCase = true)) {
            return value
        }
    }
    return null
}

private fun JsonObject.firstInt(vararg keys: String): Int? {
    for (key in keys) {
        val primitive = this[key] as? JsonPrimitive ?: continue
        primitive.intOrNull?.let { return it }
        primitive.contentOrNull?.trim()?.toIntOrNull()?.let { return it }
    }
    return null
}

private fun JsonObject.firstBoolean(vararg keys: String): Boolean? {
    for (key in keys) {
        val primitive = this[key] as? JsonPrimitive ?: continue
        primitive.booleanOrNull?.let { return it }
        when (primitive.contentOrNull?.trim()?.lowercase()) {
            "true", "1", "yes", "si", "s", "ok" -> return true
            "false", "0", "no", "n" -> return false
        }
    }
    return null
}

private fun JsonObject.firstStringMap(vararg keys: String): Map<String, String> {
    for (key in keys) {
        val obj = this[key] as? JsonObject ?: continue
        val parsed = buildMap {
            obj.forEach { (entryKey, entryValue) ->
                val cleanedKey = entryKey.trim()
                val cleanedValue = (entryValue as? JsonPrimitive)?.contentOrNull?.trim()
                if (cleanedKey.isNotEmpty() && !cleanedValue.isNullOrEmpty()) {
                    put(cleanedKey, cleanedValue)
                }
            }
        }
        if (parsed.isNotEmpty()) {
            return parsed
        }
    }
    return emptyMap()
}
