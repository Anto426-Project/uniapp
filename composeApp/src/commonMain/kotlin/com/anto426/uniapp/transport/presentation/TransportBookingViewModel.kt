package com.anto426.uniapp.transport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.contract.TRANSPORT_BOOKING_DAYS_AHEAD as CONTRACT_TRANSPORT_BOOKING_DAYS_AHEAD
import com.anto426.uniapp.data.contract.TransportRouteOption
import com.anto426.uniapp.data.contract.TransportRouteStops
import com.anto426.uniapp.data.contract.TripBookingDirection
import com.anto426.uniapp.data.contract.TripBookingOutcome
import com.anto426.uniapp.data.contract.TripBookingRequest
import com.anto426.uniapp.data.contract.isTransportBookingDateAllowed as contractIsTransportBookingDateAllowed
import com.anto426.uniapp.data.contract.isTransportDateBooked as contractIsTransportDateBooked
import com.anto426.uniapp.data.contract.resolveTransportRouteStops
import com.anto426.uniapp.data.contract.transportBookingRequests as contractTransportBookingRequests
import com.anto426.uniapp.data.contract.transportBookingWindow as contractTransportBookingWindow
import com.anto426.uniapp.data.observeIn
import com.anto426.uniapp.data.transportContract
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.feedback.runtime.warning
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefresh
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import com.anto426.unisdk.model.TransportCalendar
import com.anto426.unisdk.model.TransportDirection
import com.anto426.unisdk.model.TransportSeatAlert
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import uniapp.composeapp.generated.resources.*

data class TransportBookingUiState(
    val routes: List<String> = emptyList(),
    val selectedRoute: String = "",
    val selectedRouteCode: String = "",
    val bookedRequests: Set<TripBookingRequest> = emptySet(),
    val calendar: TransportCalendar? = null,
    val isLoadingCalendar: Boolean = false,
    val seatAlerts: List<TransportSeatAlert> = emptyList(),
    val togglingSeatAlertKey: String? = null,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
    val isSubmitting: Boolean = false,
    val bookedSuccessfully: Boolean = false,
)

