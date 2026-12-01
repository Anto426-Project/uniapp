package com.anto426.uniapp.app.runtime

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anto426.firebase.createPushNotificationConnector
import com.anto426.uniapp.account.platform.rememberPlatformUniAccountStore
import com.anto426.uniapp.account.storage.UniAccountStore
import com.anto426.uniapp.data.DemoUniGateway
import com.anto426.uniapp.data.PortalUniGateway
import com.anto426.uniapp.data.UniCacheEngine
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.UniProjectManager
import com.anto426.uniapp.data.UniRepository
import com.anto426.uniapp.data.UniSessionController
import com.anto426.uniapp.data.UniUpdateManager
import com.anto426.uniapp.data.images.ApplicationImageStore
import com.anto426.uniapp.data.local.EncryptedUniLocalDataStore
import com.anto426.uniapp.data.local.LocalDataScope
import com.anto426.uniapp.data.local.UniAppDataKeys
import com.anto426.uniapp.data.local.UniLocalDataStore
import com.anto426.uniapp.demo.DemoAccount
import com.anto426.uniapp.didactics.data.GradeSimulationRepository
import com.anto426.uniapp.notifications.platform.rememberPlatformNotificationPermissionController
import com.anto426.uniapp.notifications.runtime.AppNotificationManager
import com.anto426.uniapp.platform.currentEpochMillis
import com.anto426.uniapp.session.model.AppSessionState
import com.anto426.uniapp.updates.data.UniUpdateManifestClient
import com.anto426.uniapp.updates.model.InstalledAppBuild
import com.anto426.uniapp.updates.platform.rememberPlatformAppUpdateEnvironment
import com.anto426.unisdk.UniClient
import com.anto426.unisdk.UniClientConfig
import com.anto426.unisdk.UniClientInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class UniAppRuntime internal constructor(
    val sessionController: UniSessionController,
    val defaultGateway: UniGateway,
    val localDataStore: UniLocalDataStore,
    private val accountStore: UniAccountStore,
    internal val updateController: UniUpdateManager,
    private val updateManifestClient: UniUpdateManifestClient,
    internal val notificationManager: AppNotificationManager,
    private val uniClient: UniClient,
) {
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dataScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val gradeSimulations = GradeSimulationRepository(localDataStore, dataScope)
    internal val applicationImages = ApplicationImageStore(localDataStore, dataScope)
    internal val projectData = UniProjectManager(dataScope, localDataStore)
    internal val defaultRepository = UniRepository(
        engine = UniCacheEngine(defaultGateway, dataScope),
        sessionController = sessionController,
        updateManager = updateController,
        projectManager = projectData,
    )
    val appInfo: InstalledAppBuild get() = defaultRepository.system.currentInstalledBuild()

    private val lifecycleScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeDataOwner: Pair<String, String?>? = null
    private var activeRepository: UniRepository? = null
    private var generation = 0L
    private var ownerState = sessionController.state.value

    init {
        lifecycleScope.launch {
            sessionController.state.collect(::updateOwner)
        }
        lifecycleScope.launch {
            projectData.uiState.map { it.data?.author }.distinctUntilChanged().collect { author ->
                if (author != null) sessionController.updateDemoAuthor(author)
            }
        }
    }

    private fun updateOwner(state: AppSessionState) {
        if (state === ownerState) return
        val before = (ownerState as? AppSessionState.Authenticated)?.account
        val after = (state as? AppSessionState.Authenticated)?.account
        val beforeOwner = before?.let { it.accountId to it.activeProfileId }
        val afterOwner = after?.let { it.accountId to it.activeProfileId }
        ownerState = state
        if (beforeOwner == afterOwner) {
            if (DemoAccount.isDemo(before) && before != after) {
                activeRepository?.engine?.refresh(listOf(UniDatasets.Student), force = true)
            }
            return
        }
        val previous = activeRepository
        activeRepository = null
        activeDataOwner = null
        if (previous != null) dataScope.launch { previous.close() }
    }

    internal fun repositoryFor(accountId: String, profileId: String?): UniRepository? {
        require(accountId.isNotBlank()) { "Account id cannot be blank" }
        val state = sessionController.state.value
        updateOwner(state)
        val account = (state as? AppSessionState.Authenticated)?.account ?: return null
        if (account.accountId != accountId || account.activeProfileId != profileId) return null
        val ownerKey = accountId to profileId
        activeRepository?.takeIf { activeDataOwner == ownerKey }?.let { return it }
        return run {
            generation += 1
            val engine = UniCacheEngine(
                source = if (DemoAccount.isDemo(account)) DemoUniGateway(
                    identity = {
                        val current = (sessionController.state.value as? AppSessionState.Authenticated)?.account
                            ?.takeIf { it.accountId == accountId } ?: account
                        current.displayName to current.photoUrl
                    },
                    imageLoader = { applicationImages.load(it)?.bytes ?: byteArrayOf() },
                    portraitSharer = { source, bytes ->
                        try {
                            accountStore.writeProfileImage(
                                accountId,
                                source,
                                currentEpochMillis(),
                                bytes,
                            )
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                        }
                        sessionController.avatars.publish(accountId, source, bytes)
                    },
                ) else PortalUniGateway(
                    sessions = sessionController,
                    accounts = accountStore,
                    fixedAccountId = accountId,
                    fixedProfileId = profileId,
                    fallbackToStaleCache = false,
                ),
                parentScope = dataScope,
                generation = generation,
            )
            UniRepository(
                engine = engine,
                sessionController = sessionController,
                updateManager = updateController,
                projectManager = projectData,
            ).also { repo ->
                activeDataOwner = ownerKey
                activeRepository = repo
                engine.startPortrait(account)
                engine.preload(account.isProfessor)
            }
        }
    }

    internal fun close() {
        applicationImages.close()
        projectData.close()
        updateManifestClient.close()
        lifecycleScope.cancel()
        dataScope.cancel()
        notificationManager.close()
        cleanupScope.launch {
            try {
                sessionController.shutdown()
                uniClient.close()
            } finally {
                cleanupScope.cancel()
            }
        }
    }
}

