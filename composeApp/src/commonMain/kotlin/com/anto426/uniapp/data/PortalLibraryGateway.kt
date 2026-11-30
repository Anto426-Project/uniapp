package com.anto426.uniapp.data

import com.anto426.uniapp.data.contract.LibraryBookCopyAction
import com.anto426.uniapp.data.contract.LibraryBookDetail
import com.anto426.uniapp.data.contract.LibraryBookLoanDraft
import com.anto426.uniapp.data.contract.LibraryBookingOption
import com.anto426.uniapp.data.contract.LibraryBookingOverview
import com.anto426.uniapp.data.contract.LibraryCatalogPage
import com.anto426.uniapp.data.contract.LibraryLoanSubmissionResult
import com.anto426.uniapp.data.contract.LibraryMovementItem
import com.anto426.uniapp.data.contract.LibrarySpaceBookingOutcome
import com.anto426.uniapp.data.contract.LibrarySpaceCalendar
import com.anto426.uniapp.data.contract.LibrarySpaceSelection
import com.anto426.uniapp.data.contract.LibraryTextParser
import com.anto426.unisdk.api.LibraryApi
import com.anto426.unisdk.errors.UniSdkErrorCode
import com.anto426.unisdk.errors.UniSdkException
import com.anto426.unisdk.model.LibraryBook
import com.anto426.unisdk.model.LibraryBookAction
import com.anto426.unisdk.model.LibraryBookMovement
import com.anto426.unisdk.model.LibraryBookRequestDraft
import com.anto426.unisdk.model.LibraryBookingContext
import com.anto426.unisdk.model.LibraryCalendar
import com.anto426.unisdk.model.LibraryResourceBooking
import com.anto426.unisdk.model.LibrarySlot
import com.anto426.unisdk.session.LibrarySession
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

/**
 * Sebina library operations and opaque session-bound handle vault extracted from [PortalUniGateway].
 */
