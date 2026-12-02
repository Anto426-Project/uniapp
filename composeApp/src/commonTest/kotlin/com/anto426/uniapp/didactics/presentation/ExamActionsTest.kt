package com.anto426.uniapp.didactics.presentation

import androidx.lifecycle.ViewModelStore
import com.anto426.uniapp.data.FakeUniAppDataSource
import com.anto426.uniapp.data.contract.calendarUrlOrNull
import com.anto426.uniapp.data.contract.findPendingSurveyForRound
import com.anto426.uniapp.data.contract.stableUiId
import com.anto426.uniapp.feedback.runtime.AppToastMessage
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.testing.ResourceTest
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.SurveyCourse
import io.ktor.http.Url
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.getString
import uniapp.composeapp.generated.resources.Res
import uniapp.composeapp.generated.resources.ui_exam_calendar_date_missing
import uniapp.composeapp.generated.resources.ui_exam_survey_required_error
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ExamActionsTest : ResourceTest() {
    private fun round(date: String = "20/09/2026 09:30", booked: Boolean = true) =
        ExamRound("Analisi & geometria", date, "Aula A & B", 20, true, booked,
            appId = "1", adId = "42", cdsId = "10", notes = "Portare il documento")

    @Test
    fun calendarDraftUsesUniversityTimeAndEncodesText() {
        val url = Url(assertNotNull(round().calendarUrlOrNull()))
        assertEquals("TEMPLATE", url.parameters["action"])
        assertEquals("20260920T073000Z/20260920T083000Z", url.parameters["dates"])
        assertEquals("Analisi & geometria", url.parameters["text"])
        assertEquals("Aula A & B", url.parameters["location"])
        assertEquals("Europe/Rome", url.parameters["ctz"])
        assertEquals("20260120T083000Z/20260120T093000Z", Url(round("20/01/2026 09:30").calendarUrlOrNull()!!).parameters["dates"])
        assertEquals("20260920T073000Z/20260920T083000Z", Url(round("2026-09-20T09:30:00+02:00").calendarUrlOrNull()!!).parameters["dates"])
    }

    @Test
    fun missingTimeCreatesAnAllDayDraftWhileInvalidDatesAndUnbookedRoundsAreRejected() {
        assertEquals("20261231/20270101", Url(round("31/12/2026").calendarUrlOrNull()!!).parameters["dates"])
        assertNull(round("data da definire").calendarUrlOrNull())
        assertNull(round("20/09/2026 99:99").calendarUrlOrNull())
        assertNull(round(booked = false).calendarUrlOrNull())
    }

    @Test
    fun bookingUsesSelectedCourseAndARefreshCannotUnlockAnOngoingMutation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val rounds = listOf(round(booked = false), round(booked = false).copy(adId = "43", courseName = "Fisica"))
            val finish = CompletableDeferred<Unit>()
            val booked = mutableListOf<ExamRound>()
            val messages = Channel<AppToastMessage>(Channel.UNLIMITED)
            val source = object : FakeUniAppDataSource() {
                override suspend fun loadExamRounds(forceRefresh: Boolean) = rounds
                override suspend fun bookExamRound(round: ExamRound): String {
                    booked += round
                    finish.await()
                    error("appello ancora non prenotabile")
                }
            }
            val vm = ExamsViewModel(source, AppToastSink { messages.trySend(it) }, today = { LocalDate(2026, 9, 10) })
            store.put("exams", vm)
            vm.uiState.first { it.exams.size == rounds.size }
            assertEquals(2, vm.uiState.value.exams.map { it.id }.distinct().size)
            val selected = rounds[1].stableUiId()
            vm.toggleBooking(selected)
            vm.toggleBooking(selected)
            runCurrent()
            assertEquals(listOf(rounds[1]), booked)
            vm.refresh(force = true)
            runCurrent()
            assertEquals(selected, vm.uiState.value.mutatingExamId)
            vm.toggleBooking(rounds[0].stableUiId())
            runCurrent()
            assertEquals(1, booked.size)
            finish.complete(Unit)
            // Resource loading may resume on a real IO dispatcher, outside runCurrent's scheduler.
            assertEquals("appello ancora non prenotabile", messages.receive().resolveText())
            vm.uiState.first { it.mutatingExamId == null }
            assertTrue(messages.tryReceive().isFailure)
            assertFalse(vm.uiState.value.exams.any { it.isBooked })
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    @Test
    fun calendarActionOpensSelectedBookedExamAndReportsMissingDate() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val booked = round()
            val undated = round("data da definire").copy(adId = "43")
            val errors = Channel<AppToastMessage>(Channel.UNLIMITED)
            val source = object : FakeUniAppDataSource() {
                override suspend fun loadExamRounds(forceRefresh: Boolean) = listOf(booked, undated)
            }
            val vm = ExamsViewModel(source, AppToastSink { errors.trySend(it) }, today = { LocalDate(2026, 9, 10) })
            store.put("exams", vm)
            vm.uiState.first { it.exams.size == 2 }
            val opened = mutableListOf<String>()
            vm.openCalendar(booked.stableUiId()) { opened += it }
            vm.openCalendar(undated.stableUiId()) { opened += it }
            val missingDateMessage = errors.receive().resolveText()
            assertEquals(getString(Res.string.ui_exam_calendar_date_missing), missingDateMessage)
            assertEquals(listOf(booked.calendarUrlOrNull()), opened)
            assertTrue(errors.tryReceive().isFailure)
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    @Test
    fun incompleteSurveyDisablesBookingAndBlocksBookingAttemptWhileCancellationRemainsAllowed() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val blockedRound = round(booked = false).copy(adId = "50", adsceId = "500", courseName = "Algoritmi")
            val completedSurveyRound = round(booked = false).copy(adId = "51", adsceId = "501", courseName = "Basi di dati")
            val unavailableSurveyRound = round(booked = false).copy(adId = "52", adsceId = "502", courseName = "Reti")
            val noSurveyRound = round(booked = false).copy(adId = "53", adsceId = "503", courseName = "Fisica")
            val bookedWithPendingSurvey = round(booked = true).copy(adId = "54", adsceId = "504", courseName = "Sicurezza")

            val surveys = listOf(
                SurveyCourse(courseId = "500", title = "Algoritmi", tagList = "TAG500", completed = false, enabled = true),
                SurveyCourse(courseId = "501", title = "Basi di dati", tagList = "TAG501", completed = true, enabled = true),
                SurveyCourse(courseId = "502", title = "Reti", tagList = "TAG502", completed = false, enabled = false),
                SurveyCourse(courseId = "504", title = "Sicurezza", tagList = "TAG504", completed = false, enabled = true),
            )
            val bookedCalls = mutableListOf<ExamRound>()
            val cancelledCalls = mutableListOf<ExamRound>()
            val messages = Channel<AppToastMessage>(Channel.UNLIMITED)
            val source = object : FakeUniAppDataSource() {
                override suspend fun loadExamRounds(forceRefresh: Boolean) = listOf(
                    blockedRound,
                    completedSurveyRound,
                    unavailableSurveyRound,
                    noSurveyRound,
                    bookedWithPendingSurvey,
                )
                override suspend fun loadSurveyCourses(forceRefresh: Boolean) = surveys
                override suspend fun bookExamRound(round: ExamRound): String {
                    bookedCalls += round
                    return "OK"
                }
                override suspend fun cancelExamRound(round: ExamRound): String {
                    cancelledCalls += round
                    return "Annullato"
                }
            }

            val vm = ExamsViewModel(source, AppToastSink { messages.trySend(it) }, today = { LocalDate(2026, 9, 10) })
            store.put("exams-survey", vm)
            vm.uiState.first { it.exams.size == 5 }

            val byId = vm.uiState.value.exams.associateBy { it.id }
            val blockedSession = assertNotNull(byId[blockedRound.stableUiId()])
            assertFalse(blockedSession.canBook)
            assertTrue(blockedSession.isSurveyPending)
            assertEquals("500", blockedSession.pendingSurveyCourseId)
            assertEquals("TAG500", blockedSession.pendingSurveyTagList)

            assertTrue(assertNotNull(byId[completedSurveyRound.stableUiId()]).canBook)
            assertFalse(assertNotNull(byId[completedSurveyRound.stableUiId()]).isSurveyPending)
            assertTrue(assertNotNull(byId[unavailableSurveyRound.stableUiId()]).canBook)
            assertFalse(assertNotNull(byId[unavailableSurveyRound.stableUiId()]).isSurveyPending)
            assertTrue(assertNotNull(byId[noSurveyRound.stableUiId()]).canBook)

            val alreadyBookedSession = assertNotNull(byId[bookedWithPendingSurvey.stableUiId()])
            assertTrue(alreadyBookedSession.isBooked)
            assertFalse(alreadyBookedSession.isSurveyPending)

            vm.toggleBooking(blockedRound.stableUiId())
            assertEquals(getString(Res.string.ui_exam_survey_required_error), messages.receive().resolveText())
            vm.uiState.first { it.mutatingExamId == null }
            assertTrue(bookedCalls.isEmpty())

            vm.toggleBooking(bookedWithPendingSurvey.stableUiId())
            assertEquals("Annullato", messages.receive().resolveText())
            vm.uiState.first { it.mutatingExamId == null }
            assertEquals(listOf(bookedWithPendingSurvey), cancelledCalls)
        } finally { store.clear(); Dispatchers.resetMain() }
    }

    @Test
    fun surveyMatchingHandlesMultiModuleCoursesAndDistinctNumericCourseIds() {
        val multiModuleRound = round(booked = false).copy(adId = "70", adsceId = "777", courseName = "Sistemi Operativi")
        val partialModules = listOf(
            SurveyCourse(courseId = "777", title = "Sistemi Operativi - Modulo A", tagList = "TAG_A", completed = true, enabled = true),
            SurveyCourse(courseId = "777", title = "Sistemi Operativi - Modulo B", tagList = "TAG_B", completed = false, enabled = true),
        )
        assertEquals("TAG_B", findPendingSurveyForRound(multiModuleRound, partialModules)?.tagList)
        assertNull(findPendingSurveyForRound(multiModuleRound, partialModules.map { it.copy(completed = true) }))

        val noIdRound = round(booked = false).copy(adId = null, adsceId = null, courseName = "Sistemi Operativi")
        assertEquals("TAG_B", findPendingSurveyForRound(noIdRound, partialModules)?.tagList)

        val differentNumericCourseRound = round(booked = false).copy(adId = "80", adsceId = "888", courseName = "Sistemi Operativi")
        assertNull(findPendingSurveyForRound(differentNumericCourseRound, partialModules))
    }

    @Test
    fun examsViewModelStillRendersExamsIfSurveyLoadingFails() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val openRound = round(booked = false)
            val source = object : FakeUniAppDataSource() {
                override suspend fun loadExamRounds(forceRefresh: Boolean) = listOf(openRound)
                override suspend fun loadSurveyCourses(forceRefresh: Boolean): List<SurveyCourse> =
                    error("survey service down")
            }
            val vm = ExamsViewModel(source, today = { LocalDate(2026, 9, 10) })
            store.put("exams-survey-error", vm)
            val state = vm.uiState.first { it.exams.size == 1 }
            assertNull(state.errorMessage)
            assertTrue(state.exams.single().canBook)
        } finally { store.clear(); Dispatchers.resetMain() }
    }
}
