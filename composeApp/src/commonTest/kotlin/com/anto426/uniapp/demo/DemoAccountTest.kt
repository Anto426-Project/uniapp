package com.anto426.uniapp.demo

import com.anto426.securestorage.SecureStorageManager
import com.anto426.uniapp.account.model.UniAccountCredentials
import com.anto426.uniapp.account.storage.UniAccountStore
import com.anto426.uniapp.data.DemoUniGateway
import com.anto426.uniapp.data.UniCacheEngine
import com.anto426.uniapp.data.UniSessionController
import com.anto426.uniapp.data.local.FakeUniLocalDataStore
import com.anto426.uniapp.session.model.AppSessionState
import com.anto426.uniapp.testing.ResourceTest
import com.anto426.uniapp.testing.StorageTestFactory
import com.anto426.unisdk.UniClient
import com.anto426.unisdk.UniClientConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class DemoAccountTest : ResourceTest() {
    @Test
    fun cancelledAccountActivationDoesNotLeaveSessionSwitching() = runTest {
        val client = HttpClient(MockEngine { error("Unexpected university request") })
        val backend = UniClient(UniClientConfig(httpClient = client))
        val accounts = UniAccountStore(SecureStorageManager(StorageTestFactory(), "demo-cancel-switch"))
        val releaseNotificationBinding = CompletableDeferred<Unit>()
        try {
            val controller = UniSessionController(backend, accounts, FakeUniLocalDataStore()) { owner ->
                if (owner != null) releaseNotificationBinding.await()
            }
            controller.authenticate(UniAccountCredentials(DemoAccount.USERNAME, DemoAccount.PASSWORD))
            val accountId = assertIs<AppSessionState.Authenticated>(controller.state.value).account.accountId
            controller.signOut()

            val switching = async { controller.state.first { it == AppSessionState.Switching } }
            val activation = launch { controller.activate(accountId) }
            switching.await()
            activation.cancelAndJoin()

            assertIs<AppSessionState.SignedOut>(controller.state.value)
        } finally { backend.close(); client.close() }
    }

    @Test
    fun demoLoginRestoreAndSwitchNeverUseTheUniversityBackend() = runTest {
        var requests = 0
        val client = HttpClient(MockEngine { requests++; error("A demo account must never contact the university") })
        val backend = UniClient(UniClientConfig(httpClient = client))
        val accounts = UniAccountStore(SecureStorageManager(StorageTestFactory(), "demo"))
        val local = FakeUniLocalDataStore()
        try {
            val controller = UniSessionController(backend, accounts, local)
            controller.authenticate(UniAccountCredentials(DemoAccount.USERNAME, DemoAccount.PASSWORD))
            val account = assertIs<AppSessionState.Authenticated>(controller.state.value).account
            assertTrue(DemoAccount.isDemo(account))
            val restored = UniSessionController(backend, accounts, local)
            restored.initialize()
            assertEquals(account, assertIs<AppSessionState.Authenticated>(restored.state.value).account)
            controller.signOut()
            controller.activate(account.accountId)
            assertIs<AppSessionState.Authenticated>(controller.state.value)
            assertEquals(0, requests)
        } finally { backend.close(); client.close() }
    }

    @Test
    fun demoUsesTheSharedDeveloperProfileAndPersistsUpdatesWithoutChangingUniversityData() = runTest {
        val client = HttpClient(MockEngine { error("Unexpected university request") })
        val backend = UniClient(UniClientConfig(httpClient = client))
        val accounts = UniAccountStore(SecureStorageManager(StorageTestFactory(), "demo-author"))
        val local = FakeUniLocalDataStore()
        val author = com.anto426.uniapp.project.model.GitHubAuthor(
            login = com.anto426.unisdk.platform.ProjectInfo.authorLogin, name = "Nome dello sviluppatore",
            avatarUrl = "https://avatars.githubusercontent.com/u/123", url = "https://github.com/fixture")
        local.write(com.anto426.uniapp.data.local.LocalDataScope.Application,
            com.anto426.uniapp.data.local.UniAppDataKeys.GitHubProject,
            com.anto426.uniapp.project.model.GitHubProjectSnapshot(author = author))
        try {
            val controller = UniSessionController(backend, accounts, local)
            controller.authenticate(UniAccountCredentials(DemoAccount.USERNAME, DemoAccount.PASSWORD))
            val original = assertIs<AppSessionState.Authenticated>(controller.state.value).account
            assertEquals(author.name, original.displayName)
            assertEquals(author.avatarUrl, original.photoUrl)
            assertEquals(DemoCatalog.load().student.matricola, original.matricola)
            assertEquals(DemoCatalog.load().student.email, original.email)
            val identity = { assertIs<AppSessionState.Authenticated>(controller.state.value).account.let { it.displayName to it.photoUrl } }
            val source = DemoUniGateway(identity = identity, imageLoader = { byteArrayOf(1, 2, 3) })
            val round = source.loadExamRounds().first { !it.booked }
            source.bookExamRound(round)
            controller.updateDemoAuthor(author.copy(name = "Nome aggiornato", avatarUrl = "https://avatars.githubusercontent.com/u/456"))
            val updated = assertIs<AppSessionState.Authenticated>(controller.state.value).account
            assertEquals(original.accountId, updated.accountId)
            assertEquals("Nome aggiornato", updated.displayName)
            assertEquals(updated, accounts.snapshot().accounts.single())
            assertEquals(updated.displayName, source.loadStudentDetails().fullName)
            assertEquals(updated.photoUrl, source.loadStudentDetails().photoUrl)
            assertContentEquals(byteArrayOf(1, 2, 3), source.loadProfileImage(updated.photoUrl!!))
            assertTrue(source.loadExamRounds().first { it.appId == round.appId }.booked)
            controller.updateDemoAuthor(author.copy(login = "another-user", name = "Wrong"))
            assertEquals(updated, assertIs<AppSessionState.Authenticated>(controller.state.value).account)
        } finally { backend.close(); client.close() }
    }

    @Test
    fun incorrectDemoPasswordDoesNotFallThroughToRealAuthentication() = runTest {
        var requests = 0
        val client = HttpClient(MockEngine { requests++; error("Unexpected network") })
        val backend = UniClient(UniClientConfig(httpClient = client))
        val accounts = UniAccountStore(SecureStorageManager(StorageTestFactory(), "demo"))
        try {
            val controller = UniSessionController(backend, accounts, FakeUniLocalDataStore())
            controller.authenticate(UniAccountCredentials(DemoAccount.USERNAME, "incorrect"))
            assertIs<AppSessionState.SignedOut>(controller.state.value)
            assertTrue(accounts.snapshot().accounts.isEmpty())
            assertEquals(0, requests)
        } finally { backend.close(); client.close() }
    }

    @Test
    fun demoDatasetIsCoherentAndSimulatedChangesStayWithinThatSession() = runTest {
        val source = DemoUniGateway()
        val career = source.loadCareer()
        val plan = source.loadStudyPlan()
        assertEquals(career.exams.sumOf { it.cfu ?: 0 }.toString(), career.cfu)
        assertEquals(career.cfuTarget, plan.courses.sumOf { it.cfu ?: 0 })
        assertEquals(career.exams.size, plan.courses.count { it.completed })
        assertEquals(setOf(1, 2, 3), plan.courses.mapNotNull { it.year }.toSet())
        val round = source.loadExamRounds().first { !it.booked }
        source.bookExamRound(round)
        assertTrue(source.loadExamRounds().first { it.appId == round.appId }.booked)
        assertFalse(DemoUniGateway().loadExamRounds().first { it.appId == round.appId }.booked)
        assertTrue(source.loadStudentDetails().badgeQrValue!!.contains("NOT-A-VALID"))
    }

    @Test
    fun demoSharesPortraitWithAccountAvatarStoreAndCommonComponents() = runTest {
        val client = HttpClient(MockEngine { error("Unexpected network") })
        val backend = UniClient(UniClientConfig(httpClient = client))
        val accounts = UniAccountStore(SecureStorageManager(StorageTestFactory(), "demo-avatars"))
        try {
            val controller = UniSessionController(backend, accounts, FakeUniLocalDataStore())
            controller.authenticate(UniAccountCredentials(DemoAccount.USERNAME, DemoAccount.PASSWORD))
            val account = assertIs<AppSessionState.Authenticated>(controller.state.value).account
            val testBytes = byteArrayOf(9, 8, 7)
            val source = DemoUniGateway(
                identity = { account.displayName to account.photoUrl },
                imageLoader = { testBytes },
                portraitSharer = { src, bytes -> controller.avatars.publish(account.accountId, src, bytes) },
            )
            val coordinator = UniCacheEngine(source, backgroundScope)
            coordinator.startPortrait(account)
            controller.avatars.images.first { it.containsKey(account.accountId) }
            val published = controller.avatars.images.value[account.accountId]
            assertNotNull(published)
            assertContentEquals(testBytes, published.bytes)
            assertEquals(account.photoUrl, published.source)
        } finally { backend.close(); client.close() }
    }
}