internal class PortalLibraryGateway(
    private val sessions: UniSessionController,
    private val activeOwner: () -> Pair<String, String?>,
) {
    private data class OwnedLibraryHandle<T>(
        val session: LibrarySession,
        val value: T,
    )

    private val libraryHandleLock = Mutex()
    private var nextLibraryToken = 0L
    private val bookActions = mutableMapOf<String, OwnedLibraryHandle<LibraryBookAction>>()
    private val bookDrafts = mutableMapOf<String, OwnedLibraryHandle<LibraryBookRequestDraft>>()
    private val movements = mutableMapOf<String, OwnedLibraryHandle<LibraryBookMovement>>()
    private val bookingContexts = mutableMapOf<String, OwnedLibraryHandle<LibraryBookingContext>>()
    private val spaceBookings = mutableMapOf<String, OwnedLibraryHandle<LibraryResourceBooking>>()
    private val calendars = mutableMapOf<String, OwnedLibraryHandle<Pair<LibraryCalendar, Map<String, LibrarySlot>>>>()

    private fun issueLibraryToken(prefix: String): String {
        nextLibraryToken += 1
        return "$prefix#$nextLibraryToken"
    }

    private suspend fun <T> withAuthenticatedLibrary(
        retryOnExpiry: Boolean = true,
        block: suspend LibraryApi.(LibrarySession) -> T,
    ): T {
        val (accountId, profileId) = activeOwner()
        return sessions.withAuthenticatedLibrarySession(accountId, profileId, retryOnExpiry, block)
    }

    suspend fun searchLibraryBooks(query: String, page: Int): LibraryCatalogPage {
        val (accountId, profileId) = activeOwner()
        val authSession = sessions.currentAuthenticatedLibrarySessionOrNull(accountId, profileId)
        val sdkPage = if (authSession != null) {
            withAuthenticatedLibrary(retryOnExpiry = true) { session -> searchBooks(session, query, page) }
        } else {
            sessions.withLibraryGuestSession { session -> searchBooks(session, query, page) }
        }
        return LibraryCatalogPage(
            query = query,
            books = sdkPage.books.map { book ->
                LibraryTextParser.parseCatalogBook(book.id, book.title, book.description)
            },
            page = sdkPage.page,
            total = sdkPage.total,
        )
    }

    suspend fun loadLibraryBook(id: String): LibraryBookDetail {
        val (accountId, profileId) = activeOwner()
        val existingAuth = sessions.currentAuthenticatedLibrarySessionOrNull(accountId, profileId)
        var capturedSession: LibrarySession? = null
        val sdkBook: LibraryBook = if (existingAuth != null) {
            withAuthenticatedLibrary(retryOnExpiry = true) { session ->
                capturedSession = session
                loadBook(session, id)
            }
        } else {
            sessions.withLibraryGuestSession { session ->
                capturedSession = session
                loadBook(session, id)
            }
        }
        return mapAndRegisterBook(sdkBook, capturedSession!!)
    }

    suspend fun prepareLibraryBookRequest(bookId: String, actionId: String): LibraryBookLoanDraft {
        val existing = libraryHandleLock.withLock { bookActions[actionId]?.value }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        var createdDraft: LibraryBookRequestDraft? = null
        var draftSession: LibrarySession? = null
        withAuthenticatedLibrary(retryOnExpiry = true) { session ->
            val currentStored = libraryHandleLock.withLock { bookActions[actionId] }
            val actionForSession = if (currentStored != null && currentStored.session === session) {
                currentStored.value
            } else {
                val reloaded = loadBook(session, bookId)
                mapAndRegisterBook(reloaded, session)
                reloaded.actions.firstOrNull {
                    it.libraryCode == existing.libraryCode &&
                        it.movementType == existing.movementType &&
                        it.label == existing.label
                } ?: reloaded.actions.firstOrNull {
                    it.libraryCode == existing.libraryCode && it.movementType == existing.movementType
                } ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
            }
            createdDraft = prepareBookRequest(session, actionForSession)
            draftSession = session
        }
        val token = libraryHandleLock.withLock {
            val id = issueLibraryToken("draft")
            bookDrafts[id] = OwnedLibraryHandle(draftSession!!, createdDraft!!)
            id
        }
        return LibraryBookLoanDraft(draftId = token, description = createdDraft!!.description)
    }

    suspend fun confirmLibraryBookRequest(draftId: String): LibraryLoanSubmissionResult {
        val stored = libraryHandleLock.withLock { bookDrafts.remove(draftId) }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        val submission = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            confirmBookRequest(session, stored.value, note = "")
        }
        return LibraryLoanSubmissionResult(
            description = submission.description,
            requiresVerification = submission.requiresVerification,
        )
    }

    suspend fun loadLibraryMovements(): List<LibraryMovementItem> {
        var owningSession: LibrarySession? = null
        val list = withAuthenticatedLibrary(retryOnExpiry = true) { session ->
            owningSession = session
            loadBookMovements(session)
        }
        return libraryHandleLock.withLock {
            movements.clear()
            list.map { item ->
                val token = if (item.canCancel || item.canRenew) {
                    issueLibraryToken("mov").also { movements[it] = OwnedLibraryHandle(owningSession!!, item) }
                } else {
                    null
                }
                LibraryTextParser.parseMovement(
                    id = item.id,
                    rawDescription = item.description,
                    canCancel = item.canCancel,
                    canRenew = item.canRenew,
                    actionToken = token,
                )
            }
        }
    }

    suspend fun cancelLibraryMovement(movementToken: String) {
        val stored = libraryHandleLock.withLock { movements[movementToken] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            cancelBookRequest(session, stored.value)
        }
        libraryHandleLock.withLock { movements.remove(movementToken) }
    }

    suspend fun renewLibraryMovement(movementToken: String): String {
        val stored = libraryHandleLock.withLock { movements[movementToken] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        return withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            renewBookLoan(session, stored.value)
        }
    }

    suspend fun loadLibraryBookingOverview(): LibraryBookingOverview {
        var owningSession: LibrarySession? = null
        val ctx = withAuthenticatedLibrary(retryOnExpiry = true) { session ->
            owningSession = session
            loadBookingContext(session)
        }
        val contextId = libraryHandleLock.withLock {
            bookingContexts.clear()
            spaceBookings.clear()
            val id = issueLibraryToken("ctx")
            bookingContexts[id] = OwnedLibraryHandle(owningSession!!, ctx)
            id
        }
        val mappedBookings = libraryHandleLock.withLock {
            ctx.bookings.map { booking ->
                val token = if (booking.canCancel) {
                    issueLibraryToken("bkg").also { spaceBookings[it] = OwnedLibraryHandle(owningSession!!, booking) }
                } else {
                    null
                }
                LibraryTextParser.parseSpaceBooking(
                    id = booking.id,
                    rawDescription = booking.description,
                    canCancel = booking.canCancel,
                    bookingToken = token,
                )
            }
        }
        return LibraryBookingOverview(
            contextId = contextId,
            types = ctx.types.map { LibraryBookingOption(it.id, it.label) },
            bookings = mappedBookings,
        )
    }

    suspend fun loadLibraryResourceSelection(contextId: String, typeId: String): LibrarySpaceSelection {
        val stored = libraryHandleLock.withLock { bookingContexts[contextId] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
        val selection = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            loadResourceSelection(session, stored.value, typeId)
        }
        return LibrarySpaceSelection(
            owners = selection.owners.map { LibraryBookingOption(it.id, it.label) },
            resources = selection.resources.map { LibraryBookingOption(it.id, it.label) },
        )
    }

    suspend fun loadLibraryResourcesForOwner(ownerId: String): List<LibraryBookingOption> {
        val list = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            loadResourcesForOwner(session, ownerId)
        }
        return list.map { LibraryBookingOption(it.id, it.label) }
    }

    suspend fun loadLibraryCalendar(
        contextId: String,
        resourceId: String,
        fromDate: LocalDate?,
        toDate: LocalDate?,
    ): LibrarySpaceCalendar {
        val stored = libraryHandleLock.withLock { bookingContexts[contextId] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
        var owningSession: LibrarySession? = null
        val calendar = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            owningSession = session
            loadCalendar(session, stored.value, resourceId, fromDate, toDate)
        }
        return registerCalendar(owningSession!!, calendar, page = 1)
    }

    suspend fun loadLibraryCalendarPage(calendarId: String, page: Int): LibrarySpaceCalendar {
        val stored = libraryHandleLock.withLock { calendars[calendarId] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        var owningSession: LibrarySession? = null
        val nextCalendar = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            owningSession = session
            loadCalendarPage(session, stored.value.first, page)
        }
        return registerCalendar(owningSession!!, nextCalendar, page = page)
    }

    suspend fun bookLibrarySpace(
        calendarId: String,
        slotIds: List<String>,
        note: String,
        deviceAddresses: Map<String, String>,
    ): LibrarySpaceBookingOutcome {
        val stored = libraryHandleLock.withLock { calendars[calendarId] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        val (sdkCalendar, slotMap) = stored.value
        val sdkSlots = slotIds.map { id ->
            slotMap[id] ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        }
        val sdkDeviceMap = buildMap<LibrarySlot, String> {
            deviceAddresses.forEach { (slotId, addr) ->
                slotMap[slotId]?.let { put(it, addr) }
            }
        }
        val result = withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            bookResource(session, sdkCalendar, sdkSlots, note, sdkDeviceMap)
        }
        libraryHandleLock.withLock { calendars.remove(calendarId) }
        return LibrarySpaceBookingOutcome(confirmed = result.confirmed, serverCode = result.serverCode)
    }

    suspend fun cancelLibrarySpaceBooking(bookingToken: String) {
        val stored = libraryHandleLock.withLock { spaceBookings[bookingToken] }
            ?: throw UniSdkException(UniSdkErrorCode.LIBRARY_ACTION_INVALID)
        withAuthenticatedLibrary(retryOnExpiry = false) { session ->
            if (stored.session !== session) throw UniSdkException(UniSdkErrorCode.LIBRARY_SESSION_EXPIRED)
            cancelResourceBooking(session, stored.value)
        }
        libraryHandleLock.withLock { spaceBookings.remove(bookingToken) }
    }

    private suspend fun mapAndRegisterBook(sdkBook: LibraryBook, session: LibrarySession): LibraryBookDetail {
        val mappedActions = libraryHandleLock.withLock {
            if (bookActions.size > 120) bookActions.clear()
            sdkBook.actions.map { action ->
                val token = issueLibraryToken("act")
                bookActions[token] = OwnedLibraryHandle(session, action)
                LibraryBookCopyAction(
                    actionId = token,
                    label = action.label.ifBlank { action.movementType },
                    libraryCode = action.libraryCode,
                    branchName = LibraryTextParser.branchDisplayName(action.libraryCode),
                    movementType = action.movementType,
                )
            }
        }
        return LibraryTextParser.parseBookDetail(
            id = sdkBook.id,
            title = sdkBook.title,
            rawDescription = sdkBook.description,
            actions = mappedActions,
        )
    }

    private suspend fun registerCalendar(
        session: LibrarySession,
        calendar: LibraryCalendar,
        page: Int,
    ): LibrarySpaceCalendar {
        val slotMap = linkedMapOf<String, LibrarySlot>()
        val (calId, mappedSlots) = libraryHandleLock.withLock {
            val id = issueLibraryToken("cal")
            calendars.clear()
            val mapped = calendar.slots.mapIndexed { index, slot ->
                val slotId = "${id}_s$index"
                slotMap[slotId] = slot
                LibraryTextParser.parseSlot(
                    slotId = slotId,
                    label = slot.label,
                    rawDescription = slot.description,
                    requiresDeviceAddress = slot.requiresDeviceAddress,
                )
            }
            calendars[id] = OwnedLibraryHandle(session, calendar to slotMap)
            id to mapped
        }
        return LibrarySpaceCalendar(
            calendarId = calId,
            resourceId = calendar.resourceId,
            page = page,
            description = calendar.description,
            slots = mappedSlots,
        )
    }
}
