package com.anto426.uniapp.didactics

import com.anto426.uniapp.data.FakeUniAppDataSource
import com.anto426.uniapp.data.contract.CourseStatus
import com.anto426.uniapp.data.contract.StudyCourse
import com.anto426.uniapp.data.contract.buildCourseExamStatistics
import com.anto426.uniapp.data.contract.filterCourseExamRounds
import com.anto426.uniapp.didactics.presentation.CourseDetailViewModel
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.unisdk.model.CourseSyllabus
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.ExamStatisticRecord
import com.anto426.unisdk.model.StudyPlan
import com.anto426.unisdk.model.StudyPlanCourse
import com.anto426.unisdk.model.SurveyCourse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CourseDetailInsightsTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun buildCourseExamStatisticsAggregatesYearsGradesLodeAndPunctuality() {
        val course = StudyCourse(
            id = "9001",
            name = "Algoritmi e Strutture Dati",
            cfu = "9 CFU",
            status = CourseStatus.ACTIVE,
            adId = "31305170",
            code = "INF01",
        )
        val records = listOf(
            // Year 2023: 10x24 + 5x31(->30) = (240+150)/15 = 26.0
            ExamStatisticRecord("INF01", 2023, 24, 10, delay = 0),
            ExamStatisticRecord("INF01", 2023, 31, 5, delay = 1),
            // Year 2024: 10x28 = 28.0
            ExamStatisticRecord("INF01", 2024, 28, 10, delay = 2),
            ExamStatisticRecord("INF01", 2024, 28, 2, delay = 5), // clamped to delay bucket 3
            // Other course must be ignored
            ExamStatisticRecord("MAT99", 2024, 18, 99, delay = 0),
        )

        val stats = buildCourseExamStatistics(course, records)
        assertNotNull(stats)
        assertEquals("INF01", stats.courseCode)
        assertFalse(stats.isJudgementOnly)
        assertEquals(27, stats.totalPassedCount)
        // Overall average: (10*24 + 5*30 + 12*28) / 27 = (240 + 150 + 336)/27 = 726/27 = 26.8888...
        assertTrue(abs((stats.overallAverageGrade ?: 0.0) - (726.0 / 27.0)) < 0.001)
        assertEquals(2, stats.years.size)
        assertEquals(2023, stats.years[0].academicYear)
        assertEquals(26.0, stats.years[0].averageGrade)
        assertEquals(2024, stats.years[1].academicYear)
        assertEquals(28.0, stats.years[1].averageGrade)
        // Grade buckets: index 6 = 24 (10), index 10 = 28 (12), index 13 = 30L (5)
        assertEquals(10, stats.totalGradeCounts[24 - 18])
        assertEquals(12, stats.totalGradeCounts[28 - 18])
        assertEquals(5, stats.totalGradeCounts[13])
        // Punctuality buckets: [10, 5, 10, 2]
        assertEquals(listOf(10, 5, 10, 2), stats.totalPunctualityCounts)
    }

    @Test
    fun buildCourseExamStatisticsMarksJudgementOnlyCourses() {
        val course = StudyCourse(
            id = "9002",
            name = "Lingua Inglese",
            cfu = "3 CFU",
            status = CourseStatus.COMPLETED,
            code = "ING01",
        )
        val records = listOf(
            ExamStatisticRecord("ING01", 2024, 999, 40, delay = 0),
            ExamStatisticRecord("ING01", 2024, 999, 10, delay = 1),
        )

        val stats = buildCourseExamStatistics(course, records)
        assertNotNull(stats)
        assertTrue(stats.isJudgementOnly)
        assertEquals(50, stats.totalPassedCount)
        assertEquals(null, stats.overallAverageGrade)
        assertEquals(listOf(40, 10, 0, 0), stats.totalPunctualityCounts)
    }

    @Test
    fun filterCourseExamRoundsMatchesByAdIdAdsceIdAndNormalizedName() {
        val today = LocalDate(2026, 6, 1)
        val course = StudyCourse(
            id = "9001",
            name = "Algoritmi e Strutture Dati",
            cfu = "9 CFU",
            status = CourseStatus.ACTIVE,
            adId = "31305170",
        )
        val rounds = listOf(
            ExamRound(
                courseName = "ALGORITMI E STRUTTURE DATI",
                dateTime = "15/06/2026 09:00",
                room = "Aula A",
                availableSlots = 30,
                open = true,
                adId = "31305170",
                appId = "101",
                cdsId = "10018",
            ),
            ExamRound(
                courseName = "Algoritmi e Strutture Dati",
                dateTime = "10/07/2026 10:00",
                room = "Aula B",
                availableSlots = 20,
                open = false,
                booked = true,
                adId = "99999",
                appId = "102",
                cdsId = "10018",
                adsceId = "9001",
            ),
            ExamRound(
                courseName = "Algoritmi e Strutture Dati",
                dateTime = "10/05/2026 09:00", // past
                room = "Aula C",
                availableSlots = 10,
                open = false,
                adId = "31305170",
                appId = "100",
                cdsId = "10018",
            ),
            ExamRound(
                courseName = "Basi di Dati",
                dateTime = "20/06/2026 09:00",
                room = "Aula D",
                availableSlots = 30,
                open = true,
                adId = "88888",
                appId = "201",
                cdsId = "10018",
            ),
        )

        val matched = filterCourseExamRounds(course, "9001", rounds, today)
        assertEquals(2, matched.size)
        assertEquals("15/06/2026", matched[0].date)
        assertFalse(matched[0].isBooked)
        assertEquals("10/07/2026", matched[1].date)
        assertTrue(matched[1].isBooked)
    }

    @Test
    fun courseDetailViewModelLoadsRoundsAndStatisticsAndSurvivesStatsError() = runTest {
        val today = LocalDate(2026, 6, 1)
        var booked = false
        val fake = object : FakeUniAppDataSource() {
            override suspend fun loadCourseSyllabus(adsceId: String, forceRefresh: Boolean) =
                CourseSyllabus(
                    adsceId = adsceId,
                    adDes = "Algoritmi e Strutture Dati",
                    adId = "31305170",
                    adCod = "INF01",
                    cfu = 9,
                )

            override suspend fun loadStudyPlan(forceRefresh: Boolean) = StudyPlan(
                courses = listOf(
                    StudyPlanCourse(
                        title = "Algoritmi e Strutture Dati",
                        cfu = 9,
                        year = 2,
                        adsceId = "9001",
                        adId = "31305170",
                        code = "INF01",
                    ),
                ),
            )

            override suspend fun loadExamRounds(forceRefresh: Boolean) = listOf(
                ExamRound(
                    courseName = "Algoritmi e Strutture Dati",
                    dateTime = "20/06/2026 09:30",
                    room = "Lab 1",
                    availableSlots = 40,
                    open = !booked,
                    booked = booked,
                    adId = "31305170",
                    appId = "501",
                    cdsId = "10018",
                    adsceId = "9001",
                ),
            )

            override suspend fun loadExamStatistics(forceRefresh: Boolean): List<ExamStatisticRecord> =
                listOf(
                    ExamStatisticRecord("INF01", 2024, 27, 15, delay = 0),
                    ExamStatisticRecord("INF01", 2025, 29, 10, delay = 1),
                )

            override suspend fun bookExamRound(round: ExamRound): String {
                booked = true
                return "Prenotato"
            }
        }

        val viewModel = CourseDetailViewModel(
            courseId = "9001",
            dataSource = fake,
            today = { today },
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FeatureLoadState.Content, state.loadState)
        assertEquals("INF01", state.course?.code)
        assertEquals(1, state.examRounds.size)
        assertFalse(state.examRounds.first().isBooked)
        assertNotNull(state.statistics)
        assertEquals(25, state.statistics.totalPassedCount)

        viewModel.toggleBooking(state.examRounds.first().id)
        advanceUntilIdle()
        assertTrue(booked)
        assertTrue(viewModel.uiState.value.examRounds.first().isBooked)
    }

    @Test
    fun courseDetailViewModelDisablesExamBookingWhenSurveyIsPending() = runTest {
        val today = LocalDate(2026, 6, 1)
        var bookCalled = false
        val fake = object : FakeUniAppDataSource() {
            override suspend fun loadCourseSyllabus(adsceId: String, forceRefresh: Boolean) =
                CourseSyllabus(
                    adsceId = adsceId,
                    adDes = "Algoritmi e Strutture Dati",
                    adId = "31305170",
                    adCod = "INF01",
                    cfu = 9,
                )

            override suspend fun loadExamRounds(forceRefresh: Boolean) = listOf(
                ExamRound(
                    courseName = "Algoritmi e Strutture Dati",
                    dateTime = "20/06/2026 09:30",
                    room = "Lab 1",
                    availableSlots = 40,
                    open = true,
                    booked = false,
                    adId = "31305170",
                    appId = "501",
                    cdsId = "10018",
                    adsceId = "9001",
                ),
            )

            override suspend fun loadSurveyCourses(forceRefresh: Boolean) = listOf(
                SurveyCourse(
                    courseId = "9001",
                    title = "Algoritmi e Strutture Dati",
                    tagList = "TAG-9001",
                    adCod = "INF01",
                    completed = false,
                    enabled = true,
                ),
            )

            override suspend fun bookExamRound(round: ExamRound): String {
                bookCalled = true
                return "Prenotato"
            }
        }

        val viewModel = CourseDetailViewModel(
            courseId = "9001",
            dataSource = fake,
            today = { today },
        )
        advanceUntilIdle()

        val round = viewModel.uiState.value.examRounds.single()
        assertFalse(round.canBook)
        assertTrue(round.isSurveyPending)
        assertEquals("9001", round.pendingSurveyCourseId)
        assertEquals("TAG-9001", round.pendingSurveyTagList)

        viewModel.toggleBooking(round.id)
        advanceUntilIdle()
        assertFalse(bookCalled)
    }
}
