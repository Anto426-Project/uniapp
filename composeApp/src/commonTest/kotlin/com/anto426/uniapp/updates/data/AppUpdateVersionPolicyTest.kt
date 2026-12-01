package com.anto426.uniapp.updates.data

import com.anto426.uniapp.app.info.AppInfo
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppUpdateVersionPolicyTest {
    @Test
    fun semanticMinorVersionsAreComparedNumerically() {
        assertTrue(isInstalledVersionBelowMinimum("1.9", "1.10"))
        assertFalse(isInstalledVersionBelowMinimum("1.10", "1.9"))
    }

    @Test
    fun versionPrefixesAndMissingSegmentsAreSupported() {
        assertTrue(isInstalledVersionBelowMinimum("v2.0", "2.0.1"))
        assertFalse(isInstalledVersionBelowMinimum("2.1.0-beta", "2.1"))
    }

    @Test
    fun unknownVersionsNeverForceAnUpdate() {
        assertFalse(isInstalledVersionBelowMinimum(null, "2.0"))
        assertFalse(isInstalledVersionBelowMinimum("unknown", "2.0"))
    }

    @Test
    fun manifestWithoutVersionCodeFallsBackToSemanticVersion() = runTest {
        val http = HttpClient(
            MockEngine {
                respond(
                    content = """{
                      "channels": {"stable": {"release": {
                        "latestVersion": "1.5.1",
                        "minSupportedVersion": "1.1.0",
                        "minSupportedVersionCode": 7,
                        "mandatory": false,
                        "downloadUrl": "https://example.invalid/app.apk"
                      }}}
                    }""".trimIndent(),
                    status = HttpStatusCode.OK,
                )
            },
        )
        val loader = UniUpdateManifestClient(client = http, ownsClient = false)
        try {
            val info = loader.load(
                AppInfo(versionName = "1.2.0", versionCode = 5, platform = "android"),
            ) ?: error("Missing update")
            assertTrue(info.isUpdateAvailable)
            assertEquals(7, info.minSupportedVersionCode)
        } finally {
            http.close()
        }
    }

    @Test
    fun legacyBetaPreferenceMigratesToSingleReleaseWithoutDowngrading() = runTest {
        val http = HttpClient(
            MockEngine {
                respond(
                    """{
                      "channels": {
                        "stable": {"release": {"latestVersion":"1.8.9", "latestVersionCode":199,
                          "minSupportedVersion":"1.8.5", "minSupportedVersionCode":195, "mandatory":true}}
                      }
                    }""",
                    HttpStatusCode.OK,
                )
            },
        )
        val loader = UniUpdateManifestClient(client = http, ownsClient = false)
        try {
            val outdated = loader.load(
                AppInfo(versionName = "1.8.8-beta", versionCode = 198, platform = "android"),
            )!!
            assertEquals("stable", outdated.channel)
            assertTrue(outdated.isUpdateAvailable)
            assertTrue(outdated.isMandatory)
            val newer = loader.load(
                AppInfo(versionName = "2.0", versionCode = 200, platform = "android"),
            )!!
            assertFalse(newer.isUpdateAvailable)
            assertFalse(newer.isMandatory)
        } finally {
            http.close()
        }
    }

    @Test
    fun minimumBuildCodeTakesPriorityOverMarketingVersion() = runTest {
        val http = HttpClient(
            MockEngine {
                respond(
                    """{
                      "latestVersion":"3.0", "latestVersionCode":201, "minSupportedVersion":"2.5",
                      "minSupportedVersionCode":195, "mandatory":false
                    }""",
                    HttpStatusCode.OK,
                )
            },
        )
        val loader = UniUpdateManifestClient(client = http, ownsClient = false)
        try {
            val info = loader.load(
                AppInfo(versionName = "2.0", versionCode = 200, platform = "android"),
            )!!
            assertTrue(info.isUpdateAvailable)
            assertFalse(info.isMandatory)
        } finally {
            http.close()
        }
    }
}
