package com.anto426.uniapp.ui.transport

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.pickers.datepicker.LiquidDatePicker
import com.anto426.liquidmonet.components.pickers.datepicker.rememberLiquidDatePickerState
import com.anto426.liquidmonet.components.pickers.datepicker.state.LiquidDatePickerFilter
import com.anto426.liquidmonet.components.pickers.datepicker.state.LiquidDatePickerLabels
import com.anto426.liquidmonet.components.pickers.datepicker.state.LiquidDateSelectionMode
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegment
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegmentedControl
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegmentedControlSize
import com.anto426.liquidmonet.components.selection.select.LiquidSelect
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.data.contract.TripBookingDirection
import com.anto426.uniapp.transport.presentation.TransportBookingUiState
import com.anto426.uniapp.transport.presentation.isTransportBookingDateAllowed
import com.anto426.uniapp.transport.presentation.isTransportDateBooked
import com.anto426.uniapp.transport.presentation.transportBookingWindow
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.transport.components.TransportActiveSeatAlertsCard
import com.anto426.uniapp.ui.transport.components.TransportBookingSelectionCard
import com.anto426.unisdk.model.TransportDirection
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun TransportBookingScreen(
    uiState: TransportBookingUiState,
    onRouteSelected: (String) -> Unit,
    onBook: (List<LocalDate>, TripBookingDirection) -> Unit,
    onToggleSeatAlert: (LocalDate, TransportDirection, Boolean) -> Unit = { _, _, _ -> },
) {
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    var selectedDirection by remember { mutableStateOf(TripBookingDirection.OUTBOUND) }

    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val bookingWindow = remember(today) { transportBookingWindow(today) }
    val firstBookableDate = remember(bookingWindow, today) {
        bookingWindow.firstOrNull { isTransportBookingDateAllowed(it, today) }
            ?: bookingWindow.firstOrNull()
            ?: today
    }
    val lastBookableDate = remember(bookingWindow, today) {
        bookingWindow.lastOrNull() ?: today
    }

    val bookedDescription = stringResource(Res.string.ui_transport_ride_booked)
    val fullDescription = stringResource(Res.string.ui_transport_calendar_full)
    val inactiveDescription = stringResource(Res.string.ui_transport_calendar_inactive)

    val calendarDaysByIso = remember(uiState.calendar, uiState.selectedRouteCode) {
        val activeCalendar = uiState.calendar?.takeIf {
            it.route.code.equals(uiState.selectedRouteCode, ignoreCase = true)
        }
        activeCalendar?.days?.associateBy { it.date }.orEmpty()
    }

    val dateFilter = remember(
        today,
        firstBookableDate,
        lastBookableDate,
        uiState.selectedRouteCode,
        selectedDirection,
        uiState.bookedRequests,
        calendarDaysByIso,
        bookedDescription,
        fullDescription,
        inactiveDescription,
    ) {
        LiquidDatePickerFilter.range(
            minDate = firstBookableDate,
            maxDate = lastBookableDate,
            isSelectable = { date ->
                isTransportBookingDateAllowed(date, today) &&
                    !isTransportDateBooked(
                        date,
                        uiState.selectedRouteCode,
                        selectedDirection,
                        uiState.bookedRequests,
                    )
            },
            isMarked = { date ->
                isTransportDateBooked(
                    date,
                    uiState.selectedRouteCode,
                    selectedDirection,
                    uiState.bookedRequests,
                )
            },
            stateDescription = { date ->
                if (
                    isTransportDateBooked(
                        date,
                        uiState.selectedRouteCode,
                        selectedDirection,
                        uiState.bookedRequests,
                    )
                ) {
                    bookedDescription
                } else {
                    val calDay = calendarDaysByIso[date.toString()]
                    when {
                        calDay == null -> null
                        !calDay.active -> inactiveDescription
                        selectedDirection == TripBookingDirection.OUTBOUND && calDay.outward.isFull -> fullDescription
                        selectedDirection == TripBookingDirection.RETURN && calDay.returnTrip.isFull -> fullDescription
                        selectedDirection == TripBookingDirection.ROUND_TRIP &&
                            (calDay.outward.isFull || calDay.returnTrip.isFull) -> fullDescription
                        else -> null
                    }
                }
            },
        )
    }

    val datePickerState = rememberLiquidDatePickerState(
        initialDate = firstBookableDate,
        selectionMode = LiquidDateSelectionMode.Multiple,
        filter = dateFilter,
    )
    val availableSelectedDates = datePickerState.selectedDates
    val sortedSelectedDates = remember(availableSelectedDates) { availableSelectedDates.sorted() }

    val defaultDatePickerLabels = LiquidDatePickerLabels.Default
    val monthsFullRaw = stringResource(Res.string.ui_calendar_months_full)
    val monthsShortRaw = stringResource(Res.string.ui_calendar_months_short)
    val weekdaysShortRaw = stringResource(Res.string.ui_calendar_weekdays_short)
    val weekdaysInitialRaw = stringResource(Res.string.ui_calendar_weekdays_initial)
    val clearLabel = stringResource(Res.string.ui_transport_clear_selection)
    val emptySelectionLabel = stringResource(Res.string.ui_transport_no_date_selected)
    val todayLabel = stringResource(Res.string.ui_calendar_today)
    val selectedDatesCountPattern = stringResource(Res.string.ui_calendar_selected_dates_count, 0)
    val prevMonthLabel = stringResource(Res.string.ui_calendar_prev_month)
    val nextMonthLabel = stringResource(Res.string.ui_calendar_next_month)
    val datePickerLabels = remember(
        defaultDatePickerLabels,
        monthsFullRaw,
        monthsShortRaw,
        weekdaysShortRaw,
        weekdaysInitialRaw,
        clearLabel,
        emptySelectionLabel,
        todayLabel,
        selectedDatesCountPattern,
        prevMonthLabel,
        nextMonthLabel,
    ) {
        val parsedMonthsFull = monthsFullRaw.split(',').map(String::trim).filter(String::isNotEmpty)
        val parsedMonthsShort = monthsShortRaw.split(',').map(String::trim).filter(String::isNotEmpty)
        val parsedWeekdaysShort = weekdaysShortRaw.split(',').map(String::trim).filter(String::isNotEmpty)
        val parsedWeekdaysInitial = weekdaysInitialRaw.split(',').map(String::trim).filter(String::isNotEmpty)
        defaultDatePickerLabels.copy(
            monthNames = if (parsedMonthsFull.size == 12) parsedMonthsFull else defaultDatePickerLabels.monthNames,
            shortMonthNames = if (parsedMonthsShort.size == 12) parsedMonthsShort else defaultDatePickerLabels.shortMonthNames,
            shortWeekdayNames = if (parsedWeekdaysShort.size == 7) parsedWeekdaysShort else defaultDatePickerLabels.shortWeekdayNames,
            weekdayInitials = if (parsedWeekdaysInitial.size == 7) parsedWeekdaysInitial else defaultDatePickerLabels.weekdayInitials,
            emptySelection = emptySelectionLabel,
            todayAction = todayLabel,
            clearAction = clearLabel,
            selectedCountFormat = { count -> selectedDatesCountPattern.replace("0", count.toString()) },
            previousMonthDescription = prevMonthLabel,
            nextMonthDescription = nextMonthLabel,
        )
    }
    val monthNamesShort = datePickerLabels.shortMonthNames

    val outboundShort = stringResource(Res.string.ui_transport_outbound_short)
    val returnShort = stringResource(Res.string.ui_transport_return_short)
    val roundTripShort = stringResource(Res.string.ui_transport_round_trip_short)
    val directionSegments = remember(outboundShort, returnShort, roundTripShort) {
        listOf(
            LiquidSegment(label = outboundShort, icon = LiquidIcons.ArrowForward),
            LiquidSegment(label = returnShort, icon = LiquidIcons.ArrowBack),
            LiquidSegment(label = roundTripShort, icon = LiquidIcons.Refresh),
        )
    }
    val selectedDirectionIndex = when (selectedDirection) {
        TripBookingDirection.OUTBOUND -> 0
        TripBookingDirection.RETURN -> 1
        TripBookingDirection.ROUND_TRIP -> 2
    }

    val routeSeatAlerts = remember(uiState.seatAlerts, uiState.selectedRouteCode) {
        if (uiState.selectedRouteCode.isBlank()) {
            emptyList()
        } else {
            uiState.seatAlerts.filter {
                it.routeCode.equals(uiState.selectedRouteCode, ignoreCase = true)
            }
        }
    }

    val allSelectedUnavailable = remember(sortedSelectedDates, selectedDirection, calendarDaysByIso) {
        if (sortedSelectedDates.isEmpty() || calendarDaysByIso.isEmpty()) {
            false
        } else {
            sortedSelectedDates.all { date ->
                val day = calendarDaysByIso[date.toString()] ?: return@all false
                if (!day.active) return@all true
                when (selectedDirection) {
                    TripBookingDirection.OUTBOUND -> day.outward.isFull
                    TripBookingDirection.RETURN -> day.returnTrip.isFull
                    TripBookingDirection.ROUND_TRIP -> day.outward.isFull && day.returnTrip.isFull
                }
            }
        }
    }

    val totalRides = sortedSelectedDates.size * (if (selectedDirection == TripBookingDirection.ROUND_TRIP) 2 else 1)
    val buttonText = when {
        allSelectedUnavailable -> stringResource(Res.string.ui_transport_calendar_full)
        selectedDirection == TripBookingDirection.ROUND_TRIP && sortedSelectedDates.size > 1 ->
            stringResource(Res.string.ui_transport_confirm_rides_roundtrip, totalRides)
        selectedDirection == TripBookingDirection.ROUND_TRIP ->
            stringResource(Res.string.ui_transport_confirm_two_rides_roundtrip)
        totalRides > 1 ->
            stringResource(Res.string.ui_transport_confirm_rides, totalRides)
        selectedDirection == TripBookingDirection.RETURN ->
            stringResource(Res.string.ui_transport_confirm_return_ride)
        else ->
            stringResource(Res.string.ui_transport_confirm_outbound_ride)
    }

    UniScreenColumn {
        // 1. Tratta & Direzione in un unico blocco compatto
        UniAnimatedEntrance(order = 0) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidSelect(
                    items = uiState.routes,
                    selectedItem = uiState.selectedRoute.takeIf(String::isNotBlank),
                    onItemSelected = onRouteSelected,
                    label = stringResource(Res.string.ui_trip_route),
                    leadingIcon = LiquidIcons.ArrowForward,
                    modifier = Modifier.fillMaxWidth(),
                )

                LiquidSegmentedControl(
                    segments = directionSegments,
                    selectedIndex = selectedDirectionIndex,
                    onSegmentSelected = { index ->
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        selectedDirection = when (index) {
                            0 -> TripBookingDirection.OUTBOUND
                            1 -> TripBookingDirection.RETURN
                            else -> TripBookingDirection.ROUND_TRIP
                        }
                    },
                    size = LiquidSegmentedControlSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 2. Calendario date prenotabili (aperto direttamente sul primo mese utile)
        UniAnimatedEntrance(order = 1) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(Res.string.ui_transport_dates_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            letterSpacing = (-0.2).sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                    if (uiState.isLoadingCalendar) {
                        LiquidLoading(size = LiquidLoadingSize.Small)
                    }
                }

                LiquidDatePicker(
                    state = datePickerState,
                    labels = datePickerLabels,
                    allowYearSelection = false,
                    showTodayAction = false,
                    showClearAction = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                AnimatedVisibility(
                    visible = sortedSelectedDates.isEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Text(
                        text = stringResource(Res.string.ui_transport_booking_date_policy),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }

        // 3. Avvisi "posto liberato" attivi sulla tratta (quando nessuna data è selezionata)
        AnimatedVisibility(
            visible = sortedSelectedDates.isEmpty() && routeSeatAlerts.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            TransportActiveSeatAlertsCard(
                alerts = routeSeatAlerts,
                togglingSeatAlertKey = uiState.togglingSeatAlertKey,
                monthNamesShort = monthNamesShort,
                onToggleSeatAlert = onToggleSeatAlert,
            )
        }

        // 4. Card unificata: tratta, disponibilità posti per data e toggle "Avvisami"
        AnimatedVisibility(
            visible = uiState.selectedRoute.isNotBlank() && sortedSelectedDates.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            TransportBookingSelectionCard(
                selectedRoute = uiState.selectedRoute,
                routeCode = uiState.selectedRouteCode,
                selectedDates = sortedSelectedDates,
                selectedDirection = selectedDirection,
                calendarDaysByIso = calendarDaysByIso,
                isLoadingCalendar = uiState.isLoadingCalendar,
                seatAlerts = uiState.seatAlerts,
                togglingSeatAlertKey = uiState.togglingSeatAlertKey,
                monthNamesShort = monthNamesShort,
                onToggleSeatAlert = onToggleSeatAlert,
            )
        }

        // 5. Azione principale di conferma
        LiquidButton(
            text = buttonText,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                onBook(sortedSelectedDates, selectedDirection)
            },
            enabled = sortedSelectedDates.isNotEmpty() && uiState.selectedRoute.isNotBlank() && !allSelectedUnavailable,
            isLoading = uiState.isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
            variant = LiquidButtonVariant.Primary,
            size = LiquidButtonSize.Medium,
        )
    }
}
