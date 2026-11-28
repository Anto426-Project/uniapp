package com.anto426.uniapp.data

import com.anto426.uniapp.demo.DemoAccount
import com.anto426.uniapp.demo.DemoCatalog
import com.anto426.uniapp.data.contract.LibraryBookCopyAction
import com.anto426.uniapp.data.contract.LibraryBookDetail
import com.anto426.uniapp.data.contract.LibraryBookLoanDraft
import com.anto426.uniapp.data.contract.LibraryBookingOption
import com.anto426.uniapp.data.contract.LibraryBookingOverview
import com.anto426.uniapp.data.contract.LibraryCatalogBook
import com.anto426.uniapp.data.contract.LibraryCatalogPage
import com.anto426.uniapp.data.contract.LibraryLoanSubmissionResult
import com.anto426.uniapp.data.contract.LibraryMovementItem
import com.anto426.uniapp.data.contract.LibrarySpaceBooking
import com.anto426.uniapp.data.contract.LibrarySpaceBookingOutcome
import com.anto426.uniapp.data.contract.LibrarySpaceCalendar
import com.anto426.uniapp.data.contract.LibrarySpaceSelection
import com.anto426.uniapp.data.contract.LibrarySpaceSlot
import com.anto426.uniapp.localization.readAppString
import com.anto426.unisdk.model.Career
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.ExamStatisticRecord
import com.anto426.unisdk.model.ProfessorDashboard
import com.anto426.unisdk.model.StudentDetails
import com.anto426.unisdk.model.SurveyCourse
import com.anto426.unisdk.model.SurveyForm
import com.anto426.unisdk.model.SurveyPage
import com.anto426.unisdk.model.SurveyQuestion
import com.anto426.unisdk.model.SurveyAnswerOption
import com.anto426.unisdk.model.SurveySaveRequest
import com.anto426.unisdk.model.PagoPaInfo
import com.anto426.unisdk.model.TaxDetail
import com.anto426.unisdk.model.TaxDetailItem
import com.anto426.unisdk.model.TaxPaymentInfo
import com.anto426.unisdk.model.Taxes
import com.anto426.unisdk.model.TransportActionResult
import com.anto426.unisdk.model.TransportApplication
import com.anto426.unisdk.model.TransportApplicationRoute
import com.anto426.unisdk.model.TransportApplicationStatus
import com.anto426.unisdk.model.TransportApplicationSubmission
import com.anto426.unisdk.model.TransportBooking
import com.anto426.unisdk.model.TransportBookingRequest
import com.anto426.unisdk.model.TransportCalendar
import com.anto426.unisdk.model.TransportCalendarDay
import com.anto426.unisdk.model.TransportCalendarTripSeats
import com.anto426.unisdk.model.TransportData
import com.anto426.unisdk.model.TransportDirection
import com.anto426.unisdk.model.TransportMunicipality
import com.anto426.unisdk.model.TransportNotice
import com.anto426.unisdk.model.TransportNotificationPreferences
import com.anto426.unisdk.model.TransportNotificationsState
import com.anto426.unisdk.model.TransportRequirements
import com.anto426.unisdk.model.TransportRoute
import com.anto426.unisdk.model.TransportSeatAlert
import com.anto426.unisdk.model.TransportShuttleOption
import com.anto426.unisdk.model.TransportSubscriptionPeriod
import com.anto426.unisdk.model.TransportSubscriptionRecord
import com.anto426.unisdk.model.TransportSubscriptionRoute
import com.anto426.unisdk.model.TransportTripBookingOutcome
import com.anto426.unisdk.model.TransportTripSelection
import com.anto426.unisdk.model.UniversityDocument
import com.anto426.unisdk.model.UniversityDocumentCategory
import com.anto426.unisdk.model.UniversityDocumentPage
import com.anto426.unisdk.model.UniversityDocumentSort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import uniapp.composeapp.generated.resources.*

