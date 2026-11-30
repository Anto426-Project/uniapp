package com.anto426.uniapp.ui.transport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.components.navigation.navigationbar.LiquidNavigationItem
import com.anto426.liquidmonet.components.navigation.tabbar.LiquidTabBar
import com.anto426.liquidmonet.components.selection.chip.LiquidChip
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.data.contract.TransportReservation
import com.anto426.uniapp.data.contract.TripDirection
import com.anto426.uniapp.transport.presentation.TransportUiState
import com.anto426.uniapp.ui.components.display.UniInsetGroup
import com.anto426.uniapp.ui.components.items.TransportReservationItem
import com.anto426.uniapp.ui.components.layout.UniHorizontalChipRow
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.components.layout.UniTabContentHost
import com.anto426.uniapp.ui.components.layout.uniListEntranceOrder
import com.anto426.unisdk.model.TransportApplicationSubmission
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private enum class TransportDirectionFilter {
    ALL,
    OUTBOUND,
    RETURN,
}

@Composable
fun TransportScreen(
    uiState: TransportUiState,
    onTabSelected: (Int) -> Unit = {},
    onReservationClick: ((TransportReservation) -> Unit)? = null,
    onBookClick: (() -> Unit)? = null,
    onRequestSubscription: (String) -> Unit = {},
    onOpenSubscriptionPdf: (subscriptionId: String, title: String) -> Unit = { _, _ -> },
    onLoadRequirements: () -> Unit = {},
    onSubmitApplication: (TransportApplicationSubmission) -> Unit = {},
    onCancelApplication: (String) -> Unit = {},
    onOpenNoticeUrl: (url: String, title: String) -> Unit = { _, _ -> },
) {
    val transportTabs = listOf(
        LiquidNavigationItem(
            label = stringResource(Res.string.ui_transport_tab_shuttles),
            icon = LiquidIcons.Time,
        ),
        LiquidNavigationItem(
            label = stringResource(Res.string.ui_transport_tab_subscriptions),
            icon = LiquidIcons.Badge,
        ),
        LiquidNavigationItem(
            label = stringResource(Res.string.ui_transport_tab_notices),
            icon = LiquidIcons.Notifications,
        ),
    )

    val activeTab = uiState.selectedTab.coerceIn(0, transportTabs.lastIndex)

    UniScreenColumn {
        LiquidTabBar(
            items = transportTabs,
            selectedIndex = activeTab,
            onTabSelected = onTabSelected,
        )

        UniTabContentHost(
            selectedTab = activeTab,
            tabCount = transportTabs.size,
            label = "TransportScreenTabs",
        ) { tab ->
            when (tab) {
                1 -> TransportSubscriptionsContent(
                    uiState = uiState,
                    onRequestSubscription = onRequestSubscription,
                    onOpenSubscriptionPdf = onOpenSubscriptionPdf,
                    onLoadRequirements = onLoadRequirements,
                    onSubmitApplication = onSubmitApplication,
                    onCancelApplication = onCancelApplication,
                )

                2 -> TransportNoticesContent(
                    uiState = uiState,
                    onOpenNoticeUrl = onOpenNoticeUrl,
                )

                else -> TransportShuttlesTabContent(
                    uiState = uiState,
                    onReservationClick = onReservationClick,
                    onBookClick = onBookClick,
                )
            }
        }
    }
}

@Composable
private fun TransportShuttlesTabContent(
    uiState: TransportUiState,
    onReservationClick: ((TransportReservation) -> Unit)?,
    onBookClick: (() -> Unit)?,
) {
    var directionFilter by rememberSaveable { mutableStateOf(TransportDirectionFilter.ALL) }
    val allReservations = remember(uiState.days) { uiState.days.flatMap { it.reservations } }
    val outboundCount = remember(allReservations) { allReservations.count { it.direction == TripDirection.ANDATA } }
    val returnCount = remember(allReservations) { allReservations.count { it.direction == TripDirection.RITORNO } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (allReservations.isEmpty()) {
            UniExpressiveStatusState(
                title = stringResource(Res.string.ui_transport_empty_reservations),
                description = stringResource(Res.string.ui_state_no_data),
                mainIcon = LiquidIcons.Calendar,
                actionLabel = onBookClick?.let { stringResource(Res.string.ui_transport_book_ride) },
                onActionClick = onBookClick,
                inline = true,
            )
        } else {
            if (outboundCount > 0 && returnCount > 0) {
                val filterOptions = listOf(
                    TransportDirectionFilter.ALL to stringResource(Res.string.ui_transport_all_filter),
                    TransportDirectionFilter.OUTBOUND to stringResource(Res.string.ui_transport_outbound_short),
                    TransportDirectionFilter.RETURN to stringResource(Res.string.ui_transport_return_short),
                )
                UniHorizontalChipRow {
                    filterOptions.forEach { (option, label) ->
                        key(option) {
                            val selected = directionFilter == option
                            LiquidChip(
                                label = label,
                                selected = selected,
                                leadingIcon = if (selected) LiquidIcons.Check else null,
                                onClick = { directionFilter = option },
                            )
                        }
                    }
                }
            }

            val activeFilteredDays = remember(uiState.days, directionFilter) {
                uiState.days.mapNotNull { day ->
                    val visibleReservations = when (directionFilter) {
                        TransportDirectionFilter.ALL -> day.reservations
                        TransportDirectionFilter.OUTBOUND -> day.reservations.filter { it.direction == TripDirection.ANDATA }
                        TransportDirectionFilter.RETURN -> day.reservations.filter { it.direction == TripDirection.RITORNO }
                    }
                    if (visibleReservations.isEmpty()) null else day.copy(reservations = visibleReservations)
                }
            }

            if (activeFilteredDays.isEmpty()) {
                UniExpressiveStatusState(
                    title = stringResource(Res.string.ui_transport_filter_empty),
                    description = stringResource(Res.string.ui_transport_filter_empty_desc),
                    inline = true,
                )
            } else {
                activeFilteredDays.forEachIndexed { dayIndex, day ->
                    key(day.date) {
                        val outgoing = day.reservations.count { it.direction == TripDirection.ANDATA }
                        val returning = day.reservations.count { it.direction == TripDirection.RITORNO }
                        val filteredSummary = buildList {
                            if (outgoing > 0) add("$outgoing ${stringResource(Res.string.ui_transport_outbound_short)}")
                            if (returning > 0) add("$returning ${stringResource(Res.string.ui_transport_return_short)}")
                        }.joinToString(" · ").ifBlank { day.directionSummary }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidSectionHeader(
                                title = day.date.ifBlank { stringResource(Res.string.ui_transport_date_unavailable) },
                                subtitle = filteredSummary,
                            )

                            UniInsetGroup(
                                cornerRadius = 24.dp,
                                entranceOrder = uniListEntranceOrder(dayIndex),
                            ) {
                                day.reservations.forEachIndexed { index, reservation ->
                                    key(reservation.id, reservation.direction, reservation.time, reservation.route) {
                                        TransportReservationItem(
                                            reservation = reservation,
                                            onClick = onReservationClick?.let { open -> { open(reservation) } },
                                            showDivider = index < day.reservations.lastIndex,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(76.dp))
            }
        }
    }
}
