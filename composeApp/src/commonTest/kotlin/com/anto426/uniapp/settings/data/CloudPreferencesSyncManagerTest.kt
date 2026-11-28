package com.anto426.uniapp.settings.data

import com.anto426.uniapp.data.FakeUniAppDataSource
import com.anto426.uniapp.data.local.FakeUniLocalDataStore
import com.anto426.uniapp.data.local.LocalDataScope
import com.anto426.uniapp.data.local.UniAppDataKeys
import com.anto426.uniapp.settings.presentation.AppThemeMode
import com.anto426.unisdk.model.CloudPreferencesSaveResult
import com.anto426.unisdk.model.CloudPreferencesSnapshot
import com.anto426.unisdk.model.CloudPreferencesUpdate
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CloudPreferencesSyncManagerTest {
    @Test
    fun syncOnAccountEnterAppliesRemoteThemeAndLanguageAndStoresBaseVersion() = runTest {
        val store = FakeUniLocalDataStore()
        val gateway = object : FakeUniAppDataSource() {
            override suspend fun loadCloudPreferences() = CloudPreferencesSnapshot(
                version = 12345L,
                theme = "dark",
                language = "en",
            )
        }
        var appliedTheme: AppThemeMode? = null
        var appliedLanguage: String? = null
        val manager = CloudPreferencesSyncManager(store)

        manager.syncOnAccountEnter(
            accountId = "acc-1",
            gateway = gateway,
            currentThemeMode = { AppThemeMode.System },
            currentLanguageCode = { "it" },
            applyRemoteThemeMode = { appliedTheme = it },
            applyRemoteLanguage = { appliedLanguage = it },
        )

        assertEquals(AppThemeMode.Dark, appliedTheme)
        assertEquals("en", appliedLanguage)
        assertEquals(12345L, store.read(LocalDataScope.Account("acc-1"), UniAppDataKeys.CloudPreferencesBaseVersion))
    }

    @Test
    fun pushPreferencesRebasesAndRetriesOnceOnConflict() = runTest {
        val store = FakeUniLocalDataStore()
        store.write(LocalDataScope.Account("acc-1"), UniAppDataKeys.CloudPreferencesBaseVersion, 10L)
        val seenBases = mutableListOf<Long>()
        val gateway = object : FakeUniAppDataSource() {
            override suspend fun saveCloudPreferences(update: CloudPreferencesUpdate): CloudPreferencesSaveResult {
                seenBases += update.baseVersion
                return if (seenBases.size == 1) {
                    CloudPreferencesSaveResult.Conflict(CloudPreferencesSnapshot(version = 25L, theme = "light"))
                } else {
                    CloudPreferencesSaveResult.Saved(version = 26L)
                }
            }
        }
        val manager = CloudPreferencesSyncManager(store)

        manager.pushPreferences(
            accountId = "acc-1",
            gateway = gateway,
            themeMode = AppThemeMode.Dark,
            languageCode = "it",
        )

        assertEquals(listOf(10L, 25L), seenBases)
        assertEquals(26L, store.read(LocalDataScope.Account("acc-1"), UniAppDataKeys.CloudPreferencesBaseVersion))
    }
}
