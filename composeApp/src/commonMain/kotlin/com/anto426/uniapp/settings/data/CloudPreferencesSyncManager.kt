package com.anto426.uniapp.settings.data

import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.local.LocalDataScope
import com.anto426.uniapp.data.local.UniAppDataKeys
import com.anto426.uniapp.data.local.UniLocalDataStore
import com.anto426.uniapp.settings.presentation.AppThemeMode
import com.anto426.unisdk.model.CloudPreferencesSaveResult
import com.anto426.unisdk.model.CloudPreferencesSnapshot
import com.anto426.unisdk.model.CloudPreferencesUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val SERVER_SUPPORTED_LANGUAGES = setOf("system", "de", "en", "es", "fr", "it", "pt", "ja", "zh")

/**
 * Coordinates account-scoped cloud preferences with UniMol 4.0.0 `/api/v1/app/preferenze`
 * (`azione: "leggi"` / `"salva"` with optimistic `base` version and `409 Conflict` rebase).
 */
internal class CloudPreferencesSyncManager(
    private val localDataStore: UniLocalDataStore,
) {
    private val lock = Mutex()
    private var syncedAccountKey: String? = null

    suspend fun syncOnAccountEnter(
        accountId: String,
        gateway: UniGateway,
        currentThemeMode: () -> AppThemeMode,
        currentLanguageCode: () -> String,
        applyRemoteThemeMode: (AppThemeMode) -> Unit,
        applyRemoteLanguage: (String) -> Unit,
    ) {
        if (accountId.isBlank()) return
        lock.withLock {
            if (syncedAccountKey == accountId) return
            val scope = LocalDataScope.Account(accountId)
            val snapshot = try {
                gateway.loadCloudPreferences()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                return
            }

            val savedBase = runCatching {
                localDataStore.read(scope, UniAppDataKeys.CloudPreferencesBaseVersion)
            }.getOrDefault(0L)

            if (snapshot.version > 0L && snapshot.version != savedBase) {
                applySnapshot(
                    snapshot = snapshot,
                    currentThemeMode = currentThemeMode(),
                    currentLanguageCode = currentLanguageCode(),
                    applyRemoteThemeMode = applyRemoteThemeMode,
                    applyRemoteLanguage = applyRemoteLanguage,
                )
                runCatching {
                    localDataStore.write(scope, UniAppDataKeys.CloudPreferencesBaseVersion, snapshot.version)
                }
            } else if (snapshot.version == 0L) {
                val localTheme = toServerTheme(currentThemeMode())
                val localLanguage = toServerLanguage(currentLanguageCode())
                if (localTheme != "system" || (localLanguage != null && localLanguage != "system")) {
                    pushLocked(
                        accountId = accountId,
                        gateway = gateway,
                        themeMode = currentThemeMode(),
                        languageCode = currentLanguageCode(),
                    )
                }
            }
            syncedAccountKey = accountId
        }
    }

    suspend fun pushPreferences(
        accountId: String,
        gateway: UniGateway,
        themeMode: AppThemeMode,
        languageCode: String,
    ) {
        if (accountId.isBlank()) return
        lock.withLock {
            pushLocked(
                accountId = accountId,
                gateway = gateway,
                themeMode = themeMode,
                languageCode = languageCode,
            )
        }
    }

    private suspend fun pushLocked(
        accountId: String,
        gateway: UniGateway,
        themeMode: AppThemeMode,
        languageCode: String,
    ) {
        val scope = LocalDataScope.Account(accountId)
        var baseVersion = runCatching {
            localDataStore.read(scope, UniAppDataKeys.CloudPreferencesBaseVersion)
        }.getOrDefault(0L)

        val serverTheme = toServerTheme(themeMode)
        val serverLanguage = toServerLanguage(languageCode)
        val managedKeys = buildList {
            add(CloudPreferencesUpdate.KEY_THEME)
            if (serverLanguage != null) {
                add(CloudPreferencesUpdate.KEY_LANGUAGE)
            }
        }

        repeat(2) { attempt ->
            val result = try {
                gateway.saveCloudPreferences(
                    CloudPreferencesUpdate(
                        baseVersion = baseVersion,
                        managedKeys = managedKeys,
                        theme = serverTheme,
                        language = serverLanguage,
                    ),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                return
            }

            when (result) {
                is CloudPreferencesSaveResult.Saved -> {
                    runCatching {
                        localDataStore.write(scope, UniAppDataKeys.CloudPreferencesBaseVersion, result.version)
                    }
                    return
                }
                is CloudPreferencesSaveResult.Conflict -> {
                    baseVersion = result.serverSnapshot.version
                    runCatching {
                        localDataStore.write(scope, UniAppDataKeys.CloudPreferencesBaseVersion, baseVersion)
                    }
                    if (attempt >= 1) return
                }
            }
        }
    }

    private fun applySnapshot(
        snapshot: CloudPreferencesSnapshot,
        currentThemeMode: AppThemeMode,
        currentLanguageCode: String,
        applyRemoteThemeMode: (AppThemeMode) -> Unit,
        applyRemoteLanguage: (String) -> Unit,
    ) {
        snapshot.theme?.let(::fromServerTheme)?.let { remoteMode ->
            if (remoteMode != currentThemeMode) {
                applyRemoteThemeMode(remoteMode)
            }
        }
        snapshot.language?.let(::fromServerLanguage)?.let { remoteLang ->
            if (remoteLang != currentLanguageCode) {
                applyRemoteLanguage(remoteLang)
            }
        }
    }

    companion object {
        internal fun toServerTheme(mode: AppThemeMode): String = when (mode) {
            AppThemeMode.System -> "system"
            AppThemeMode.Light -> "light"
            AppThemeMode.Dark -> "dark"
        }

        internal fun fromServerTheme(raw: String): AppThemeMode? = when (raw.trim().lowercase()) {
            "system" -> AppThemeMode.System
            "light", "unimol", "mint" -> AppThemeMode.Light
            "dark", "night", "contrast" -> AppThemeMode.Dark
            else -> null
        }

        internal fun toServerLanguage(code: String): String? {
            val normalized = code.trim().lowercase()
            if (normalized.isBlank()) return "system"
            return normalized.takeIf { it in SERVER_SUPPORTED_LANGUAGES }
        }

        internal fun fromServerLanguage(raw: String): String? {
            val normalized = raw.trim().lowercase()
            return when {
                normalized == "system" -> ""
                normalized in SERVER_SUPPORTED_LANGUAGES -> normalized
                else -> null
            }
        }
    }
}
