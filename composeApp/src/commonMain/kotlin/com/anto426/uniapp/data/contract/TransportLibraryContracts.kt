package com.anto426.uniapp.data.contract

import androidx.compose.runtime.Immutable
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
// ============================================================================
// 8. Transport Sub-Contract
// ============================================================================

const val TRANSPORT_BOOKING_DAYS_AHEAD = 15

@Immutable
data class UniTransportContract(
    val reservations: List<TransportReservation> = emptyList(),
    val days: List<TransportDayGroup> = emptyList(),
    val routes: List<TransportRouteOption> = emptyList(),
    val bookedRequests: Set<TripBookingRequest> = emptySet(),
    val totalCount: Int = 0,
    val subscriptions: List<com.anto426.unisdk.model.TransportSubscriptionRoute> = emptyList(),
    val currentApplication: com.anto426.unisdk.model.TransportApplication? = null,
    val applicationHistory: List<com.anto426.unisdk.model.TransportApplication> = emptyList(),
    val canSubmitApplication: Boolean = false,
    val notices: List<com.anto426.unisdk.model.TransportNotice> = emptyList(),
)

data class TransportDayGroup(
    val date: String,
    val reservations: List<TransportReservation>,
    val directionSummary: String,
)

enum class TripDirection { ANDATA, RITORNO }

enum class TripBookingDirection { OUTBOUND, RETURN, ROUND_TRIP }

enum class TripBookingOutcome { COMPLETED, ALREADY_EXISTS }

data class TripBookingRequest(
    val routeCode: String,
    val date: LocalDate,
    val direction: TripBookingDirection = TripBookingDirection.OUTBOUND,
)

data class TransportRouteStops(
    val label: String,
    val departureStop: String,
    val arrivalStop: String,
)

data class TransportRouteOption(
    val code: String,
    val label: String,
    val outboundStops: TransportRouteStops,
    val returnStops: TransportRouteStops,
)

data class TransportReservation(
    val id: String,
    val route: String,
    val date: String,
    val time: String,
    val direction: TripDirection = TripDirection.ANDATA,
    val qrCodeData: String = "",
    val departureStop: String = "",
    val arrivalStop: String = "",
    val busNumber: String = "",
    val ticketUrl: String = "",
    val ticketNumber: String = "",
    val cancellable: Boolean = true,
)

fun transportBookingWindow(today: LocalDate): List<LocalDate> =
    (1..TRANSPORT_BOOKING_DAYS_AHEAD).map { today.plus(it, DateTimeUnit.DAY) }

fun isTransportBookingDateAllowed(date: LocalDate, today: LocalDate): Boolean =
    date > today &&
        date <= today.plus(TRANSPORT_BOOKING_DAYS_AHEAD, DateTimeUnit.DAY) &&
        date.dayOfWeek.ordinal < 5

fun transportBookingRequests(
    routeCode: String,
    dates: List<LocalDate>,
    direction: TripBookingDirection,
): List<TripBookingRequest> = dates.distinct().sorted().flatMap { date ->
    val directions = if (direction == TripBookingDirection.ROUND_TRIP) {
        listOf(TripBookingDirection.OUTBOUND, TripBookingDirection.RETURN)
    } else {
        listOf(direction)
    }
    directions.map { trip -> TripBookingRequest(routeCode, date, trip) }
}

fun isTransportDateBooked(
    date: LocalDate,
    routeCode: String,
    direction: TripBookingDirection,
    bookedRequests: Set<TripBookingRequest>,
): Boolean = routeCode.isNotBlank() &&
    transportBookingRequests(routeCode.trim().uppercase(), listOf(date), direction)
        .any(bookedRequests::contains)

// ============================================================================
// 9. Library Sub-Contract
// ============================================================================

data class LibraryCatalogBook(
    val id: String,
    val title: String,
    val subtitle: String,
    val metadata: String = "",
    val branches: List<String> = emptyList(),
)

data class LibraryCatalogPage(
    val query: String,
    val books: List<LibraryCatalogBook>,
    val page: Int,
    val total: Int,
) {
    val hasNextPage: Boolean get() = page * PAGE_SIZE < total

    companion object {
        const val PAGE_SIZE = 10
    }
}

data class LibraryBookCopyAction(
    val actionId: String,
    val label: String,
    val libraryCode: String,
    val branchName: String,
    val movementType: String,
) {
    val libraryDisplayName: String get() = branchName
}

data class LibraryBookDetail(
    val id: String,
    val title: String,
    val author: String? = null,
    val year: String? = null,
    val hasAvailableDocument: Boolean = false,
    val branches: List<String> = emptyList(),
    val inventory: String? = null,
    val shelfmark: String? = null,
    val notes: String? = null,
    val description: String = "",
    val actions: List<LibraryBookCopyAction> = emptyList(),
) {
    val isAvailable: Boolean get() = hasAvailableDocument || actions.isNotEmpty()
}

data class LibraryBookLoanDraft(
    val draftId: String,
    val description: String,
)

data class LibraryLoanSubmissionResult(
    val description: String,
    val requiresVerification: Boolean = true,
)

data class LibraryMovementItem(
    val id: String? = null,
    val title: String,
    val detail: String,
    val branchName: String? = null,
    val dueDateLabel: String? = null,
    val canCancel: Boolean = false,
    val canRenew: Boolean = false,
    val actionToken: String? = null,
)

data class LibraryBookingOption(
    val id: String,
    val label: String,
)

data class LibrarySpaceBooking(
    val id: String? = null,
    val title: String,
    val description: String,
    val dateLabel: String? = null,
    val timeLabel: String? = null,
    val canCancel: Boolean = false,
    val bookingToken: String? = null,
)

data class LibraryBookingOverview(
    val contextId: String,
    val types: List<LibraryBookingOption>,
    val bookings: List<LibrarySpaceBooking>,
)

data class LibrarySpaceSelection(
    val owners: List<LibraryBookingOption>,
    val resources: List<LibraryBookingOption>,
)

data class LibrarySpaceSlot(
    val slotId: String,
    val label: String,
    val timeLabel: String,
    val description: String,
    val dateLabel: String? = null,
    val seatsLabel: String? = null,
    val requiresDeviceAddress: Boolean = false,
)

data class LibrarySpaceCalendar(
    val calendarId: String,
    val resourceId: String,
    val page: Int = 1,
    val description: String = "",
    val slots: List<LibrarySpaceSlot> = emptyList(),
)

data class LibrarySpaceBookingOutcome(
    val confirmed: Boolean,
    val serverCode: Int,
)