internal class DemoUniGateway(
    private val identity: () -> Pair<String, String?> = { DemoAccount.developerName(null) to DemoAccount.avatarFallback },
    private val imageLoader: suspend (String) -> ByteArray = { byteArrayOf() },
    private val portraitSharer: (suspend (String, ByteArray) -> ByteArray)? = null,
) : UniGateway, UniPortraitSharer {
    private val lock = Mutex()
    private var rounds: List<ExamRound>? = null
    private var transport: TransportData? = null
    private var surveys: List<SurveyCourse>? = null
    private var demoMovements: List<LibraryMovementItem> = listOf(
        LibraryMovementItem(
            id = "demo-mov-1",
            title = "Informatica : arte e mestiere",
            detail = "Biblioteca Campobasso · In prestito fino al 28/11/2026",
            branchName = "Campobasso",
            canCancel = false,
            canRenew = true,
            actionToken = "demo-mov-token-1",
        ),
    )
    private var demoSpaceBookings: List<LibrarySpaceBooking> = listOf(
        LibrarySpaceBooking(
            id = "demo-space-1",
            title = "Sala Studio Centrale · Campobasso",
            description = "Sala Studio Centrale · Campobasso · 20/11/2026 09:00 - 13:00",
            dateLabel = "20/11/2026",
            timeLabel = "09:00 – 13:00",
            canCancel = true,
            bookingToken = "demo-space-token-1",
        ),
    )
    private var pendingDraftBookTitle: String = ""
    private suspend fun feedback() = readAppString(Res.string.ui_demo_action)

    override suspend fun loadCareer(forceRefresh: Boolean) = DemoCatalog.load().career
    override suspend fun loadProfessorDashboard(forceRefresh: Boolean) = ProfessorDashboard()
    override suspend fun loadStudyPlan(forceRefresh: Boolean) = DemoCatalog.load().plan
    override suspend fun loadExamRounds(forceRefresh: Boolean) = lock.withLock { rounds ?: DemoCatalog.load().exams }
    override suspend fun loadCourseSyllabus(adsceId: String, forceRefresh: Boolean) = DemoCatalog.load().syllabuses.first { it.adsceId == adsceId }
    override suspend fun loadExamStatistics(forceRefresh: Boolean): List<ExamStatisticRecord> {
        val catalog = DemoCatalog.load()
        val codes = (catalog.plan.courses.mapNotNull { it.code ?: it.adsceId } + catalog.syllabuses.map { it.adCod ?: it.adsceId })
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        return codes.flatMapIndexed { index, code ->
            val shift = (index % 3) - 1
            listOf(
                ExamStatisticRecord(code, 2023, (22 + shift).coerceIn(18, 30), 6, 0),
                ExamStatisticRecord(code, 2023, (25 + shift).coerceIn(18, 30), 11, 0),
                ExamStatisticRecord(code, 2023, (27 + shift).coerceIn(18, 30), 14, 1),
                ExamStatisticRecord(code, 2023, (29 + shift).coerceIn(18, 30), 8, 1),
                ExamStatisticRecord(code, 2023, 31, 4, 2),
                ExamStatisticRecord(code, 2024, (23 + shift).coerceIn(18, 30), 5, 0),
                ExamStatisticRecord(code, 2024, (26 + shift).coerceIn(18, 30), 13, 0),
                ExamStatisticRecord(code, 2024, (28 + shift).coerceIn(18, 30), 16, 0),
                ExamStatisticRecord(code, 2024, 30, 9, 1),
                ExamStatisticRecord(code, 2024, 31, 6, 3),
                ExamStatisticRecord(code, 2025, (24 + shift).coerceIn(18, 30), 4, 0),
                ExamStatisticRecord(code, 2025, (27 + shift).coerceIn(18, 30), 12, 0),
                ExamStatisticRecord(code, 2025, (29 + shift).coerceIn(18, 30), 15, 1),
                ExamStatisticRecord(code, 2025, 31, 7, 0),
            )
        }
    }
    override suspend fun bookExamRound(round: ExamRound): String {
        lock.withLock { rounds = (rounds ?: DemoCatalog.load().exams).map { if (it.appId == round.appId) it.copy(booked = true) else it } }
        return feedback()
    }
    override suspend fun cancelExamRound(round: ExamRound): String {
        lock.withLock { rounds = (rounds ?: DemoCatalog.load().exams).map { if (it.appId == round.appId) it.copy(booked = false) else it } }
        return feedback()
    }
    private var demoNotificationPreferences = TransportNotificationPreferences(
        enabled = true,
        outcome = true,
        seatAvailable = true,
        reminder = true,
        subscriptions = true,
        notice = true,
    )
    private var demoSeatAlerts = listOf<TransportSeatAlert>()

    override suspend fun loadTaxes(forceRefresh: Boolean): Taxes {
        val base = DemoCatalog.load().taxes
        return base.copy(
            installments = base.installments.mapIndexed { idx, item ->
                if (item.invoiceId.isNullOrBlank()) {
                    item.copy(invoiceId = "DEMO-INV-${idx + 1}", academicYear = 2026)
                } else {
                    item
                }
            },
        )
    }

    override suspend fun loadTaxDetail(invoiceId: String, forceRefresh: Boolean): TaxDetail {
        val installment = loadTaxes(false).installments.firstOrNull { it.invoiceId == invoiceId }
            ?: loadTaxes(false).installments.firstOrNull()
        val isPaid = installment?.paid == true
        val amount = installment?.amount ?: "EUR 156.00"
        return TaxDetail(
            invoiceId = invoiceId,
            description = installment?.title ?: "Rata contributi universitari",
            amount = amount,
            academicYear = installment?.academicYear ?: 2026,
            debitDate = installment?.debitDate ?: "01/09/2026",
            expirationDate = installment?.deadline ?: "31/10/2026",
            paid = isPaid,
            notes = "Dati dimostrativi pagoPA (modalità demo)",
            receiptAvailable = isPaid,
            payment = if (isPaid) {
                TaxPaymentInfo(
                    amount = amount,
                    date = installment.deadline,
                    creditDate = installment.deadline,
                    method = "pagoPA",
                    receiptId = "IUR-DEMO-$invoiceId",
                )
            } else {
                null
            },
            pagoPa = if (!isPaid) {
                PagoPaInfo(
                    reason = installment?.title ?: "Contributo universitario A.A. 2026/2027",
                    amount = amount,
                    noticeCode = "301000000001234567",
                    creditorTaxCode = "92008370709",
                    iuv = "01000000001234567",
                    qrCode = "PAGOPA|002|301000000001234567|92008370709|15600",
                    loadedDate = "02/09/2026",
                )
            } else {
                null
            },
            items = listOf(
                TaxDetailItem(tax = "Tassa regionale diritto allo studio", item = "ADISU", installment = "1ª rata", dueDate = installment?.deadline, amount = "EUR 140.00"),
                TaxDetailItem(tax = "Imposta di bollo assolta in modo virtuale", item = "Bollo", amount = "EUR 16.00"),
            ),
        )
    }

    override suspend fun loadTaxReceiptUrl(invoiceId: String, language: String): String =
        "https://www.unimol.it/"
    override suspend fun loadStudentDetails(forceRefresh: Boolean): StudentDetails {
        val (name, avatar) = identity()
        return DemoCatalog.load().student.copy(fullName = name, photoUrl = avatar)
    }
    override suspend fun loadProfileImage(source: String, forceRefresh: Boolean): ByteArray = imageLoader(source)
    override suspend fun sharePortrait(source: String, bytes: ByteArray): ByteArray = portraitSharer?.invoke(source, bytes) ?: bytes
    override suspend fun loadConnectedDevices(forceRefresh: Boolean) = DemoCatalog.load().devices
    override suspend fun disconnectDevice(targetToken: String) = feedback()
    override suspend fun disconnectAllOtherDevices() = feedback()
    override suspend fun loadCloudPreferences() = com.anto426.unisdk.model.CloudPreferencesSnapshot()
    override suspend fun saveCloudPreferences(
        update: com.anto426.unisdk.model.CloudPreferencesUpdate,
    ): com.anto426.unisdk.model.CloudPreferencesSaveResult =
        com.anto426.unisdk.model.CloudPreferencesSaveResult.Saved(update.baseVersion + 1L)
    override suspend fun loadAttendanceHistory(forceRefresh: Boolean) = DemoCatalog.load().attendance
    override suspend fun registerAttendance(qrCode: String, deviceLatitude: Double?, deviceLongitude: Double?, deviceAccuracyMeters: Double?) = feedback()
    override suspend fun loadUniversityNews(forceRefresh: Boolean) = DemoCatalog.load().news
    override suspend fun loadUniversityContacts(forceRefresh: Boolean) = DemoCatalog.load().contacts
    override suspend fun searchUniversityDocuments(
        query: String,
        offset: Int,
        limit: Int,
        sort: UniversityDocumentSort,
    ): UniversityDocumentPage {
        val allDocs = listOf(
            UniversityDocument(
                id = "demo-doc-1",
                title = "Regolamento Tasse e Contributi A.A. 2026/2027",
                description = "Fasce ISEE, esoneri totali e scadenze rate universitarie.",
                excerpt = "...esonero totale dal contributo onnicomprensivo per studenti con ISEE fino a 24.000 euro...",
                page = 3,
                format = "PDF",
                date = "15/09/2026",
                url = "https://www3.unimol.it/",
                sourcePage = "https://www3.unimol.it/tasse/",
                category = UniversityDocumentCategory(name = "Regolamenti", group = "normative"),
                departments = listOf("Ateneo"),
            ),
            UniversityDocument(
                id = "demo-doc-2",
                title = "Calendario Didattico e Sessioni d'Esame",
                description = "Date di inizio lezioni, sospensioni didattiche e finestre d'appello.",
                excerpt = "...le lezioni del primo semestre hanno inizio nella seconda settimana di settembre...",
                page = 1,
                format = "PDF",
                date = "01/09/2026",
                url = "https://www3.unimol.it/",
                sourcePage = "https://www3.unimol.it/didattica/",
                category = UniversityDocumentCategory(name = "Didattica", group = "academic"),
                courses = listOf("Informatica"),
                departments = listOf("Bioscienze e Territorio"),
            ),
            UniversityDocument(
                id = "demo-doc-3",
                title = "Bando Trasporto Universitario e Navette",
                description = "Requisiti, abbonamenti regionali e prenotazione navetta Pesche–Campobasso.",
                excerpt = "...gli studenti regolarmente iscritti possono richiedere l'abbonamento agevolato...",
                page = 2,
                format = "PDF",
                date = "20/08/2026",
                url = "https://www3.unimol.it/",
                sourcePage = "https://www3.unimol.it/trasporti/",
                category = UniversityDocumentCategory(name = "Servizi agli Studenti", group = "services"),
            ),
        )
        val q = query.trim().lowercase()
        val filtered = allDocs.filter { doc ->
            q.isBlank() ||
                doc.title.lowercase().contains(q) ||
                doc.description.orEmpty().lowercase().contains(q) ||
                doc.excerpt.orEmpty().lowercase().contains(q)
        }
        val sorted = when (sort) {
            UniversityDocumentSort.TITLE -> filtered.sortedBy { it.title }
            UniversityDocumentSort.DATE -> filtered.sortedByDescending { it.date.orEmpty() }
            UniversityDocumentSort.RELEVANCE -> filtered
        }
        val pageItems = sorted.drop(offset).take(limit)
        return UniversityDocumentPage(
            items = pageItems,
            total = sorted.size,
            offset = offset,
            limit = limit,
        )
    }
    override suspend fun loadSurveyCourses(forceRefresh: Boolean) = lock.withLock { surveys ?: DemoCatalog.load().surveys }
    override suspend fun loadSurveyFirstPage(courseId: String, tagList: String): SurveyForm {
        val fixture = DemoCatalog.load()
        return SurveyForm(
            "demo-user",
            "demo-questionnaire",
            listOf(
                SurveyPage(
                    "demo-page",
                    listOf(
                        SurveyQuestion(
                            "demo-question",
                            fixture.surveyQuestion,
                            fixture.surveyAnswers.mapIndexed { i, text -> SurveyAnswerOption("demo-answer-$i", text) },
                            pageId = "demo-page",
                        ),
                    ),
                ),
            ),
        )
    }
    override suspend fun loadSurveyQuestions(courseId: String, request: SurveySaveRequest): SurveyForm =
        SurveyForm(
            userCompId = request.userCompId,
            questCompId = request.questCompId,
            pages = listOf(
                SurveyPage(
                    pageId = "demo-page-2",
                    questions = listOf(
                        SurveyQuestion(
                            questionId = "demo-q-teaching",
                            questionText = "Il docente espone gli argomenti in modo chiaro?",
                            answers = listOf(
                                SurveyAnswerOption("demo-a-1", "Decisamente sì"),
                                SurveyAnswerOption("demo-a-2", "Più sì che no"),
                                SurveyAnswerOption("demo-a-3", "Più no che sì"),
                                SurveyAnswerOption("demo-a-4", "Decisamente no"),
                            ),
                            pageId = "demo-page-2",
                        ),
                    ),
                ),
            ),
        )
    override suspend fun saveSurvey(courseId: String, request: SurveySaveRequest): String {
        lock.withLock { surveys = (surveys ?: DemoCatalog.load().surveys).map { if (it.courseId == courseId) it.copy(completed = true) else it } }
        return feedback()
    }
    override suspend fun loadSurveyCompilationStatus(adCod: String, forceRefresh: Boolean) =
        loadSurveyCourses(false).firstOrNull { it.adCod == adCod }?.completed == true
    override suspend fun loadTransportData(forceRefresh: Boolean): TransportData = lock.withLock {
        val base = transport ?: DemoCatalog.load().transport.copy(
            subscriptions = listOf(
                TransportSubscriptionRoute(
                    routeId = "sub-route-1",
                    departure = "Campobasso",
                    arrival = "Pesche (Sede Scienze)",
                    company = "SATI S.p.A.",
                    line = "Linea Universitaria CB-PE",
                    period = TransportSubscriptionPeriod(description = "A.A. 2026/2027", validUntil = "30/09/2027"),
                    requested = true,
                    subscriptions = listOf(
                        TransportSubscriptionRecord(id = "SUB-2026-01", period = "Ottobre – Settembre 2026/27", code = "ABB-MOL-2026-0042"),
                    ),
                ),
            ),
            currentApplication = TransportApplication(
                number = "DOM-2026-1042",
                date = "10/09/2026",
                status = TransportApplicationStatus.ACCEPTED,
                statusDescription = "Accettata",
                routes = listOf(
                    TransportApplicationRoute(
                        departure = "Campobasso",
                        arrival = "Pesche",
                        isShuttle = true,
                        company = "UniMol Navetta",
                        line = "Campobasso – Pesche",
                    ),
                ),
            ),
            canSubmitApplication = true,
            notices = listOf(
                TransportNotice(
                    title = "Orari aggiornati navetta Campobasso – Pesche",
                    date = "18/11/2026",
                    url = "https://www3.unimol.it/",
                ),
                TransportNotice(
                    title = "Rinnovo abbonamenti mensili trasporto regionale",
                    date = "05/11/2026",
                    url = "https://www3.unimol.it/",
                ),
            ),
        )
        transport = base
        base
    }

    override suspend fun bookTransport(request: TransportBookingRequest): TransportActionResult = lock.withLock {
        val current = transport ?: DemoCatalog.load().transport
        val booking = TransportBooking(
            "demo-booking-${current.bookings.size + 1}",
            "DEMO-${current.bookings.size + 1}",
            request.routeCode,
            request.date.toString(),
            request.direction.name,
            request.direction == TransportDirection.RETURN,
            "UNIAPP-DEMO-NOT-A-VALID-TICKET",
        )
        transport = current.copy(bookings = current.bookings + booking, totalCount = current.totalCount + 1)
        TransportActionResult.Completed
    }

    override suspend fun bookTransportTrips(
        routeCode: String,
        trips: List<TransportTripSelection>,
    ): List<TransportTripBookingOutcome> {
        trips.forEach { trip ->
            bookTransport(TransportBookingRequest(routeCode = routeCode, date = trip.date, direction = trip.direction))
        }
        return trips.map { trip ->
            TransportTripBookingOutcome(date = trip.date.toString(), direction = trip.direction, status = "prenotato", succeeded = true)
        }
    }

    override suspend fun deleteTransportBooking(bookingId: String): TransportActionResult = lock.withLock {
        val current = transport ?: DemoCatalog.load().transport
        val bookings = current.bookings.filterNot { it.id == bookingId }
        transport = current.copy(bookings = bookings, totalCount = bookings.size)
        TransportActionResult.Completed
    }

    override suspend fun loadTransportCalendar(routeCode: String): TransportCalendar {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val days = (0..13).map { offset ->
            val date = today.plus(offset, DateTimeUnit.DAY)
            val isWeekend = date.dayOfWeek.ordinal >= 5
            TransportCalendarDay(
                date = date.toString(),
                active = !isWeekend,
                outward = TransportCalendarTripSeats(availableSeats = if (isWeekend) 0 else (18 - offset).coerceAtLeast(0)),
                returnTrip = TransportCalendarTripSeats(availableSeats = if (isWeekend) 0 else (15 - offset).coerceAtLeast(2)),
            )
        }
        return TransportCalendar(route = TransportRoute(code = routeCode, label = "Navetta $routeCode"), days = days)
    }

    override suspend fun requestTransportSubscription(routeId: String): TransportSubscriptionRecord =
        TransportSubscriptionRecord(id = "SUB-DEMO-$routeId", period = "2026/2027", code = "ABB-DEMO-99")

    override suspend fun loadTransportSubscriptionPdfUrl(subscriptionId: String): String =
        "https://www.unimol.it/"

    override suspend fun loadTransportRequirements(): TransportRequirements =
        TransportRequirements(
            admitted = true,
            isMoliseResident = true,
            studentGender = "M",
            municipalities = listOf(
                TransportMunicipality(1, "Campobasso", "CB"),
                TransportMunicipality(2, "Pesche", "IS"),
                TransportMunicipality(3, "Isernia", "IS"),
                TransportMunicipality(4, "Termoli", "CB"),
                TransportMunicipality(5, "Bojano", "CB"),
            ),
            shuttles = listOf(
                TransportShuttleOption(1, "Campobasso – Pesche"),
                TransportShuttleOption(2, "Isernia – Pesche"),
            ),
            optionalShuttle = TransportShuttleOption(2, "Isernia – Pesche"),
        )

    override suspend fun submitTransportApplication(submission: TransportApplicationSubmission): String = lock.withLock {
        val num = "DOM-DEMO-${(transport?.applicationHistory?.size ?: 0) + 100}"
        val current = transport ?: DemoCatalog.load().transport
        transport = current.copy(
            currentApplication = TransportApplication(
                number = num,
                date = "Oggi",
                status = TransportApplicationStatus.SENT,
                statusDescription = "Inviata (demo)",
                notes = submission.notes,
            ),
        )
        num
    }

    override suspend fun cancelTransportApplication(applicationNumber: String) {
        lock.withLock {
            val current = transport ?: return@withLock
            val existing = current.currentApplication
            transport = current.copy(
                currentApplication = null,
                applicationHistory = if (existing != null) {
                    listOf(existing.copy(status = TransportApplicationStatus.CANCELLED, statusDescription = "Annullata")) + current.applicationHistory
                } else {
                    current.applicationHistory
                },
            )
        }
    }

    override suspend fun loadTransportNotifications(): TransportNotificationsState = lock.withLock {
        TransportNotificationsState(preferences = demoNotificationPreferences, seatAlerts = demoSeatAlerts)
    }

    override suspend fun saveTransportNotificationPreferences(
        preferences: TransportNotificationPreferences,
    ): TransportNotificationPreferences = lock.withLock {
        demoNotificationPreferences = preferences
        preferences
    }

    override suspend fun setTransportSeatAlert(
        routeCode: String,
        date: LocalDate,
        direction: TransportDirection,
        active: Boolean,
    ): List<TransportSeatAlert> = lock.withLock {
        val key = Triple(routeCode, date.toString(), direction)
        demoSeatAlerts = demoSeatAlerts.filterNot { Triple(it.routeCode, it.date, it.direction) == key }
        if (active) {
            demoSeatAlerts = demoSeatAlerts + TransportSeatAlert(routeCode = routeCode, date = date.toString(), direction = direction)
        }
        demoSeatAlerts
    }

    private val demoBooks = listOf(
        LibraryCatalogBook(
            id = "MOL00065117",
            title = "Informatica : arte e mestiere",
            subtitle = "Ceri, Stefano",
            metadata = "1999",
            branches = listOf("Campobasso", "Pesche", "Termoli"),
        ),
        LibraryCatalogBook(
            id = "MOL00371948",
            title = "Informatica giuridica",
            subtitle = "Ziccardi, Giovanni",
            metadata = "2020",
            branches = listOf("Campobasso", "Pesche"),
        ),
        LibraryCatalogBook(
            id = "MOL00453666",
            title = "Principi di sistemi operativi e reti",
            subtitle = "Tanenbaum, Andrew S.",
            metadata = "2022",
            branches = listOf("Pesche"),
        ),
        LibraryCatalogBook(
            id = "MOL00511204",
            title = "Economia aziendale e bilancio",
            subtitle = "Airoldi, Giuseppe",
            metadata = "2021",
            branches = listOf("Campobasso", "Termoli"),
        ),
    )

    override suspend fun searchLibraryBooks(query: String, page: Int): LibraryCatalogPage {
        val q = query.trim().lowercase()
        val matched = demoBooks.filter {
            q.isBlank() || it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
        }
        return LibraryCatalogPage(query = query, books = matched, page = page, total = matched.size)
    }

    override suspend fun loadLibraryBook(id: String): LibraryBookDetail {
        val book = demoBooks.firstOrNull { it.id == id } ?: demoBooks.first()
        return LibraryBookDetail(
            id = book.id,
            title = book.title,
            author = book.subtitle,
            year = book.metadata,
            hasAvailableDocument = true,
            branches = book.branches,
            inventory = "D1 1225",
            shelfmark = "PE SL004 CERIS",
            notes = "1 v.",
            description = "${book.title} · ${book.subtitle} (${book.metadata}). Copia disponibile presso le sedi d'Ateneo.",
            actions = listOf(
                LibraryBookCopyAction(
                    actionId = "demo-act-${book.id}-MOLBU",
                    label = "Richiesta di prestito",
                    libraryCode = "MOLBU",
                    branchName = "Biblioteca di Ateneo · Campobasso",
                    movementType = "RPE",
                ),
                LibraryBookCopyAction(
                    actionId = "demo-act-${book.id}-MOLBA",
                    label = "Richiesta di prestito",
                    libraryCode = "MOLBA",
                    branchName = "Biblioteca di Ateneo · Pesche",
                    movementType = "RPE",
                ),
            ),
        )
    }

    override suspend fun prepareLibraryBookRequest(bookId: String, actionId: String): LibraryBookLoanDraft {
        val book = demoBooks.firstOrNull { it.id == bookId } ?: demoBooks.first()
        val branch = if (actionId.endsWith("MOLBA")) "Pesche" else "Campobasso"
        pendingDraftBookTitle = book.title
        return LibraryBookLoanDraft(
            draftId = "demo-draft-${demoMovements.size + 1}",
            description = "${book.title} — Richiesta di prestito ($branch)",
        )
    }

    override suspend fun confirmLibraryBookRequest(draftId: String): LibraryLoanSubmissionResult {
        lock.withLock {
            val idx = demoMovements.size + 1
            demoMovements = demoMovements + LibraryMovementItem(
                id = "demo-mov-$idx",
                title = pendingDraftBookTitle.ifBlank { "Documento biblioteca" },
                detail = "Biblioteca Campobasso · Richiesta registrata (modalità demo)",
                branchName = "Campobasso",
                canCancel = true,
                canRenew = false,
                actionToken = "demo-mov-token-$idx",
            )
        }
        return LibraryLoanSubmissionResult(description = feedback(), requiresVerification = true)
    }

    override suspend fun loadLibraryMovements(forceRefresh: Boolean): List<LibraryMovementItem> =
        lock.withLock { demoMovements }

    override suspend fun cancelLibraryMovement(movementToken: String) {
        lock.withLock {
            demoMovements = demoMovements.filterNot { it.actionToken == movementToken }
        }
    }

    override suspend fun renewLibraryMovement(movementToken: String): String = feedback()

    override suspend fun loadLibraryBookingOverview(): LibraryBookingOverview = lock.withLock {
        LibraryBookingOverview(
            contextId = "demo-ctx",
            types = listOf(
                LibraryBookingOption("study", "Posto sala studio"),
                LibraryBookingOption("pickup", "Appuntamento ritiro prestito"),
            ),
            bookings = demoSpaceBookings,
        )
    }

    override suspend fun loadLibraryResourceSelection(contextId: String, typeId: String): LibrarySpaceSelection =
        if (typeId == "study") {
            LibrarySpaceSelection(
                owners = listOf(
                    LibraryBookingOption("MOLBU", "Campobasso · Sede Centrale"),
                    LibraryBookingOption("MOLBA", "Pesche · Scienze"),
                ),
                resources = listOf(
                    LibraryBookingOption("cb-sala-1", "Sala Lettura Piano 1"),
                    LibraryBookingOption("cb-sala-pc", "Postazione multimediale"),
                ),
            )
        } else {
            LibrarySpaceSelection(
                owners = emptyList(),
                resources = listOf(LibraryBookingOption("desk-cb", "Sportello prestiti Campobasso")),
            )
        }

    override suspend fun loadLibraryResourcesForOwner(ownerId: String): List<LibraryBookingOption> =
        if (ownerId == "MOLBA") {
            listOf(LibraryBookingOption("pe-sala-1", "Sala Studio Pesche"))
        } else {
            listOf(
                LibraryBookingOption("cb-sala-1", "Sala Lettura Piano 1"),
                LibraryBookingOption("cb-sala-pc", "Postazione multimediale"),
            )
        }

    override suspend fun loadLibraryCalendar(
        contextId: String,
        resourceId: String,
        fromDate: LocalDate?,
        toDate: LocalDate?,
    ): LibrarySpaceCalendar = LibrarySpaceCalendar(
        calendarId = "demo-cal-$resourceId",
        resourceId = resourceId,
        page = 1,
        description = "Disponibilità simulata",
        slots = listOf(
            LibrarySpaceSlot(
                slotId = "slot-1",
                label = "1",
                timeLabel = "09:00 – 13:00",
                description = "21/11/2026 09:00 - 13:00 · 14 posti",
                dateLabel = "21/11/2026",
                seatsLabel = "14 / 20 posti",
                requiresDeviceAddress = false,
            ),
            LibrarySpaceSlot(
                slotId = "slot-2",
                label = "1",
                timeLabel = "14:00 – 18:00",
                description = "21/11/2026 14:00 - 18:00 · 9 posti",
                dateLabel = "21/11/2026",
                seatsLabel = "9 / 20 posti",
                requiresDeviceAddress = false,
            ),
        ),
    )

    override suspend fun loadLibraryCalendarPage(calendarId: String, page: Int): LibrarySpaceCalendar =
        loadLibraryCalendar("demo-ctx", calendarId.removePrefix("demo-cal-"), null, null).copy(page = page)

    override suspend fun bookLibrarySpace(
        calendarId: String,
        slotIds: List<String>,
        note: String,
        deviceAddresses: Map<String, String>,
    ): LibrarySpaceBookingOutcome {
        lock.withLock {
            val idx = demoSpaceBookings.size + 1
            demoSpaceBookings = demoSpaceBookings + LibrarySpaceBooking(
                id = "demo-space-$idx",
                title = "Prenotazione dimostrativa",
                description = "Prenotazione dimostrativa (${slotIds.size} fasce)",
                dateLabel = "21/11/2026",
                timeLabel = "09:00 – 13:00",
                canCancel = true,
                bookingToken = "demo-space-token-$idx",
            )
        }
        return LibrarySpaceBookingOutcome(confirmed = true, serverCode = 1)
    }

    override suspend fun cancelLibrarySpaceBooking(bookingToken: String) {
        lock.withLock {
            demoSpaceBookings = demoSpaceBookings.filterNot { it.bookingToken == bookingToken }
        }
    }
}
