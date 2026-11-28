package com.anto426.uniapp.ui.transport

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.codes.DecodedCode
import com.anto426.uniapp.data.contract.TransportReservation
import com.anto426.uniapp.data.contract.TripDirection
import com.anto426.uniapp.ui.components.cards.UniHeroFlipTrigger
import com.anto426.uniapp.ui.components.cards.UniHeroGlassCard
import com.anto426.uniapp.ui.components.display.UniInsetGroup
import com.anto426.uniapp.ui.components.display.UniInsetRow
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.transport.components.ReservationHeroBackFace
import com.anto426.uniapp.ui.transport.components.ReservationHeroFrontFace
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private data class ReservationDetailRowSpec(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val copyable: Boolean = false,
)

@Suppress("DEPRECATION")
@Composable
fun ReservationDetailScreen(
    reservation: TransportReservation,
    ticketCode: DecodedCode?,
    onCopied: (String) -> Unit = {},
) {
    val colorScheme = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val copyLabel = stringResource(Res.string.ui_tax_pagopa_copy)
    val isAndata = reservation.direction == TripDirection.ANDATA

    val hasBothStops = reservation.departureStop.isNotBlank() && reservation.arrivalStop.isNotBlank()
    val fallbackRouteLabel = reservation.departureStop
        .ifBlank { reservation.arrivalStop }
        .ifBlank { reservation.route }
    val ticketCodeValue = reservation.ticketNumber.trim().ifBlank { reservation.id.trim() }

    val detailRows = buildList {
        if (hasBothStops) {
            add(
                ReservationDetailRowSpec(
                    title = stringResource(Res.string.ui_trip_departure_stop),
                    value = reservation.departureStop,
                    icon = LiquidIcons.ArrowForward,
                    tint = colorScheme.primary,
                ),
            )
            add(
                ReservationDetailRowSpec(
                    title = stringResource(Res.string.ui_trip_arrival_stop),
                    value = reservation.arrivalStop,
                    icon = LiquidIcons.NavigationBar,
                    tint = colorScheme.tertiary,
                ),
            )
        } else if (fallbackRouteLabel.isNotBlank()) {
            add(
                ReservationDetailRowSpec(
                    title = stringResource(Res.string.ui_trip_route),
                    value = fallbackRouteLabel,
                    icon = LiquidIcons.NavigationBar,
                    tint = colorScheme.primary,
                ),
            )
        }

        add(
            ReservationDetailRowSpec(
                title = stringResource(Res.string.ui_transport_trip_date),
                value = reservation.date.ifBlank { stringResource(Res.string.ui_transport_date_unavailable) } +
                    reservation.time.takeIf(String::isNotBlank)?.let { " · $it" }.orEmpty(),
                icon = LiquidIcons.Calendar,
                tint = colorScheme.primary,
            ),
        )

        add(
            ReservationDetailRowSpec(
                title = stringResource(Res.string.ui_transport_direction_title),
                value = if (isAndata) {
                    stringResource(Res.string.ui_trip_outbound)
                } else {
                    stringResource(Res.string.ui_trip_return)
                },
                icon = if (isAndata) LiquidIcons.ArrowForward else LiquidIcons.ArrowBack,
                tint = colorScheme.secondary,
            ),
        )

        if (reservation.busNumber.isNotBlank()) {
            add(
                ReservationDetailRowSpec(
                    title = stringResource(Res.string.ui_trip_bus_assigned),
                    value = stringResource(Res.string.ui_transport_navetta_number, reservation.busNumber),
                    icon = LiquidIcons.Badge,
                    tint = colorScheme.primary,
                ),
            )
        }

        if (ticketCodeValue.isNotBlank()) {
            add(
                ReservationDetailRowSpec(
                    title = stringResource(Res.string.ui_ticket_digital_code),
                    value = ticketCodeValue,
                    icon = LiquidIcons.QrCode,
                    tint = colorScheme.secondary,
                    copyable = true,
                ),
            )
        }
    }

    UniScreenColumn {
        // 1. Hero Ticket Card with 3D Flip
        UniAnimatedEntrance(order = 0) {
            UniHeroGlassCard(
                height = 370.dp,
                flipTrigger = UniHeroFlipTrigger.CLICK,
                frontContent = {
                    ReservationHeroFrontFace(
                        reservation = reservation,
                    )
                },
                backContent = {
                    ReservationHeroBackFace(
                        reservation = reservation,
                        code = ticketCode,
                    )
                },
            )
        }

        // 2. Dettagli Biglietto e Viaggio
        if (detailRows.isNotEmpty()) {
            UniAnimatedEntrance(order = 1) {
                LiquidSectionHeader(
                    title = stringResource(Res.string.ui_trip_details),
                )
            }

            UniInsetGroup(entranceOrder = 2) {
                detailRows.forEachIndexed { index, row ->
                    UniInsetRow(
                        title = row.title,
                        subtitle = row.value,
                        icon = row.icon,
                        iconTint = row.tint,
                        subtitleMaxLines = 2,
                        showDivider = index < detailRows.lastIndex,
                        onClick = if (row.copyable) {
                            {
                                clipboard.setText(AnnotatedString(row.value))
                                onCopied(row.title)
                            }
                        } else {
                            null
                        },
                        trailingContent = if (row.copyable) {
                            {
                                LiquidBadge(
                                    text = copyLabel,
                                    containerColor = row.tint.copy(alpha = 0.14f),
                                    contentColor = row.tint,
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}
