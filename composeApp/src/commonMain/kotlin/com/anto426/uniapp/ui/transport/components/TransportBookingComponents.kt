package com.anto426.uniapp.ui.transport.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.data.contract.TripBookingDirection
import com.anto426.uniapp.transport.presentation.seatAlertKey
import com.anto426.uniapp.transport.presentation.transportRouteStopsFor
import com.anto426.unisdk.model.TransportCalendarDay
import com.anto426.unisdk.model.TransportDirection
import com.anto426.unisdk.model.TransportSeatAlert
import com.kyant.shapes.RoundedRectangle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private data class BookingLegEntry(
    val label: String,
    val direction: TransportDirection,
    val isFull: Boolean,
    val availableSeats: Int,
)

@Composable
internal fun TransportBookingSelectionCard(
    selectedRoute: String,
    routeCode: String,
    selectedDates: List<LocalDate>,
    selectedDirection: TripBookingDirection,
    calendarDaysByIso: Map<String, TransportCalendarDay>,
    isLoadingCalendar: Boolean,
    seatAlerts: List<TransportSeatAlert>,
    togglingSeatAlertKey: String?,
    monthNamesShort: List<String>,
    onToggleSeatAlert: (LocalDate, TransportDirection, Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val routeHeadline = remember(selectedRoute, selectedDirection) {
        val stops = transportRouteStopsFor(
            routeLabel = selectedRoute,
            direction = if (selectedDirection == TripBookingDirection.RETURN) {
                TripBookingDirection.RETURN
            } else {
                TripBookingDirection.OUTBOUND
            },
        )
        if (stops.arrivalStop.isNotEmpty()) {
            val separator = if (selectedDirection == TripBookingDirection.ROUND_TRIP) " ⇄ " else " → "
            "${stops.departureStop}$separator${stops.arrivalStop}"
        } else {
            stops.label
        }
    }
    val directionBadge = when (selectedDirection) {
        TripBookingDirection.OUTBOUND -> stringResource(Res.string.ui_transport_outbound_short)
        TripBookingDirection.RETURN -> stringResource(Res.string.ui_transport_return_short)
        TripBookingDirection.ROUND_TRIP -> stringResource(Res.string.ui_transport_round_trip_short)
    }
    val directionIcon = when (selectedDirection) {
        TripBookingDirection.OUTBOUND -> LiquidIcons.ArrowForward
        TripBookingDirection.RETURN -> LiquidIcons.ArrowBack
        TripBookingDirection.ROUND_TRIP -> LiquidIcons.Refresh
    }
    val outboundShort = stringResource(Res.string.ui_transport_outbound_short)
    val returnShort = stringResource(Res.string.ui_transport_return_short)
    val activeAlertKeys = remember(seatAlerts) {
        seatAlerts.mapTo(HashSet()) { seatAlertKey(it.routeCode, it.date, it.direction) }
    }

    LiquidCard(
        shape = RoundedRectangle(24.dp),
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Compact Route & Direction header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = directionIcon,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.liquidIconContainer(
                        containerSize = 32.dp,
                        iconSize = 17.dp,
                        containerColor = colorScheme.primary.copy(alpha = 0.14f),
                        shape = RoundedRectangle(10.dp),
                    ),
                )
                Text(
                    text = routeHeadline,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isLoadingCalendar) {
                    LiquidLoading(size = LiquidLoadingSize.Small)
                } else {
                    LiquidBadge(
                        text = directionBadge,
                        containerColor = colorScheme.primary.copy(alpha = 0.14f),
                        contentColor = colorScheme.primary,
                    )
                }
            }

            LiquidHorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.08f))

            // Per-date live availability & inline seat-alert controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                selectedDates.forEachIndexed { dateIndex, date ->
                    key(date) {
                        val dateIso = date.toString()
                        val formattedDate = formatBookingDate(date, monthNamesShort)
                        val calDay = calendarDaysByIso[dateIso]

                        when {
                            calDay == null && isLoadingCalendar -> {
                                BookingDateStatusRow(
                                    label = formattedDate,
                                    statusText = stringResource(Res.string.ui_transport_booking_availability_loading),
                                )
                            }

                            calDay == null -> {
                                BookingDateStatusRow(
                                    label = formattedDate,
                                    statusText = stringResource(Res.string.ui_transport_booking_availability_unavailable),
                                )
                            }

                            !calDay.active -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = formattedDate,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSurface,
                                    )
                                    LiquidBadge(
                                        text = stringResource(Res.string.ui_transport_calendar_inactive),
                                        containerColor = colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        contentColor = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            else -> {
                                val legs = remember(calDay, selectedDirection, outboundShort, returnShort) {
                                    buildList {
                                        if (selectedDirection != TripBookingDirection.RETURN) {
                                            add(
                                                BookingLegEntry(
                                                    label = outboundShort,
                                                    direction = TransportDirection.OUTBOUND,
                                                    isFull = calDay.outward.isFull,
                                                    availableSeats = calDay.outward.availableSeats,
                                                ),
                                            )
                                        }
                                        if (selectedDirection != TripBookingDirection.OUTBOUND) {
                                            add(
                                                BookingLegEntry(
                                                    label = returnShort,
                                                    direction = TransportDirection.RETURN,
                                                    isFull = calDay.returnTrip.isFull,
                                                    availableSeats = calDay.returnTrip.availableSeats,
                                                ),
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (legs.size > 1) {
                                        Text(
                                            text = formattedDate,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    legs.forEach { leg ->
                                        val alertKey = seatAlertKey(routeCode, dateIso, leg.direction)
                                        val hasAlert = alertKey in activeAlertKeys
                                        BookingLegAvailabilityRow(
                                            label = if (legs.size == 1) formattedDate else leg.label,
                                            emphasizeLabel = legs.size == 1,
                                            isFull = leg.isFull,
                                            availableSeats = leg.availableSeats,
                                            hasAlert = hasAlert,
                                            isTogglingAlert = togglingSeatAlertKey == alertKey,
                                            onToggleAlert = { onToggleSeatAlert(date, leg.direction, !hasAlert) },
                                        )
                                    }
                                }
                            }
                        }

                        if (dateIndex < selectedDates.lastIndex) {
                            LiquidHorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.08f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TransportActiveSeatAlertsCard(
    alerts: List<TransportSeatAlert>,
    togglingSeatAlertKey: String?,
    monthNamesShort: List<String>,
    onToggleSeatAlert: (LocalDate, TransportDirection, Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val outboundShort = stringResource(Res.string.ui_transport_outbound_short)
    val returnShort = stringResource(Res.string.ui_transport_return_short)

    LiquidCard(
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = LiquidIcons.Notifications,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(Res.string.ui_transport_notifications_seat),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                LiquidBadge(
                    text = alerts.size.toString(),
                    containerColor = colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = colorScheme.primary,
                )
            }

            alerts.forEachIndexed { index, alert ->
                val alertKey = seatAlertKey(alert.routeCode, alert.date, alert.direction)
                key(alertKey) {
                    val parsedDate = remember(alert.date) {
                        runCatching { LocalDate.parse(alert.date) }.getOrNull()
                    }
                    val dateLabel = parsedDate?.let { formatBookingDate(it, monthNamesShort) } ?: alert.date
                    val directionLabel = if (alert.direction == TransportDirection.RETURN) returnShort else outboundShort

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "$dateLabel · $directionLabel",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (parsedDate != null) {
                            Spacer(Modifier.width(8.dp))
                            LiquidButton(
                                text = stringResource(Res.string.ui_transport_seat_alert_active),
                                onClick = { onToggleSeatAlert(parsedDate, alert.direction, false) },
                                isLoading = togglingSeatAlertKey == alertKey,
                                leadingIcon = {
                                    Icon(
                                        imageVector = LiquidIcons.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                variant = LiquidButtonVariant.Tonal,
                                size = LiquidButtonSize.Small,
                            )
                        }
                    }

                    if (index < alerts.lastIndex) {
                        LiquidHorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.08f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingDateStatusRow(
    label: String,
    statusText: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BookingLegAvailabilityRow(
    label: String,
    emphasizeLabel: Boolean,
    isFull: Boolean,
    availableSeats: Int,
    hasAlert: Boolean,
    isTogglingAlert: Boolean,
    onToggleAlert: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors
    val badgeColor = when {
        isFull -> colorScheme.error
        availableSeats <= 5 -> glassColors.warning
        else -> glassColors.success
    }
    val badgeText = if (isFull) {
        stringResource(Res.string.ui_transport_calendar_full)
    } else {
        stringResource(Res.string.ui_transport_calendar_seats, availableSeats)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = (if (emphasizeLabel) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall)
                    .copy(fontFeatureSettings = "tnum"),
                fontWeight = if (emphasizeLabel) FontWeight.SemiBold else FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            LiquidBadge(
                text = badgeText,
                containerColor = badgeColor.copy(alpha = 0.16f),
                contentColor = badgeColor,
            )
        }

        if (isFull) {
            LiquidButton(
                text = stringResource(
                    if (hasAlert) {
                        Res.string.ui_transport_seat_alert_active
                    } else {
                        Res.string.ui_transport_seat_alert_button
                    },
                ),
                onClick = onToggleAlert,
                isLoading = isTogglingAlert,
                leadingIcon = {
                    Icon(
                        imageVector = if (hasAlert) LiquidIcons.Check else LiquidIcons.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                variant = if (hasAlert) LiquidButtonVariant.Secondary else LiquidButtonVariant.Tonal,
                size = LiquidButtonSize.Small,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatBookingDate(date: LocalDate, monthNamesShort: List<String>): String {
    val monthLabel = monthNamesShort.getOrElse(date.month.number - 1) { date.month.number.toString() }
    return "${date.day} $monthLabel ${date.year}"
}
