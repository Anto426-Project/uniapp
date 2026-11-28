package com.anto426.uniapp.services.presentation

import com.anto426.uniapp.data.FakeUniAppDataSource
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.settings.presentation.PushNotificationsViewModel
import com.anto426.uniapp.testing.ResourceTest
import com.anto426.uniapp.transport.presentation.TransportBookingViewModel
import com.anto426.uniapp.transport.presentation.TransportViewModel
import com.anto426.unisdk.model.PagoPaInfo
import com.anto426.unisdk.model.TaxDetail
import com.anto426.unisdk.model.TransportApplication
import com.anto426.unisdk.model.TransportApplicationStatus
import com.anto426.unisdk.model.TransportCalendar
import com.anto426.unisdk.model.TransportCalendarDay
import com.anto426.unisdk.model.TransportCalendarTripSeats
import com.anto426.unisdk.model.TransportData
import com.anto426.unisdk.model.TransportNotice
import com.anto426.unisdk.model.TransportNotificationPreferences
import com.anto426.unisdk.model.TransportNotificationsState
import com.anto426.unisdk.model.TransportRoute
import com.anto426.unisdk.model.TransportSubscriptionRoute
import com.anto426.unisdk.model.UniversityDocument
import com.anto426.unisdk.model.UniversityDocumentPage
import com.anto426.unisdk.model.UniversityDocumentSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class UniMol4FeaturesViewModelTest : ResourceTest() {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun taxDetailViewModelLoadsPagoPaDetailAndReceiptUrl() = runTest(dispatcher) {
        val fake = object : FakeUniAppDataSource() {
            override suspend fun loadTaxDetail(invoiceId: String, forceRefresh: Boolean) = TaxDetail(
                invoiceId = invoiceId,
                description = "Prima rata",
                amount = "EUR 156.00",
                paid = false,
                receiptAvailable = true,
                pagoPa = PagoPaInfo(
                    noticeCode = "301000000001234567",
                    creditorTaxCode = "92008370709",
                    qrCode = "PAGOPA|002|301000000001234567|92008370709|15600",
                ),
            )

            override suspend fun loadTaxReceiptUrl(invoiceId: String, language: String) =
                "https://app.unimol.it/api/v1/tasse/quietanza/$invoiceId.pdf"
        }

        val vm = TaxDetailViewModel("INV-1", fake)
        val state = vm.uiState.first { it.loadState == FeatureLoadState.Content }
        assertEquals("INV-1", state.detail?.invoiceId)
        assertEquals("301000000001234567", state.detail?.pagoPa?.noticeCode)

        var openedUrl: String? = null
        vm.openReceipt { openedUrl = it }
        advanceUntilIdle()
        assertEquals("https://app.unimol.it/api/v1/tasse/quietanza/INV-1.pdf", openedUrl)
    }

    @Test
    fun documentsViewModelSearchesSortsAndPaginates() = runTest(dispatcher) {
        var lastSort: UniversityDocumentSort? = null
        val fake = object : FakeUniAppDataSource() {
            override suspend fun searchUniversityDocuments(
                query: String,
                offset: Int,
                limit: Int,
                sort: UniversityDocumentSort,
            ): UniversityDocumentPage {
                lastSort = sort
                val item = UniversityDocument(
                    id = "doc-$offset",
                    title = "Regolamento $offset",
                    url = "https://www3.unimol.it/doc-$offset.pdf",
                )
                return UniversityDocumentPage(items = listOf(item), total = 2, offset = offset, limit = limit)
            }
        }

        val vm = DocumentsViewModel(fake)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.items.size)
        assertTrue(vm.uiState.value.hasMore)
        assertEquals(UniversityDocumentSort.DATE, lastSort)

        vm.loadMore()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.items.size)
        assertEquals(false, vm.uiState.value.hasMore)
        assertEquals(UniversityDocumentSort.DATE, lastSort)
    }

    @Test
    fun transportViewModelLoadsAllNewSectionsAndNotifications() = runTest(dispatcher) {
        var savedPrefs: TransportNotificationPreferences? = null
        val fake = object : FakeUniAppDataSource() {
            override suspend fun loadTransportData(forceRefresh: Boolean) = TransportData(
                routeLabel = "CB-PE",
                availableRoutes = listOf(TransportRoute("R1", "Campobasso - Pesche")),
                bookings = emptyList(),
                totalCount = 0,
                subscriptions = listOf(TransportSubscriptionRoute("sub-1", "Campobasso", "Pesche")),
                currentApplication = TransportApplication("DOM-1", "10/09/2026", TransportApplicationStatus.ACCEPTED, "Accettata"),
                canSubmitApplication = true,
                notices = listOf(TransportNotice("Avviso orari", "18/11/2026", "https://www3.unimol.it/avviso")),
            )

            override suspend fun loadTransportCalendar(routeCode: String) = TransportCalendar(
                route = TransportRoute(routeCode, "Navetta"),
                days = listOf(
                    TransportCalendarDay(
                        date = "2026-11-30",
                        active = true,
                        outward = TransportCalendarTripSeats(availableSeats = 12),
                        returnTrip = TransportCalendarTripSeats(availableSeats = 8),
                    ),
                ),
            )

            override suspend fun loadTransportNotifications() = TransportNotificationsState(
                preferences = TransportNotificationPreferences(enabled = true, seatAvailable = false),
            )

            override suspend fun saveTransportNotificationPreferences(preferences: TransportNotificationPreferences): TransportNotificationPreferences {
                savedPrefs = preferences
                return preferences
            }
        }

        val vm = TransportViewModel(fake)
        val state = vm.uiState.first { it.loadState == FeatureLoadState.Content }
        assertEquals(1, state.subscriptions.size)
        assertEquals("DOM-1", state.currentApplication?.number)
        assertEquals(1, state.notices.size)

        val bookingVm = TransportBookingViewModel(fake)
        bookingVm.uiState.first { it.loadState == FeatureLoadState.Content }
        advanceUntilIdle()
        assertNotNull(bookingVm.uiState.value.calendar)
        assertEquals(12, bookingVm.uiState.value.calendar?.days?.first()?.outward?.availableSeats)

        val pushVm = PushNotificationsViewModel(fake)
        advanceUntilIdle()
        assertEquals(true, pushVm.uiState.value.preferences?.enabled)

        val updated = TransportNotificationPreferences(enabled = true, seatAvailable = true)
        pushVm.updateTransportPreferences(updated)
        advanceUntilIdle()
        assertEquals(updated, savedPrefs)
    }
}
