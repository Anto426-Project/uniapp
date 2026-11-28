package com.anto426.uniapp.transport.presentation

import com.anto426.uniapp.codes.CodeFormat
import com.anto426.uniapp.codes.DecodedCode
import com.anto426.uniapp.data.FakeUniAppDataSource
import com.anto426.unisdk.model.TransportBooking
import com.anto426.unisdk.model.TransportData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReservationTicketTest : com.anto426.uniapp.testing.ResourceTest() {
    private val booking = TransportBooking(
        id = "101",
        number = "TKT-00101",
        routeCode = "CB_IS",
        date = "13/09/2026",
        direction = "Andata",
        isReturn = false,
        ticketUrl = "TKT-00101",
    )

    private fun source() = object : FakeUniAppDataSource() {
        override suspend fun loadTransportData(forceRefresh: Boolean) =
            TransportData("Campobasso - Isernia", bookings = listOf(booking), totalCount = 1)
    }

    @Test
    fun reservationDetailBuildsCode128TicketDirectlyFromBookingNumber() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val model = ReservationDetailViewModel(booking.id, source())
            advanceUntilIdle()
            assertEquals(DecodedCode("TKT-00101", CodeFormat.Code128), model.uiState.value.ticketCode)
            assertEquals("TKT-00101", model.uiState.value.reservation?.ticketNumber)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deletionClearsTicketCodeAndMarksReservationDeleted() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val model = ReservationDetailViewModel(booking.id, source())
            advanceUntilIdle()
            model.delete()
            advanceUntilIdle()
            assertTrue(model.uiState.value.deleted)
            assertNull(model.uiState.value.ticketCode)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