private class UniAppRuntimeViewModel(val runtime: UniAppRuntime) : ViewModel() {
    override fun onCleared() {
        runtime.close()
    }
}

@Composable
internal fun rememberUniAppRuntime(): UniAppRuntime {
    val accountStore = rememberPlatformUniAccountStore()
    val updateEnvironment = rememberPlatformAppUpdateEnvironment()
    val notificationPermissions = rememberPlatformNotificationPermissionController()
    // Retain the data services alongside the ViewModels that depend on them.
    val holder = viewModel {
        val pushConnector = createPushNotificationConnector()
        val runtime = run {
            var sessionControllerRef: UniSessionController? = null
            val notificationManager = AppNotificationManager(pushConnector, notificationPermissions)
            val installedBuild = updateEnvironment.installedBuild
            val uniClient = UniClient(
                UniClientConfig(
                    onSessionTicketUpdated = { session, ticket ->
                        sessionControllerRef?.persistRenewedSessionTicket(session, ticket)
                    },
                    clientInfo = UniClientInfo(
                        name = installedBuild.name,
                        version = installedBuild.versionName,
                        applicationId = installedBuild.applicationId.takeIf { it.isNotBlank() }
                            ?: installedBuild.buildType,
                        deviceNamespace = "uniapp",
                    ),
                    pushTokenProvider = notificationManager::backendToken,
                    debugLogging = installedBuild.isDebuggable,
                ),
            )
            val localDataStore = EncryptedUniLocalDataStore(accountStore)
            val sessionController = UniSessionController(uniClient, accountStore, localDataStore) { accountId ->
                val account = accountId?.let { id ->
                    accountStore.snapshot().accounts.firstOrNull { it.accountId == id }
                }
                if (account == null || DemoAccount.isDemo(account)) {
                    notificationManager.bindOwner(null, false)
                } else {
                    val consent = try {
                        localDataStore.read(LocalDataScope.Account(account.accountId), UniAppDataKeys.NotificationsEnabled)
                    } catch (error: CancellationException) { throw error }
                    catch (_: Exception) { false }
                    notificationManager.bindOwner(account.accountId, consent)
                }
            }.also { sessionControllerRef = it }
            val updateManifestClient = UniUpdateManifestClient()
            UniAppRuntime(
                sessionController = sessionController,
                defaultGateway = PortalUniGateway(sessionController, accountStore),
                localDataStore = localDataStore,
                accountStore = accountStore,
                updateController =
                    UniUpdateManager(
                        source = updateManifestClient,
                        installedBuild = installedBuild,
                        launcher = updateEnvironment.launcher,
                    ),
                updateManifestClient = updateManifestClient,
                notificationManager = notificationManager,
                uniClient = uniClient,
            )
        }
        UniAppRuntimeViewModel(runtime)
    }
    return holder.runtime
}
