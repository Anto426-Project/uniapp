package com.anto426.uniapp.data

import com.anto426.securestorage.SecureStorageCorruptedException
import com.anto426.securestorage.SecureStorageDecodingException
import com.anto426.uniapp.account.storage.UniAccountStore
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
import com.anto426.uniapp.session.model.AppSessionState
import com.anto426.unisdk.UniClient
import com.anto426.unisdk.model.AttendanceRecord
import com.anto426.unisdk.model.Career
import com.anto426.unisdk.model.ConnectedDevice
import com.anto426.unisdk.model.CourseSyllabus
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.ExamStatisticRecord
import com.anto426.unisdk.model.ProfessorDashboard
import com.anto426.unisdk.model.StudentDetails
import com.anto426.unisdk.model.StudyPlan
import com.anto426.unisdk.model.SurveyCourse
import com.anto426.unisdk.model.SurveyForm
import com.anto426.unisdk.model.SurveySaveRequest
import com.anto426.unisdk.model.TaxDetail
import com.anto426.unisdk.model.Taxes
import com.anto426.unisdk.model.TransportActionResult
import com.anto426.unisdk.model.TransportApplicationSubmission
import com.anto426.unisdk.model.TransportBookingRequest
import com.anto426.unisdk.model.TransportCalendar
import com.anto426.unisdk.model.TransportData
import com.anto426.unisdk.model.TransportDirection
import com.anto426.unisdk.model.TransportNotificationPreferences
import com.anto426.unisdk.model.TransportNotificationsState
import com.anto426.unisdk.model.TransportRequirements
import com.anto426.unisdk.model.TransportSeatAlert
import com.anto426.unisdk.model.TransportSubscriptionRecord
import com.anto426.unisdk.model.TransportTripBookingOutcome
import com.anto426.unisdk.model.TransportTripSelection
import com.anto426.unisdk.model.UniversityContact
import com.anto426.unisdk.model.UniversityDocumentPage
import com.anto426.unisdk.model.UniversityDocumentSort
import com.anto426.unisdk.model.UniversityNews
import com.anto426.unisdk.platform.currentEpochMillis
import com.anto426.unisdk.session.UniCredentials
import com.anto426.unisdk.session.UniSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class PortalUniGateway(
    private val sessions: UniSessionController,
    private val accounts: UniAccountStore,
    private val fixedAccountId: String? = null,
    private val fixedProfileId: String? = null,
    private val nowMillis: () -> Long = ::currentEpochMillis,
    private val fallbackToStaleCache: Boolean = true,
) : UniGateway, UniPortraitSharer {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val requestLocksGuard = Mutex()
    private val requestLocks = mutableMapOf<String, Mutex>()
    private val savedAtGuard = Mutex()
    private val savedAtByKey = mutableMapOf<String, Long>()
    private val libraryGateway = PortalLibraryGateway(sessions) {
        val context = activeContext()
        context.accountId to context.sessionState.account.activeProfileId
    }

    private fun ActiveAccountContext.profileScopedKey(key: String): String =
        profileCacheKey(sessionState.account.activeProfileId, key)

    private fun activeContext(): ActiveAccountContext {
        val sessionState = sessions.state.value as? AppSessionState.Authenticated
            ?: throw CancellationException("The data request no longer has an authenticated owner")
        val account = sessionState.account
        requireDataRequestOwner(account.accountId, account.activeProfileId, fixedAccountId, fixedProfileId)
        return ActiveAccountContext(account.accountId, sessionState)
    }

    private suspend fun <T> ActiveAccountContext.backend(
        block: suspend UniClient.(UniSession, UniCredentials) -> T,
    ): T = sessions.callAuthenticated(accountId, sessionState.account.activeProfileId, block)

    private fun ensureCurrent(context: ActiveAccountContext) {
        if (sessions.state.value !== context.sessionState) {
            throw CancellationException("The account or profile changed while loading data")
        }
    }

    internal suspend fun readCachedSavedAtMillis(request: UniDatasetKey<*>): Long? {
        val context = activeContext()
        if (request.id.startsWith("portrait/")) {
            return accounts.readProfileImage(context.accountId, request.id.removePrefix("portrait/"))
                ?.savedAtMillis
                ?.also { ensureCurrent(context) }
        }
        val key = request.cacheKey ?: return null
        val cacheAddress = "${context.accountId}|${context.profileScopedKey(key)}"
        val savedAt = savedAtGuard.withLock { savedAtByKey[cacheAddress] }
        ensureCurrent(context)
        return savedAt
    }

    @Suppress("UNCHECKED_CAST")
    internal suspend fun <T : Any> readCached(request: UniDatasetKey<T>): CachedValue<T>? {
        val context = activeContext()
        if (request.id.startsWith("portrait/")) {
            val cached = accounts.readProfileImage(context.accountId, request.id.removePrefix("portrait/"))
            ensureCurrent(context)
            return cached?.let { CachedValue(it.savedAtMillis, it.bytes as T) }
        }
        val key = request.cacheKey ?: return null
        val serializer = request.serializer ?: return null
        val value = try {
            readEntry(context.accountId, context.profileScopedKey(key), serializer)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        ensureCurrent(context)
        return value
    }

    override suspend fun loadCareer(forceRefresh: Boolean): Career =
        streamCareer(forceRefresh).last()

    override fun streamCareer(forceRefresh: Boolean): Flow<Career> =
        cachedStream(
            key = UniDiskCacheKeys.CAREER,
            policy = UniCachePolicies.Career,
            serializer = Career.serializer(),
            forceRefresh = forceRefresh,
        ) { context, _, emitValue ->
            context.backend { session, credentials ->
                career.observeCareer(session, credentials).collect { emitValue(it) }
            }
        }

    override suspend fun loadProfessorDashboard(forceRefresh: Boolean): ProfessorDashboard =
        streamProfessorDashboard(forceRefresh).last()

    override fun streamProfessorDashboard(forceRefresh: Boolean): Flow<ProfessorDashboard> =
        cachedStream(
            key = UniDiskCacheKeys.PROFESSOR_DASHBOARD,
            policy = UniCachePolicies.ProfessorDashboard,
            serializer = ProfessorDashboard.serializer(),
            forceRefresh = forceRefresh,
            mergeIntermediate = { existing, incoming -> mergeProfessorDashboard(existing, incoming, isFinal = false) },
            mergeFinal = { existing, incoming -> mergeProfessorDashboard(existing, incoming, isFinal = true) },
        ) { context, _, emitValue ->
            context.backend { session, credentials ->
                professor.observeDashboard(session, credentials).collect { emitValue(it) }
            }
        }

    override suspend fun loadStudyPlan(forceRefresh: Boolean): StudyPlan =
        cached(UniDiskCacheKeys.STUDY_PLAN, UniCachePolicies.StudyPlan, StudyPlan.serializer(), forceRefresh) { context ->
            context.backend { session, credentials -> career.loadStudyPlan(session, credentials) }
        }

    override suspend fun loadExamStatistics(forceRefresh: Boolean): List<ExamStatisticRecord> =
        cached(
            UniDiskCacheKeys.EXAM_STATISTICS,
            UniCachePolicies.ExamStatistics,
            ListSerializer(ExamStatisticRecord.serializer()),
            forceRefresh,
        ) { context ->
            context.backend { session, credentials -> career.loadExamStatistics(session, credentials) }
        }

    override suspend fun loadExamRounds(forceRefresh: Boolean): List<ExamRound> =
        streamExamRounds(forceRefresh).last()

    override fun streamExamRounds(forceRefresh: Boolean): Flow<List<ExamRound>> =
        cachedStream(
            key = UniDiskCacheKeys.EXAM_ROUNDS,
            policy = UniCachePolicies.ExamRounds,
            serializer = ListSerializer(ExamRound.serializer()),
            forceRefresh = forceRefresh,
            mergeIntermediate = { existing, incoming -> mergeExamRoundsProgress(existing, incoming) },
            mergeFinal = { _, incoming -> incoming },
        ) { context, _, emitValue ->
            context.backend { session, credentials ->
                exams.observeExamRounds(session, credentials).collect { emitValue(it) }
            }
        }

    override suspend fun loadCourseSyllabus(adsceId: String, forceRefresh: Boolean): CourseSyllabus =
        cached(
            datasetCacheKey(UniDiskCacheKeys.COURSE_SYLLABUS, adsceId),
            UniCachePolicies.CourseSyllabus,
            CourseSyllabus.serializer(),
            forceRefresh,
        ) { context -> context.backend { session, credentials -> career.loadCourseSyllabus(session, credentials, adsceId) } }

    override suspend fun bookExamRound(round: ExamRound): String {
        val context = activeContext()
        return context.backend { session, credentials -> exams.bookExamRound(session, credentials, round) }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.EXAM_ROUNDS))
        }
    }

    override suspend fun cancelExamRound(round: ExamRound): String {
        val context = activeContext()
        return context.backend { session, credentials -> exams.cancelExamRound(session, credentials, round) }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.EXAM_ROUNDS))
        }
    }

    override suspend fun loadTaxes(forceRefresh: Boolean): Taxes =
        cached(UniDiskCacheKeys.TAXES, UniCachePolicies.Taxes, Taxes.serializer(), forceRefresh) { context ->
            context.backend { session, credentials -> taxes.loadTaxes(session, credentials) }
        }

    override suspend fun loadTaxDetail(invoiceId: String, forceRefresh: Boolean): TaxDetail =
        cached(
            datasetCacheKey(UniDiskCacheKeys.TAX_DETAIL, invoiceId),
            UniCachePolicies.TaxDetail,
            TaxDetail.serializer(),
            forceRefresh,
        ) { context -> context.backend { session, credentials -> taxes.loadTaxDetail(session, credentials, invoiceId) } }

    override suspend fun loadTaxReceiptUrl(invoiceId: String, language: String): String =
        activeContext().backend { session, credentials ->
            taxes.loadTaxReceiptUrl(session, credentials, invoiceId, language)
        }

    override suspend fun loadStudentDetails(forceRefresh: Boolean): StudentDetails =
        cached(UniDiskCacheKeys.STUDENT_DETAILS, UniCachePolicies.StudentDetails, StudentDetails.serializer(), forceRefresh) { context ->
            context.backend { session, credentials -> profile.loadStudentDetails(session, credentials) }
        }

    override suspend fun sharePortrait(source: String, bytes: ByteArray): ByteArray {
        val context = activeContext()
        return sessions.avatars.publish(context.accountId, source, bytes) { ensureCurrent(context) }
    }

    override suspend fun loadProfileImage(source: String, forceRefresh: Boolean): ByteArray =
        activeContext().let { context ->
            requestLock(context.accountId, "profile-image").withLock {
                ensureCurrent(context)
                val cached = accounts.readProfileImage(context.accountId, source)
                ensureCurrent(context)
                if (!forceRefresh && cached != null && nowMillis() - cached.savedAtMillis in 0 until UniCachePolicies.ProfileImage.maxAgeMillis) {
                    return@withLock cached.bytes
                }
                try {
                    val downloaded = context.backend { session, credentials -> profile.loadProfileImage(session, credentials, source) }.also { bytes ->
                        ensureCurrent(context)
                        try {
                            accounts.writeProfileImage(context.accountId, source, nowMillis(), bytes)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                        }
                        ensureCurrent(context)
                    }
                    downloaded
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    ensureCurrent(context)
                    cached?.bytes ?: throw error
                }
            }
        }

    override suspend fun loadConnectedDevices(forceRefresh: Boolean): List<ConnectedDevice> =
        cached(
            UniDiskCacheKeys.CONNECTED_DEVICES,
            UniCachePolicies.ConnectedDevices,
            ListSerializer(ConnectedDevice.serializer()),
            forceRefresh,
        ) { context -> context.backend { session, credentials -> profile.loadConnectedDevices(session, credentials) } }

    override suspend fun disconnectDevice(targetToken: String): String {
        val context = activeContext()
        return context.backend { session, credentials -> profile.disconnectDevice(session, credentials, targetToken) }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.CONNECTED_DEVICES))
        }
    }

    override suspend fun disconnectAllOtherDevices(): String {
        val context = activeContext()
        return context.backend { session, credentials -> profile.disconnectAllOtherDevices(session, credentials) }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.CONNECTED_DEVICES))
        }
    }

    override suspend fun loadAttendanceHistory(forceRefresh: Boolean): List<AttendanceRecord> =
        cached(
            UniDiskCacheKeys.ATTENDANCE,
            UniCachePolicies.Attendance,
            ListSerializer(AttendanceRecord.serializer()),
            forceRefresh,
            mergeWithCached = { existing, incoming -> mergeAttendanceHistory(existing.orEmpty(), incoming) },
        ) { context -> context.backend { session, credentials -> content.loadAttendanceHistory(session, credentials) } }

    override suspend fun registerAttendance(
        qrCode: String,
        deviceLatitude: Double?,
        deviceLongitude: Double?,
        deviceAccuracyMeters: Double?,
    ): String {
        val context = activeContext()
        return context.backend { session, credentials ->
            content.registerAttendance(
                session = session,
                credentials = credentials,
                qrCode = qrCode,
                deviceLatitude = deviceLatitude,
                deviceLongitude = deviceLongitude,
                deviceAccuracyMeters = deviceAccuracyMeters,
            )
        }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.ATTENDANCE))
        }
    }

    override suspend fun loadUniversityNews(forceRefresh: Boolean): List<UniversityNews> =
        streamUniversityNews(forceRefresh).last()

    override fun streamUniversityNews(forceRefresh: Boolean): Flow<List<UniversityNews>> =
        cachedStream(
            key = UniDiskCacheKeys.UNIVERSITY_NEWS,
            policy = UniCachePolicies.News,
            serializer = ListSerializer(UniversityNews.serializer()),
            forceRefresh = forceRefresh,
            mergeIntermediate = { existing, incoming -> mergeUniversityNews(existing.orEmpty(), incoming) },
            mergeFinal = { existing, incoming -> mergeUniversityNews(existing.orEmpty(), incoming) },
        ) { context, _, emitValue ->
            context.backend { session, credentials ->
                content.observeNews(
                    session = session,
                    credentials = credentials,
                ).collect { emitValue(it) }
            }
        }

    override suspend fun loadUniversityContacts(forceRefresh: Boolean): List<UniversityContact> =
        cached(
            UniDiskCacheKeys.UNIVERSITY_CONTACTS,
            UniCachePolicies.Contacts,
            ListSerializer(UniversityContact.serializer()),
            forceRefresh,
            mergeWithCached = { existing, incoming -> mergeUniversityContacts(existing.orEmpty(), incoming) },
        ) { context -> context.backend { session, credentials -> content.loadContacts(session, credentials) } }

    override suspend fun searchUniversityDocuments(
        query: String,
        offset: Int,
        limit: Int,
        sort: UniversityDocumentSort,
    ): UniversityDocumentPage =
        activeContext().backend { session, credentials ->
            documents.search(session, credentials, query, offset, limit, sort)
        }

    override suspend fun loadSurveyCourses(forceRefresh: Boolean): List<SurveyCourse> =
        cached(
            UniDiskCacheKeys.SURVEY_COURSES,
            UniCachePolicies.SurveyCourses,
            ListSerializer(SurveyCourse.serializer()),
            forceRefresh,
        ) { context -> context.backend { session, credentials -> surveys.loadCourses(session, credentials) } }

    override suspend fun loadSurveyFirstPage(courseId: String, tagList: String): SurveyForm =
        activeContext().backend { session, credentials -> surveys.loadFirstPage(session, credentials, courseId, tagList) }

    override suspend fun loadSurveyQuestions(courseId: String, request: SurveySaveRequest): SurveyForm =
        activeContext().backend { session, credentials -> surveys.loadQuestions(session, credentials, courseId, request) }

    override suspend fun saveSurvey(courseId: String, request: SurveySaveRequest): String {
        val context = activeContext()
        return context.backend { session, credentials -> surveys.submit(session, credentials, courseId, request) }.also {
            invalidate(context.accountId, context.profileScopedKey(UniDiskCacheKeys.SURVEY_COURSES))
        }
    }

    override suspend fun loadTransportData(forceRefresh: Boolean): TransportData =
        streamTransportData(forceRefresh).last()

    override fun streamTransportData(forceRefresh: Boolean): Flow<TransportData> =
        cachedStream(
            key = UniDiskCacheKeys.TRANSPORT_DATA,
            policy = UniCachePolicies.Transport,
            serializer = TransportData.serializer(),
            forceRefresh = forceRefresh,
            requirePersistence = true,
            mergeIntermediate = { existing, incoming -> mergeTransportProgress(existing, incoming) },
            mergeFinal = { _, incoming -> incoming },
        ) { context, _, emitValue ->
            context.backend { session, credentials ->
                transport.observeData(session, credentials).collect { emitValue(it) }
            }
        }

    override suspend fun bookTransport(request: TransportBookingRequest): TransportActionResult {
        val context = activeContext()
        return context.backend { session, credentials -> transport.book(session, credentials, request) }.also {
            safelyMarkTransportSnapshotStale(context)
        }
    }

    override suspend fun bookTransportTrips(
        routeCode: String,
        trips: List<TransportTripSelection>,
    ): List<TransportTripBookingOutcome> {
        val context = activeContext()
        return context.backend { session, credentials -> transport.bookTrips(session, credentials, routeCode, trips) }.also {
            safelyMarkTransportSnapshotStale(context)
        }
    }

    override suspend fun deleteTransportBooking(bookingId: String): TransportActionResult {
        val context = activeContext()
        return context.backend { session, credentials -> transport.cancelBooking(session, credentials, bookingId) }.also {
            safelyMarkTransportSnapshotStale(context, removedBookingId = bookingId)
        }
    }

    override suspend fun loadTransportCalendar(routeCode: String): TransportCalendar =
        activeContext().backend { session, credentials -> transport.loadCalendar(session, credentials, routeCode) }

    override suspend fun requestTransportSubscription(routeId: String): TransportSubscriptionRecord {
        val context = activeContext()
        return context.backend { session, credentials -> transport.requestSubscription(session, credentials, routeId) }.also {
            safelyMarkTransportSnapshotStale(context)
        }
    }

    override suspend fun loadTransportSubscriptionPdfUrl(subscriptionId: String): String =
        activeContext().backend { session, credentials -> transport.loadSubscriptionPdfUrl(session, credentials, subscriptionId) }

    override suspend fun loadTransportRequirements(): TransportRequirements =
        activeContext().backend { session, credentials -> transport.loadRequirements(session, credentials) }

    override suspend fun submitTransportApplication(submission: TransportApplicationSubmission): String {
        val context = activeContext()
        return context.backend { session, credentials -> transport.submitApplication(session, credentials, submission) }.also {
            safelyMarkTransportSnapshotStale(context)
        }
    }

    override suspend fun cancelTransportApplication(applicationNumber: String) {
        val context = activeContext()
        context.backend { session, credentials -> transport.cancelApplication(session, credentials, applicationNumber) }
        safelyMarkTransportSnapshotStale(context)
    }

    override suspend fun loadTransportNotifications(): TransportNotificationsState =
        activeContext().backend { session, credentials -> transport.loadNotifications(session, credentials) }

    override suspend fun saveTransportNotificationPreferences(
        preferences: TransportNotificationPreferences,
    ): TransportNotificationPreferences =
        activeContext().backend { session, credentials -> transport.saveNotificationPreferences(session, credentials, preferences) }

    override suspend fun setTransportSeatAlert(
        routeCode: String,
        date: LocalDate,
        direction: TransportDirection,
        active: Boolean,
    ): List<TransportSeatAlert> =
        activeContext().backend { session, credentials ->
            transport.setSeatAlert(session, credentials, routeCode, date, direction, active)
        }

    // ------------------------------------------------------------------------
    // Sebina Library Operations (delegated to PortalLibraryGateway)
    // ------------------------------------------------------------------------

    override suspend fun searchLibraryBooks(query: String, page: Int): LibraryCatalogPage =
        libraryGateway.searchLibraryBooks(query, page)

    override suspend fun loadLibraryBook(id: String): LibraryBookDetail =
        libraryGateway.loadLibraryBook(id)

    override suspend fun prepareLibraryBookRequest(bookId: String, actionId: String): LibraryBookLoanDraft =
        libraryGateway.prepareLibraryBookRequest(bookId, actionId)

    override suspend fun confirmLibraryBookRequest(draftId: String): LibraryLoanSubmissionResult =
        libraryGateway.confirmLibraryBookRequest(draftId)

    override suspend fun loadLibraryMovements(forceRefresh: Boolean): List<LibraryMovementItem> =
        libraryGateway.loadLibraryMovements()

    override suspend fun cancelLibraryMovement(movementToken: String) =
        libraryGateway.cancelLibraryMovement(movementToken)

    override suspend fun renewLibraryMovement(movementToken: String): String =
        libraryGateway.renewLibraryMovement(movementToken)

    override suspend fun loadLibraryBookingOverview(): LibraryBookingOverview =
        libraryGateway.loadLibraryBookingOverview()

    override suspend fun loadLibraryResourceSelection(contextId: String, typeId: String): LibrarySpaceSelection =
        libraryGateway.loadLibraryResourceSelection(contextId, typeId)

    override suspend fun loadLibraryResourcesForOwner(ownerId: String): List<LibraryBookingOption> =
        libraryGateway.loadLibraryResourcesForOwner(ownerId)

    override suspend fun loadLibraryCalendar(
        contextId: String,
        resourceId: String,
        fromDate: LocalDate?,
        toDate: LocalDate?,
    ): LibrarySpaceCalendar = libraryGateway.loadLibraryCalendar(contextId, resourceId, fromDate, toDate)

    override suspend fun loadLibraryCalendarPage(calendarId: String, page: Int): LibrarySpaceCalendar =
        libraryGateway.loadLibraryCalendarPage(calendarId, page)

    override suspend fun bookLibrarySpace(
        calendarId: String,
        slotIds: List<String>,
        note: String,
        deviceAddresses: Map<String, String>,
    ): LibrarySpaceBookingOutcome =
        libraryGateway.bookLibrarySpace(calendarId, slotIds, note, deviceAddresses)

    override suspend fun cancelLibrarySpaceBooking(bookingToken: String) =
        libraryGateway.cancelLibrarySpaceBooking(bookingToken)

    // ------------------------------------------------------------------------
    // Encrypted Disk Cache Primitives (Zeroing ByteArray Buffers)
    // ------------------------------------------------------------------------

    private suspend fun safelyMarkTransportSnapshotStale(context: ActiveAccountContext, removedBookingId: String? = null) {
        try { markTransportSnapshotStale(context, removedBookingId) }
        catch (error: CancellationException) { throw error }
        catch (_: Exception) {}
    }

    private suspend fun markTransportSnapshotStale(context: ActiveAccountContext, removedBookingId: String? = null) {
        val key = context.profileScopedKey(UniDiskCacheKeys.TRANSPORT_DATA)
        requestLock(context.accountId, key).withLock {
            ensureCurrent(context)
            val cached = readEntry(context.accountId, key, TransportData.serializer()) ?: return@withLock
            val value = if (removedBookingId == null) cached.value else cached.value.copy(
                bookings = cached.value.bookings.filterNot { it.id == removedBookingId },
                totalCount = (cached.value.totalCount - cached.value.bookings.count { it.id == removedBookingId }).coerceAtLeast(0),
            )
            writeEntry(
                context.accountId,
                key,
                TransportData.serializer(),
                value,
                savedAtMillis = nowMillis() - UniCachePolicies.Transport.maxAgeMillis - 1L,
            )
        }
    }

    private suspend fun <T> readCachedForRequest(
        context: ActiveAccountContext,
        scopedKey: String,
        serializer: KSerializer<T>,
    ): CachedValue<T>? {
        ensureCurrent(context)
        val cached = try {
            readEntry(context.accountId, scopedKey, serializer)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        ensureCurrent(context)
        return cached
    }

    private fun CachedValue<*>.isFreshFor(
        policy: UniCachePolicy,
        forceRefresh: Boolean,
        requestStartedAt: Long,
    ): Boolean = nowMillis() - savedAtMillis in 0 until policy.maxAgeMillis &&
        (!forceRefresh || savedAtMillis > requestStartedAt)

    private suspend fun <T> persistCachedResult(
        context: ActiveAccountContext,
        scopedKey: String,
        serializer: KSerializer<T>,
        previous: T?,
        value: T,
        requirePersistence: Boolean,
        onSaved: suspend (ActiveAccountContext, T?, T) -> Unit,
    ) {
        var saved = false
        try {
            writeEntry(context.accountId, scopedKey, serializer, value)
            saved = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if (requirePersistence) throw error
        }
        if (saved) {
            try { onSaved(context, previous, value) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) {}
        }
        ensureCurrent(context)
    }

    private suspend fun <T> cached(
        key: String,
        policy: UniCachePolicy,
        serializer: KSerializer<T>,
        forceRefresh: Boolean,
        requirePersistence: Boolean = false,
        mergeWithCached: (existing: T?, incoming: T) -> T = { _, incoming -> incoming },
        onSaved: suspend (ActiveAccountContext, T?, T) -> Unit = { _, _, _ -> },
        fetch: suspend (ActiveAccountContext) -> T,
    ): T {
        val requestStartedAt = nowMillis()
        val context = activeContext()
        val scopedKey = context.profileScopedKey(key)
        return requestLock(context.accountId, scopedKey).withLock {
            val cached = readCachedForRequest(context, scopedKey, serializer)
            if (cached != null && cached.isFreshFor(policy, forceRefresh, requestStartedAt)) {
                return@withLock cached.value
            }
            try {
                val rawValue = fetch(context)
                ensureCurrent(context)
                val value = mergeWithCached(cached?.value, rawValue)
                persistCachedResult(context, scopedKey, serializer, cached?.value, value, requirePersistence, onSaved)
                value
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                ensureCurrent(context)
                if (fallbackToStaleCache) cached?.value ?: throw error else throw error
            }
        }
    }

    private fun <T> cachedStream(
        key: String,
        policy: UniCachePolicy,
        serializer: KSerializer<T>,
        forceRefresh: Boolean,
        requirePersistence: Boolean = false,
        mergeIntermediate: (existing: T?, incoming: T) -> T = { _, incoming -> incoming },
        mergeFinal: (existing: T?, incoming: T) -> T = mergeIntermediate,
        onSaved: suspend (ActiveAccountContext, T?, T) -> Unit = { _, _, _ -> },
        stream: suspend (ActiveAccountContext, T?, suspend (T) -> Unit) -> Unit,
    ): Flow<T> = flow {
        val requestStartedAt = nowMillis()
        val context = activeContext()
        val scopedKey = context.profileScopedKey(key)
        requestLock(context.accountId, scopedKey).withLock {
            val cached = readCachedForRequest(context, scopedKey, serializer)
            if (cached != null && cached.isFreshFor(policy, forceRefresh, requestStartedAt)) {
                emit(cached.value)
                return@withLock
            }
            var latestMerged: T? = cached?.value
            var lastRawNetwork: T? = null
            var emittedAnyFromNetwork = false
            try {
                stream(context, cached?.value) { incoming ->
                    ensureCurrent(context)
                    lastRawNetwork = incoming
                    val merged = mergeIntermediate(latestMerged, incoming)
                    latestMerged = merged
                    emittedAnyFromNetwork = true
                    try {
                        writeEntry(
                            accountId = context.accountId,
                            key = scopedKey,
                            serializer = serializer,
                            value = merged,
                            savedAtMillis = cached?.savedAtMillis ?: nowMillis(),
                        )
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        // Best-effort intermediate cache checkpoint.
                    }
                    emit(merged)
                }
                ensureCurrent(context)
                val finalRaw = lastRawNetwork
                if (finalRaw != null) {
                    val finalValue = mergeFinal(cached?.value, finalRaw)
                    persistCachedResult(context, scopedKey, serializer, cached?.value, finalValue, requirePersistence, onSaved)
                    if (finalValue != latestMerged) {
                        emit(finalValue)
                    }
                } else if (cached != null) {
                    emit(cached.value)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                ensureCurrent(context)
                if (emittedAnyFromNetwork && latestMerged != null) {
                    return@withLock
                }
                if (fallbackToStaleCache && cached != null) {
                    emit(cached.value)
                } else {
                    throw error
                }
            }
        }
    }

    private suspend fun requestLock(accountId: String, key: String): Mutex =
        requestLocksGuard.withLock { requestLocks.getOrPut("$accountId|$key") { Mutex() } }

    private suspend fun <T> readEntry(accountId: String?, key: String, serializer: KSerializer<T>): CachedValue<T>? {
        val bytes = try {
            accounts.readCachedData(accountId, key)
        } catch (error: CancellationException) {
            throw error
        } catch (_: SecureStorageCorruptedException) {
            runSuspendCatching { accounts.removeCachedData(accountId, key) }
            return null
        } catch (_: SecureStorageDecodingException) {
            runSuspendCatching { accounts.removeCachedData(accountId, key) }
            return null
        } ?: return null
        return try {
            val envelope = json.decodeFromString<CacheEnvelope>(bytes.decodeToString(throwOnInvalidSequence = true))
            if (envelope.schemaVersion != CACHE_SCHEMA_VERSION) {
                runSuspendCatching { accounts.removeCachedData(accountId, key) }
                savedAtGuard.withLock { savedAtByKey.remove("$accountId|$key") }
                return null
            }
            savedAtGuard.withLock { savedAtByKey["$accountId|$key"] = envelope.savedAtMillis }
            CachedValue(envelope.savedAtMillis, json.decodeFromString(serializer, envelope.payload))
        } catch (error: CancellationException) {
            throw error
        } catch (_: SerializationException) {
            runSuspendCatching { accounts.removeCachedData(accountId, key) }
            null
        } catch (_: CharacterCodingException) {
            runSuspendCatching { accounts.removeCachedData(accountId, key) }
            null
        } catch (_: IllegalArgumentException) {
            runSuspendCatching { accounts.removeCachedData(accountId, key) }
            null
        } finally {
            bytes.fill(0)
        }
    }

    private suspend fun <T> writeEntry(
        accountId: String?,
        key: String,
        serializer: KSerializer<T>,
        value: T,
        savedAtMillis: Long = nowMillis(),
    ) {
        val envelope = CacheEnvelope(CACHE_SCHEMA_VERSION, savedAtMillis, json.encodeToString(serializer, value))
        val bytes = json.encodeToString(CacheEnvelope.serializer(), envelope).encodeToByteArray()
        try {
            accounts.writeCachedData(accountId, key, bytes)
            savedAtGuard.withLock { savedAtByKey["$accountId|$key"] = savedAtMillis }
        } finally {
            bytes.fill(0)
        }
    }

    private suspend fun invalidate(accountId: String, key: String) {
        savedAtGuard.withLock { savedAtByKey.remove("$accountId|$key") }
        accounts.removeCachedData(accountId, key)
    }

    internal data class CachedValue<T>(val savedAtMillis: Long, val value: T)
    private data class ActiveAccountContext(
        val accountId: String,
        val sessionState: AppSessionState.Authenticated,
    )

    @Serializable
    private data class CacheEnvelope(val schemaVersion: Int, val savedAtMillis: Long, val payload: String)

    private companion object {
        const val CACHE_SCHEMA_VERSION = 4
    }
}