class TransportBookingViewModel(
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(TransportBookingUiState())
    val uiState: StateFlow<TransportBookingUiState> = mutableUiState.asStateFlow()
    private var routesByLabel: Map<String, TransportRouteOption> = emptyMap()
    private val confirmedBookings = mutableSetOf<TripBookingRequest>()
    private var calendarJob: Job? = null
    private var loadedCalendarRouteCode: String? = null
    private var seatAlertsLoaded = false

    private val repository = dataSource.asUniRepository(viewModelScope)
    private val sharedData = repository.engine
    private val dataRequests = listOf(UniDatasets.Transport)
    private val dataObservation = sharedData.observeIn(viewModelScope, dataRequests, subscriptions = mutableUiState.subscriptionCount) { snapshot ->
        mutableUiState.update { it.copy(loadState = it.loadState.onRefresh(), errorMessage = null) }
        try {
            val transport = snapshot.transportContract(requireTransport = true)
            val routes = transport.routes
            routesByLabel = routes.associateBy(TransportRouteOption::label)
            val selectedRoute = mutableUiState.value.selectedRoute.takeIf { it in routesByLabel }
                ?: routes.firstOrNull()?.label.orEmpty()
            val routeCode = routesByLabel[selectedRoute]?.code.orEmpty()
            mutableUiState.update {
                it.copy(
                    routes = routes.map(TransportRouteOption::label),
                    selectedRoute = selectedRoute,
                    selectedRouteCode = routeCode,
                    bookedRequests = transport.bookedRequests + confirmedBookings,
                    loadState = if (routes.isEmpty()) FeatureLoadState.Empty else FeatureLoadState.Content,
                )
            }
            if (routeCode.isNotBlank() && loadedCalendarRouteCode != routeCode) {
                loadCalendarForRoute(routeCode)
            }
            if (!seatAlertsLoaded && routes.isNotEmpty()) {
                loadSeatAlertsSilently()
            }
            snapshot.throwIfFailed()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableUiState.update {
                it.copy(
                    loadState = it.loadState.onRefreshFailure(),
                    errorMessage = error.userMessage { readAppString(Res.string.msg_impossibile_caricare_le_linee) },
                )
            }
        }
    }

    fun refresh(force: Boolean = false) {
        repository.transport.refresh(force)
        val routeCode = mutableUiState.value.selectedRouteCode
        if (routeCode.isNotBlank()) {
            loadCalendarForRoute(routeCode, force = true)
        }
    }

    fun selectRoute(route: String) {
        if (route !in mutableUiState.value.routes) return
        val routeCode = routesByLabel[route]?.code.orEmpty()
        mutableUiState.update {
            it.copy(
                selectedRoute = route,
                selectedRouteCode = routeCode,
                calendar = it.calendar?.takeIf { cal -> cal.route.code.equals(routeCode, ignoreCase = true) },
            )
        }
        if (routeCode.isNotBlank()) {
            loadCalendarForRoute(routeCode)
        }
    }

    fun toggleSeatAlert(date: LocalDate, direction: TransportDirection, active: Boolean) {
        val routeCode = mutableUiState.value.selectedRouteCode.trim()
        if (routeCode.isBlank()) return
        val alertKey = seatAlertKey(routeCode, date.toString(), direction)
        if (mutableUiState.value.togglingSeatAlertKey == alertKey) return
        mutableUiState.update { it.copy(togglingSeatAlertKey = alertKey) }
        viewModelScope.launch {
            try {
                val alerts = repository.transport.setSeatAlert(routeCode, date, direction, active)
                mutableUiState.update { it.copy(seatAlerts = alerts, togglingSeatAlertKey = null) }
                toastSink.success(
                    readAppString(
                        if (active) Res.string.ui_transport_seat_alert_enabled else Res.string.ui_transport_seat_alert_disabled,
                    ),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mutableUiState.update { it.copy(togglingSeatAlertKey = null) }
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            }
        }
    }

    fun book(date: LocalDate, direction: TripBookingDirection = TripBookingDirection.OUTBOUND) {
        book(listOf(date), direction)
    }

    fun book(dates: List<LocalDate>, direction: TripBookingDirection = TripBookingDirection.OUTBOUND) {
        val route = routesByLabel[mutableUiState.value.selectedRoute] ?: return
        if (dates.isEmpty() || mutableUiState.value.isSubmitting) return
        val bookingToday = today()
        if (dates.any { !isTransportBookingDateAllowed(it, bookingToday) }) {
            viewModelScope.launch {
                toastSink.warning(readAppString(Res.string.ui_transport_booking_date_policy))
            }
            return
        }
        val requests = transportBookingRequests(route.code, dates, direction)
        if (dates.any { isTransportDateBooked(it, route.code, direction, mutableUiState.value.bookedRequests) }) {
            viewModelScope.launch {
                toastSink.warning(readAppString(Res.string.msg_corse_gia_prenotate_per_le_date_selezionate))
            }
            return
        }
        mutableUiState.update { it.copy(isSubmitting = true) }
        viewModelScope.launch {
            try {
                var completed = 0
                var existing = 0
                var failed = 0
                var firstFailure: Throwable? = null
                for (request in requests) {
                    try {
                        when (repository.transport.bookTransport(request)) {
                            TripBookingOutcome.COMPLETED -> completed++
                            TripBookingOutcome.ALREADY_EXISTS -> existing++
                        }
                        confirmedBookings += request.copy(routeCode = request.routeCode.trim().uppercase())
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Throwable) {
                        failed++
                        if (firstFailure == null) firstFailure = error
                    }
                }
                mutableUiState.update {
                    it.copy(
                        isSubmitting = false,
                        bookedSuccessfully = completed > 0 && failed == 0,
                        bookedRequests = it.bookedRequests + confirmedBookings,
                    )
                }
                when {
                    failed > 0 && completed > 0 -> toastSink.warning(
                        readAppString(Res.string.ui_transport_booking_partial, completed, requests.size, existing, failed),
                    )
                    failed > 0 -> toastSink.error(
                        firstFailure?.userMessage { readAppString(Res.string.msg_prenotazione_non_riuscita) }
                            ?: readAppString(Res.string.msg_prenotazione_non_riuscita),
                    )
                    completed > 0 -> toastSink.success(
                        readAppString(Res.string.ui_transport_booking_completed, completed),
                    )
                    else -> toastSink.warning(readAppString(Res.string.msg_corse_gia_prenotate_per_le_date_selezionate))
                }
                if (completed > 0 || existing > 0) {
                    repository.transport.refresh(force = true)
                    loadCalendarForRoute(route.code, force = true)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val message = error.userMessage { readAppString(Res.string.msg_prenotazione_non_riuscita) }
                mutableUiState.update { it.copy(isSubmitting = false) }
                toastSink.error(message)
            }
        }
    }

    private fun loadCalendarForRoute(routeCode: String, force: Boolean = false) {
        val cleaned = routeCode.trim()
        if (cleaned.isBlank()) return
        if (!force && loadedCalendarRouteCode == cleaned && mutableUiState.value.calendar?.route?.code.equals(cleaned, ignoreCase = true)) {
            return
        }
        calendarJob?.cancel()
        loadedCalendarRouteCode = cleaned
        mutableUiState.update { it.copy(isLoadingCalendar = true) }
        calendarJob = viewModelScope.launch {
            try {
                val calendar = repository.transport.loadCalendar(cleaned)
                mutableUiState.update { current ->
                    if (current.selectedRouteCode.equals(cleaned, ignoreCase = true)) {
                        current.copy(calendar = calendar, isLoadingCalendar = false)
                    } else {
                        current.copy(isLoadingCalendar = false)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                mutableUiState.update { it.copy(isLoadingCalendar = false) }
            }
        }
    }

    private fun loadSeatAlertsSilently() {
        seatAlertsLoaded = true
        viewModelScope.launch {
            try {
                val state = repository.transport.loadNotifications()
                mutableUiState.update { it.copy(seatAlerts = state.seatAlerts) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                // Silent best-effort sync for seat alerts
            }
        }
    }
}

internal fun seatAlertKey(routeCode: String, dateIso: String, direction: TransportDirection): String =
    "${routeCode.trim().uppercase()}|$dateIso|${direction.name}"

internal const val TRANSPORT_BOOKING_DAYS_AHEAD = CONTRACT_TRANSPORT_BOOKING_DAYS_AHEAD

internal fun transportBookingWindow(today: LocalDate): List<LocalDate> =
    contractTransportBookingWindow(today)

internal fun isTransportBookingDateAllowed(date: LocalDate, today: LocalDate): Boolean =
    contractIsTransportBookingDateAllowed(date, today)

internal fun isTransportDateBooked(
    date: LocalDate,
    routeCode: String,
    direction: TripBookingDirection,
    bookedRequests: Set<TripBookingRequest>,
): Boolean = contractIsTransportDateBooked(date, routeCode, direction, bookedRequests)

internal fun transportBookingRequests(
    routeCode: String,
    dates: List<LocalDate>,
    direction: TripBookingDirection,
): List<TripBookingRequest> = contractTransportBookingRequests(routeCode, dates, direction)

internal fun transportRouteStopsFor(
    routeLabel: String,
    direction: TripBookingDirection,
): TransportRouteStops = resolveTransportRouteStops(routeLabel, direction)
