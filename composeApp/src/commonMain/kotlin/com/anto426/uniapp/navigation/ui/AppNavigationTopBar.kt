package com.anto426.uniapp.navigation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.navigation.topbar.LiquidTopBarAction
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.account.model.UniAccountSummary
import com.anto426.uniapp.account.model.UniProfileRole
import com.anto426.uniapp.navigation.model.AppRoute
import com.anto426.uniapp.navigation.model.appTopLevelRoutes
import com.anto426.uniapp.navigation.presentation.AppShellViewModel
import com.anto426.uniapp.navigation.runtime.AppNavigationState
import com.anto426.uniapp.ui.components.layout.UniContentHost
import com.kyant.shapes.Capsule
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
internal fun rememberSingleStackDecoratedEntries(
    backStack: androidx.navigation3.runtime.NavBackStack<NavKey>,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> =
    rememberDecoratedNavEntries(
        backStack = backStack,
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider = entryProvider,
    )

/**
 * Decorates every retained stack independently, as required by Navigation 3 for multiple stacks.
 * Only the active flow (plus Home for exit-through-Home) is exposed to NavDisplay.
 */
@Composable
internal fun AppNavigationState.rememberDecoratedEntries(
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
internal fun topBarActions(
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
            val detailActions: NewsDetailActions? = newsDetailActionHost.current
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
            connectedDevicesActionHost.current?.let { disconnectAll ->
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
internal fun TopBarOfflineBadge(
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
