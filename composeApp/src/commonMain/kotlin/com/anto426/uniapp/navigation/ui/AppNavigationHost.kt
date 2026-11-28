package com.anto426.uniapp.navigation.ui



import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import com.anto426.uniapp.settings.presentation.AppThemeMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.anto426.liquidmonet.components.layout.animatedswitcher.rememberLiquidContentTransition
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.buttons.floatingactionbutton.LiquidFloatingActionButton
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.feedback.dialog.LiquidDialog
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingStyle
import com.anto426.liquidmonet.components.navigation.navigationbar.LiquidNavigationBar
import com.anto426.liquidmonet.components.navigation.navigationbar.LiquidNavigationItem
import com.anto426.liquidmonet.components.navigation.topbar.LiquidTopBar
import com.anto426.liquidmonet.components.navigation.topbar.LiquidTopBarAction
import com.anto426.liquidmonet.glass.LiquidBackground
import com.anto426.liquidmonet.glass.LiquidBackgroundEffect
import com.anto426.liquidmonet.glass.LiquidGlassScene
import com.anto426.liquidmonet.icons.LiquidIcons
import com.kyant.shapes.Capsule
import com.anto426.uniapp.UniBackHandler
import com.anto426.uniapp.account.model.UniAccountSummary
import com.anto426.uniapp.account.presentation.AccountSwitcherViewModel
import com.anto426.uniapp.app.runtime.UniAppRuntime
import com.anto426.uniapp.data.UniAppInitialData
import com.anto426.uniapp.feedback.runtime.AppToastManager
import com.anto426.uniapp.feedback.runtime.LocalAppToastSink
import com.anto426.uniapp.feedback.runtime.info
import com.anto426.uniapp.navigation.model.AppRoute
import com.anto426.uniapp.navigation.model.appTopLevelRoutes
import com.anto426.uniapp.navigation.model.topLevelParent
import com.anto426.uniapp.navigation.presentation.AppShellViewModel
import com.anto426.uniapp.navigation.runtime.AppNavigator
import com.anto426.uniapp.navigation.runtime.rememberAppNavigationState
import com.anto426.uniapp.localization.BindAppLanguage
import com.anto426.uniapp.session.model.AppSessionState
import com.anto426.uniapp.session.presentation.AppSessionViewModel
import com.anto426.uniapp.security.biometric.BiometricAuthenticator
import com.anto426.uniapp.settings.presentation.LanguageViewModel
import com.anto426.uniapp.settings.presentation.SettingsViewModel
import com.anto426.uniapp.settings.presentation.ThemeUiState
import com.anto426.uniapp.settings.presentation.ThemeViewModel
import com.anto426.uniapp.ui.components.layout.LocalNavigationBarVisible
import com.anto426.uniapp.ui.components.layout.LocalUniScreenPadding
import com.anto426.uniapp.ui.components.layout.UniContentHost
import com.anto426.uniapp.ui.components.state.AppLoadingState
import com.anto426.uniapp.ui.motion.LocalUniContentTransition
import com.anto426.uniapp.ui.updates.ChangelogRoute
import com.anto426.uniapp.ui.updates.UpdatesScreen
import com.anto426.uniapp.account.model.UniProfileRole
import com.anto426.uniapp.updates.presentation.AppUpdateViewModel
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppNavigationHost(
    runtime: UniAppRuntime,
    sessionViewModel: AppSessionViewModel,
    sessionState: AppSessionState,
    biometricAuthenticator: BiometricAuthenticator,
    accountSwitcherViewModel: AccountSwitcherViewModel,
    toastManager: AppToastManager,
    themeViewModel: ThemeViewModel,
    themeUiState: ThemeUiState,
) {
    val navigationState = rememberAppNavigationState(sessionState)
    val navigator = navigationState.navigator
    val accountSwitcherState by accountSwitcherViewModel.uiState.collectAsStateWithLifecycle()
    val unlockUiState by sessionViewModel.unlockUiState.collectAsStateWithLifecycle()
    val shellViewModel = viewModel { AppShellViewModel() }
    val shellUiState by shellViewModel.uiState.collectAsStateWithLifecycle()
    val accountAvatars by runtime.sessionController.avatars.images.collectAsStateWithLifecycle()
    val authenticatedAccount = (sessionState as? AppSessionState.Authenticated)?.account
    val accountId = authenticatedAccount?.accountId.orEmpty()
    val profileId = authenticatedAccount?.activeProfileId
    val ownedRepository = accountId.takeIf(String::isNotBlank)?.let { runtime.repositoryFor(it, profileId) }
    val accountRepository = ownedRepository ?: runtime.defaultRepository
    val dataGeneration = accountRepository.generation
    val reservationDeleteActionHost = remember(accountId, profileId, dataGeneration) { ReservationDeleteActionHost() }
    val attendanceScannerActionHost = remember(accountId, profileId, dataGeneration) { AttendanceScannerActionHost() }
    val newsDetailActionHost = remember(accountId, profileId, dataGeneration) { NewsDetailActionHost() }
    val connectedDevicesActionHost = remember(accountId, profileId, dataGeneration) { ConnectedDevicesActionHost() }
    val languageViewModel =
        viewModel(key = "app-language") {
            LanguageViewModel(UniAppInitialData.languages, runtime.localDataStore, toastManager)
        }
    val languageUiState by languageViewModel.uiState.collectAsStateWithLifecycle()
    if (languageUiState.isLoaded) {
        BindAppLanguage(languageUiState.selectedLanguageCode)
    }
    val cloudPrefsSync = remember(runtime.localDataStore) {
        com.anto426.uniapp.settings.data.CloudPreferencesSyncManager(runtime.localDataStore)
    }
    val cloudSyncScope = androidx.compose.runtime.rememberCoroutineScope()
    val isRealAccount = authenticatedAccount != null && !com.anto426.uniapp.demo.DemoAccount.isDemo(authenticatedAccount)
    LaunchedEffect(accountId, ownedRepository, isRealAccount, languageUiState.isLoaded) {
        if (isRealAccount && ownedRepository != null && languageUiState.isLoaded) {
            cloudPrefsSync.syncOnAccountEnter(
                accountId = accountId,
                gateway = ownedRepository,
                currentThemeMode = { themeViewModel.uiState.value.themeMode },
                currentLanguageCode = { languageViewModel.uiState.value.selectedLanguageCode },
                applyRemoteThemeMode = themeViewModel::applyCloudThemeMode,
                applyRemoteLanguage = languageViewModel::applyCloudLanguage,
            )
        }
    }
    androidx.compose.runtime.DisposableEffect(accountId, ownedRepository, isRealAccount, themeViewModel, languageViewModel) {
        if (isRealAccount && ownedRepository != null) {
            themeViewModel.onThemeModeChanged = { nextMode ->
                cloudSyncScope.launch {
                    cloudPrefsSync.pushPreferences(
                        accountId = accountId,
                        gateway = ownedRepository,
                        themeMode = nextMode,
                        languageCode = languageViewModel.uiState.value.selectedLanguageCode,
                    )
                }
            }
            languageViewModel.onLanguageChanged = { nextLang ->
                cloudSyncScope.launch {
                    cloudPrefsSync.pushPreferences(
                        accountId = accountId,
                        gateway = ownedRepository,
                        themeMode = themeViewModel.uiState.value.themeMode,
                        languageCode = nextLang,
                    )
                }
            }
        }
        onDispose {
            themeViewModel.onThemeModeChanged = null
            languageViewModel.onLanguageChanged = null
        }
    }
    val settingsViewModel =
        if (accountId.isNotBlank()) {
            viewModel(key = "app-settings|$accountId") {
                SettingsViewModel(
                    localDataStore = runtime.localDataStore,
                    accountId = accountId,
                    toastSink = toastManager,
                    biometricAuthenticator = biometricAuthenticator,
                    notificationController = runtime.notificationManager,
                )
            }
        } else {
            null
        }
    val updateViewModel = viewModel { AppUpdateViewModel(runtime.updateController, toastManager) }
    val updateUiState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val notificationState by runtime.notificationManager.state.collectAsStateWithLifecycle()
    val storageResetNotice by sessionViewModel.storageResetNotice.collectAsStateWithLifecycle()
    com.anto426.uniapp.updates.platform.NotifyAvailableAppUpdate(updateUiState, notificationState.enabled)
    val updateLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(updateLifecycle, accountRepository) {
        updateLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            accountRepository.maintainFreshData()
        }
    }
    LaunchedEffect(updateLifecycle, runtime) {
        updateLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                runtime.updateController.refresh(force = false)
                kotlinx.coroutines.delay(com.anto426.uniapp.data.UniCachePolicies.AppUpdate.maxAgeMillis)
            }
        }
    }
    LaunchedEffect(runtime) {
        runtime.notificationManager.messages.collect { runtime.updateController.refresh() }
    }
    val sessionRoute = navigator.sessionRoute
    // Wait for reconciliation before rendering restored session content.
    val isResolvingSessionRoute =
        sessionState == AppSessionState.Initializing ||
            (authenticatedAccount != null && ownedRepository == null) ||
            !navigator.canRender(sessionRoute)
    val isMandatoryUpdate = updateUiState.isMandatory &&
        (!runtime.appInfo.isDebuggable || updateUiState.isDebugMandatorySimulated)
    val route = navigator.visibleRoute(isMandatoryUpdate)
    val isChangelog = route == AppRoute.Changelog
    val showSessionDialogs = !isChangelog && !isMandatoryUpdate
    val canShowSessionContent = !isResolvingSessionRoute && !isMandatoryUpdate
    val openChangelog: () -> Unit = { navigator.navigate(AppRoute.Changelog) }
    val goBack: () -> Unit = { navigator.goBack() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val isAuthenticated = sessionState is AppSessionState.Authenticated
    val isProfessor = authenticatedAccount?.isProfessor == true
    val isFullscreenRoute =
        route == AppRoute.Bootstrap ||
            route == AppRoute.Login ||
            route == AppRoute.BiometricPinSetup ||
            route is AppRoute.DocumentViewer
    val showTopBar = !isFullscreenRoute && (isChangelog || isMandatoryUpdate || canShowSessionContent)
    val showBottomBar =
        canShowSessionContent && isAuthenticated && !isFullscreenRoute
    var topBarHeight by remember { mutableStateOf(136.dp) }
    val topLevelRoutes = appTopLevelRoutes
    val topLevelNavigationItems = topLevelRoutes.map { item ->
        val presentation = item.presentation(isProfessor)
        LiquidNavigationItem(
            label = if (themeUiState.navBarShowLabels) presentation.title else "",
            icon = presentation.icon,
        )
    }

    LaunchedEffect(sessionState) { navigator.reconcile() }
    LaunchedEffect(route) {
        shellViewModel.routeChanged(route)
        scrollBehavior.state.heightOffset = 0f
        scrollBehavior.state.contentOffset = 0f
    }
    LaunchedEffect(themeUiState.navBarAutoHide) {
        if (!themeUiState.navBarAutoHide) {
            shellViewModel.updateNavigationBarVisibility(true)
        }
    }

    val navBarAutoHideState = rememberUpdatedState(themeUiState.navBarAutoHide)
    val navigationBarScrollConnection =
        remember(shellViewModel) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (!navBarAutoHideState.value) return Offset.Zero
                    when {
                        available.y < -2f -> shellViewModel.updateNavigationBarVisibility(false)
                        available.y > 2f -> shellViewModel.updateNavigationBarVisibility(true)
                    }
                    return Offset.Zero
                }
            }
        }

    val deviceOffline by com.anto426.uniapp.platform.rememberIsDeviceOffline()
    val engineOffline by accountRepository.engine.isOffline.collectAsStateWithLifecycle()
    LaunchedEffect(deviceOffline, accountRepository) {
        if (!deviceOffline) {
            accountRepository.engine.markOnline()
        }
    }
    val isOffline = deviceOffline || engineOffline

    // Shared above the scene so modal sheets see the same identity and image cache as screens.
    CompositionLocalProvider(
        com.anto426.uniapp.ui.components.account.LocalAccountAvatars provides accountAvatars,
        com.anto426.uniapp.ui.components.display.LocalApplicationImages provides runtime.applicationImages,
        com.anto426.uniapp.platform.LocalAppIsOffline provides isOffline,
    ) {
    LiquidGlassScene(
        modifier = Modifier.fillMaxSize(),
        scrollBehavior = if (showTopBar) scrollBehavior else null,
        background = {
            val isDark = when (themeUiState.themeMode) {
                AppThemeMode.System -> isSystemInDarkTheme()
                AppThemeMode.Light -> false
                AppThemeMode.Dark -> true
            }
            val monetSeed = if (themeUiState.selectedThemeIndex == 0) null else themeUiState.resolveMonetSeed()
            LiquidBackground(
                effect = when (themeUiState.selectedBackgroundStyle) {
                    "Aurora" -> LiquidBackgroundEffect.Aurora
                    "Mesh Glow" -> LiquidBackgroundEffect.MeshGlow
                    "Radiant Beam" -> LiquidBackgroundEffect.RadiantBeam
                    else -> LiquidBackgroundEffect.OrbitalPulse
                },
                isDark = isDark,
                monetSeed = monetSeed,
                intensity = themeUiState.backgroundIntensity,
                speedFactor = themeUiState.backgroundSpeedFactor,
                showVignette = themeUiState.showBackgroundVignette,
            )
        },
        topBar = {
            if (showTopBar) {
                val presentation = route.presentation(isProfessor)
                LiquidTopBar(
                    title = presentation.title,
                    subtitle = presentation.subtitle,
                    scrollBehavior = scrollBehavior,
                    showNavigationIcon = isChangelog || (!isMandatoryUpdate && navigator.canNavigateUp),
                    onNavigationClick = goBack,
                    isSearchActive = shellUiState.isSearchActive,
                    searchQuery = shellUiState.searchQuery,
                    onQueryChange = shellViewModel::updateSearchQuery,
                    onSearchActiveChange = shellViewModel::setSearchActive,
                    searchPlaceholder = stringResource(Res.string.msg_cerca),
                    onHeightChanged = { topBarHeight = it },
                    actionItems = topBarActions(
                        route = route,
                        shellViewModel = shellViewModel,
                        isSearchActive = shellUiState.isSearchActive,
                        onOpenAttendanceScanner = { attendanceScannerActionHost.onOpenScanner?.invoke() },
                        newsDetailActionHost = newsDetailActionHost,
                        connectedDevicesActionHost = connectedDevicesActionHost,
                        account = authenticatedAccount,
                        onSelectProfile = accountSwitcherViewModel::selectProfile,
                    ),
                    actions = {
                        TopBarOfflineBadge(visible = isOffline)
                    },
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Box(Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                    val selectedRoot = navigator.currentTopLevelRoute ?: route.topLevelParent()
                    val selectedIndex = topLevelRoutes.indexOf(selectedRoot).coerceAtLeast(0)
                    LiquidNavigationBar(
                        selectedIndex = selectedIndex,
                        onItemSelected = { navigator.selectTopLevel(topLevelRoutes[it]) },
                        items = topLevelNavigationItems,
                        visible = !themeUiState.navBarAutoHide || shellUiState.isNavigationBarVisible,
                    )
                }
            }
        },
        overlay = {
            when (val visibleRoute = route.takeUnless { isResolvingSessionRoute }) {
                AppRoute.Transport ->
                    LiquidFloatingActionButton(
                        onClick = { navigator.navigate(AppRoute.TransportBooking) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 112.dp),
                        visible = shellUiState.isNavigationBarVisible,
                    ) {
                        Icon(LiquidIcons.Add, contentDescription = null, tint = Color.White)
                    }

                is AppRoute.ReservationDetail ->
                    reservationDeleteActionHost.action
                        ?.takeIf { it.reservationId == visibleRoute.reservationId }
                        ?.let { action ->
                            LiquidFloatingActionButton(
                                onClick = action.onClick,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 112.dp),
                                enabled = action.enabled,
                                visible = shellUiState.isNavigationBarVisible,
                            ) {
                                Icon(
                                    LiquidIcons.Delete,
                                    contentDescription = stringResource(Res.string.ui_cancel_booking),
                                    tint = Color.White,
                                )
                            }
                        }

                else -> Unit
            }
        },
    ) {
        Scaffold(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(
                        if (showTopBar) {
                            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (showBottomBar) {
                            Modifier.nestedScroll(navigationBarScrollConnection)
                        } else {
                            Modifier
                        }
                    ),
            containerColor = Color.Transparent,
            topBar = {
                if (showTopBar) {
                    Spacer(Modifier.height(topBarHeight))
                }
            },
        ) { innerPadding ->
            val screenPadding =
                PaddingValues(
                    top = innerPadding.calculateTopPadding() + if (showTopBar) 12.dp else 0.dp,
                    bottom = if (showBottomBar) 80.dp else innerPadding.calculateBottomPadding() + 16.dp,
                )
            CompositionLocalProvider(
                LocalAppToastSink provides toastManager,
                LocalUniScreenPadding provides screenPadding,
                LocalNavigationBarVisible provides shellUiState.isNavigationBarVisible,
            ) {
                val sessionEntries = if (canShowSessionContent) {
                    // Navigation 3 may retain this entry while initialization changes the session.
                    val currentSessionState = rememberUpdatedState(sessionState)
                    val routeContent: @Composable (AppRoute) -> Unit = { entryRoute ->
                        AppRouteContent(
                            route = entryRoute,
                            reservationDeleteActionHost = reservationDeleteActionHost,
                            attendanceScannerActionHost = attendanceScannerActionHost,
                            newsDetailActionHost = newsDetailActionHost,
                            connectedDevicesActionHost = connectedDevicesActionHost,
                            navigator = navigator,
                            sessionController = runtime.sessionController,
                            accountSwitcherViewModel = accountSwitcherViewModel,
                            accountSwitcherUiState = accountSwitcherState,
                            dataSource = accountRepository,
                            localDataStore = runtime.localDataStore,
                            gradeSimulations = runtime.gradeSimulations,
                            projectData = runtime.projectData,
                            accountId = accountId,
                            searchQuery = shellUiState.searchQuery,
                            isSearchActive = shellUiState.isSearchActive,
                            updateUiState = updateUiState,
                            notificationController = runtime.notificationManager,
                            toastSink = toastManager,
                            biometricAuthenticator = biometricAuthenticator,
                            sessionState = sessionState,
                            unlockUiState = unlockUiState,
                            onRequestUnlock = { sessionViewModel.requestUnlock(biometricAuthenticator, toastManager) },
                            onPasswordUnlock = sessionViewModel::requestPasswordUnlock,
                            onCancelUnlock = sessionViewModel::cancelUnlock,
                            onRetryUpdate = updateViewModel::refresh,
                            onOpenUpdate = updateViewModel::openUpdate,
                            onToggleDebugMandatoryUpdate = updateViewModel::setDebugMandatorySimulation,
                            themeUiState = themeUiState,
                            onThemeModeSelected = themeViewModel::selectThemeMode,
                            onThemeSelected = themeViewModel::selectTheme,
                            onBackgroundStyleSelected = themeViewModel::selectBackgroundStyle,
                            onReducedMotionChanged = themeViewModel::setReducedMotion,
                            onPageTransitionSelected = themeViewModel::selectPageTransition,
                            onLiquidIntensityChanged = themeViewModel::setLiquidIntensity,
                            onGlassQualitySelected = themeViewModel::selectGlassQuality,
                            onBackgroundIntensityChanged = themeViewModel::setBackgroundIntensity,
                            onBackgroundSpeedChanged = themeViewModel::setBackgroundSpeedFactor,
                            onBackgroundVignetteChanged = themeViewModel::setBackgroundVignette,
                            onNavBarShowLabelsChanged = themeViewModel::setNavBarShowLabels,
                            onNavBarAutoHideChanged = themeViewModel::setNavBarAutoHide,
                            onElementEntranceSelected = themeViewModel::selectElementEntrance,
                            onResetTheme = themeViewModel::reset,
                            onCustomColorSelected = themeViewModel::selectCustomColor,
                            languageUiState = languageUiState,
                            onLanguageSelected = languageViewModel::selectLanguage,
                            settingsViewModel = settingsViewModel,
                            onSignOut = {
                                toastManager.info(Res.string.msg_sign_out_in_progress)
                                sessionViewModel.signOut()
                            },
                        )
                    }
                    val currentRouteContent = rememberUpdatedState(routeContent)
                    navigationState.rememberDecoratedEntries { key ->
                        val entryRoute = key as AppRoute
                        NavEntry(key = key, metadata = mapOf(AppScreenTransitions.RouteMetadataKey to entryRoute)) {
                            Box(Modifier.fillMaxSize().graphicsLayer(clip = false)) {
                                if (navigator.canRender(entryRoute)) {
                                    currentRouteContent.value(entryRoute)
                                } else {
                                    LaunchedEffect(entryRoute, currentSessionState.value) { navigator.reconcile() }
                                }
                            }
                        }
                    }
                } else {
                    emptyList()
                }

                when {
                    !canShowSessionContent && isChangelog -> {
                        UniBackHandler(enabled = true, onBack = goBack)
                        ChangelogRoute(updateUiState, viewModelKey = "public-changelog")
                    }
                    isMandatoryUpdate -> UpdatesScreen(
                        uiState = updateUiState,
                        onRetry = updateViewModel::refresh,
                        onOpenUpdate = updateViewModel::openUpdate,
                        onOpenChangelog = openChangelog,
                        onToggleDebugMandatory = updateViewModel::setDebugMandatorySimulation,
                    )
                    isResolvingSessionRoute -> AppLoadingState()
                    else -> {
                        val displayEntries: List<NavEntry<NavKey>> =
                            if (isChangelog && sessionEntries.lastOrNull()?.metadata?.get(AppScreenTransitions.RouteMetadataKey) != AppRoute.Changelog) {
                                sessionEntries + NavEntry<NavKey>(
                                    key = AppRoute.Changelog,
                                    metadata = mapOf(AppScreenTransitions.RouteMetadataKey to AppRoute.Changelog),
                                ) {
                                    Box(Modifier.fillMaxSize().graphicsLayer(clip = false)) {
                                        ChangelogRoute(updateUiState, viewModelKey = "public-changelog")
                                    }
                                }
                            } else {
                                sessionEntries
                            }
                        val selectedTransition = LocalUniContentTransition.current
                        val forwardTransition = rememberLiquidContentTransition<Scene<NavKey>>(
                            transition = selectedTransition,
                            isForward = { from, to -> AppScreenTransitions.isForward(from, to, isPop = false) },
                            transitionFor = { from, to -> AppScreenTransitions.preset(from, to, selectedTransition) },
                        )
                        val backwardTransition = rememberLiquidContentTransition<Scene<NavKey>>(
                            transition = selectedTransition,
                            isForward = { from, to -> AppScreenTransitions.isForward(from, to, isPop = true) },
                            transitionFor = { from, to -> AppScreenTransitions.preset(from, to, selectedTransition) },
                        )
                        NavDisplay(
                            modifier = Modifier.fillMaxSize(),
                            entries = displayEntries,
                            onBack = goBack,
                            transitionSpec = forwardTransition,
                            popTransitionSpec = backwardTransition,
                            predictivePopTransitionSpec = { backwardTransition(this) },
                        )
                    }
                }
            }
        }

        if (showSessionDialogs && storageResetNotice && sessionState !is AppSessionState.Initializing) {
            LiquidDialog(
                title = stringResource(Res.string.ui_storage_reset_title),
                text = stringResource(Res.string.ui_storage_reset_message),
                onDismissRequest = {},
                confirmButton = {
                    LiquidButton(
                        text = stringResource(Res.string.ui_understand),
                        onClick = sessionViewModel::acknowledgeStorageReset,
                        variant = LiquidButtonVariant.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        }
        if (showSessionDialogs && !storageResetNotice && accountSwitcherState.activatingProfileId != null) {
            LiquidDialog(
                title = stringResource(Res.string.ui_home_switch_career),
                onDismissRequest = {},
                content = {
                    LiquidLoading(
                        style = LiquidLoadingStyle.Dots,
                        size = LiquidLoadingSize.Large,
                        message = stringResource(Res.string.ui_loading),
                    )
                },
            )
        } else if (showSessionDialogs && !storageResetNotice && isAuthenticated && accountSwitcherState.profileErrorMessage != null) {
            LiquidDialog(
                title = stringResource(Res.string.msg_impossibile_attivare_il_profilo),
                text = accountSwitcherState.profileErrorMessage,
                onDismissRequest = accountSwitcherViewModel::dismissProfileError,
                confirmButton = {
                    LiquidButton(
                        text = stringResource(Res.string.ui_understand),
                        onClick = accountSwitcherViewModel::dismissProfileError,
                        variant = LiquidButtonVariant.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        } else if (showSessionDialogs && !storageResetNotice && updateUiState.showUpdateSheet) {
            com.anto426.uniapp.ui.updates.AppUpdateSheet(
                state = updateUiState,
                onDismiss = updateViewModel::dismissUpdateSheet,
                onUpdate = updateViewModel::openUpdate,
                onOpenChangelog = {
                    updateViewModel.dismissUpdateSheet()
                    openChangelog()
                },
            )
        }
    }
    }
}

/**
 * Decorates every retained stack independently, as required by Navigation 3 for multiple stacks.
 * Only the active flow (plus Home for exit-through-Home) is exposed to [NavDisplay].
 */
@Composable
private fun com.anto426.uniapp.navigation.runtime.AppNavigationState.rememberDecoratedEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> {
    val decoratedEntries =
        allBackStacks.associateWith { stack ->
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators =
                    listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                entryProvider = entryProvider,
            )
        }

    return stacksInUse.flatMap { stack -> decoratedEntries.getValue(stack) }
}

@Composable
private fun topBarActions(
    route: AppRoute,
    shellViewModel: AppShellViewModel,
    isSearchActive: Boolean,
    onOpenAttendanceScanner: () -> Unit,
    newsDetailActionHost: NewsDetailActionHost,
    connectedDevicesActionHost: ConnectedDevicesActionHost,
    account: UniAccountSummary?,
    onSelectProfile: (String) -> Unit,
): List<LiquidTopBarAction> {
    val contextualActions = when (route) {
        is AppRoute.NewsDetail -> {
            val detailActions: NewsDetailActions? = newsDetailActionHost.actions
            val openOriginal = detailActions?.onOpenOriginal
            val share = detailActions?.onShare
            listOfNotNull(
                if (openOriginal != null) {
                    LiquidTopBarAction(
                        icon = LiquidIcons.OpenInNew,
                        label = stringResource(Res.string.ui_news_open_original),
                        onClick = openOriginal,
                    )
                } else null,
                if (share != null) {
                    LiquidTopBarAction(
                        icon = LiquidIcons.Share,
                        label = stringResource(Res.string.ui_news_share),
                        onClick = share,
                    )
                } else null,
            )
        }

        AppRoute.Contacts,
        AppRoute.Documents,
        AppRoute.News,
        AppRoute.Teachings,
        AppRoute.Theses,
        AppRoute.Reports,
        ->
            listOf(
                LiquidTopBarAction(
                    icon = if (isSearchActive) LiquidIcons.Close else LiquidIcons.Search,
                    label = if (isSearchActive) stringResource(Res.string.ui_search_close) else stringResource(Res.string.msg_cerca_2),
                    onClick = {
                        if (isSearchActive) {
                            shellViewModel.setSearchActive(false)
                            shellViewModel.updateSearchQuery("")
                        } else {
                            shellViewModel.setSearchActive(true)
                        }
                    },
                ),
            )

        AppRoute.Attendance ->
            listOf(
                LiquidTopBarAction(
                    icon = LiquidIcons.QrCode,
                    label = stringResource(Res.string.ui_attendance_action_scan),
                    onClick = onOpenAttendanceScanner,
                ),
            )

        AppRoute.Devices ->
            connectedDevicesActionHost.onDisconnectAll?.let { disconnectAll ->
                listOf(
                    LiquidTopBarAction(
                        icon = LiquidIcons.Close,
                        label = stringResource(Res.string.ui_device_disconnect_all_title),
                        onClick = disconnectAll,
                    ),
                )
            }.orEmpty()

        AppRoute.Transport -> emptyList()

        else -> emptyList()
    }
    val profiles = account?.profiles?.distinctBy { it.profileId }.orEmpty()
    val careerAction = if (route in appTopLevelRoutes && profiles.size > 1 && account != null) {
        listOf(
            LiquidTopBarAction(
                icon = LiquidIcons.SwitchAccount,
                label = stringResource(Res.string.ui_home_switch_career),
                subItems = profiles.map { profile ->
                    val role = stringResource(
                        if (profile.type == UniProfileRole.PROFESSOR) {
                            Res.string.ui_professor_role
                        } else {
                            Res.string.ui_student_role
                        },
                    )
                    val profileName = profile.degreeName.ifBlank { profile.displayName }
                    LiquidTopBarAction(
                        icon = LiquidIcons.SwitchAccount,
                        label = "$role · $profileName",
                        selected = profile.profileId == account.activeProfileId,
                        onClick = { onSelectProfile(profile.profileId) },
                    )
                },
            ),
        )
    } else emptyList()
    return contextualActions + careerAction
}

@Composable
private fun TopBarOfflineBadge(
    visible: Boolean,
) {
    UniContentHost(
        targetState = visible,
        contentAlignment = Alignment.CenterEnd,
        label = "TopBarOfflineBadge",
    ) { isVisible ->
        if (isVisible) {
            LiquidBadge(
                shape = Capsule(),
                modifier = Modifier.padding(end = 12.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = LiquidIcons.WifiOff,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(Res.string.ui_status_offline),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}
