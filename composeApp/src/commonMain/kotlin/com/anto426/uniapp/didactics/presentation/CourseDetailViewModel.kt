package com.anto426.uniapp.didactics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.contract.ContactData
import com.anto426.uniapp.data.contract.CourseExamStatistics
import com.anto426.uniapp.data.contract.ExamSession
import com.anto426.uniapp.data.contract.StudyCourse
import com.anto426.uniapp.data.courseDetailContract
import com.anto426.uniapp.data.observeIn
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.getString
import uniapp.composeapp.generated.resources.*

data class CourseDetailUiState(
    val course: StudyCourse? = null,
    val professorContact: ContactData? = null,
    val examRounds: List<ExamSession> = emptyList(),
    val statistics: CourseExamStatistics? = null,
    val isExamsLoading: Boolean = false,
    val isStatisticsLoading: Boolean = false,
    val mutatingExamId: String? = null,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
)

class CourseDetailViewModel(
    private val courseId: String,
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(CourseDetailUiState())
    val uiState: StateFlow<CourseDetailUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private val sharedData = repository.engine
    private val syllabusDataset = UniDatasets.syllabus(courseId)
    private val dataRequests = listOf(
        syllabusDataset,
        UniDatasets.StudyPlan,
        UniDatasets.Career,
        UniDatasets.Contacts,
        UniDatasets.Exams,
        UniDatasets.Surveys,
        UniDatasets.ExamStatistics,
    )
    private val dataObservation = sharedData.observeIn(
        scope = viewModelScope,
        requests = dataRequests,
        partial = true,
        subscriptions = mutableUiState.subscriptionCount,
    ) { snapshot ->
        val syllabusState = snapshot.state(syllabusDataset)
        if (syllabusState.value == null) {
            syllabusState.error?.let { error ->
                mutableUiState.value = mutableUiState.value.copy(
                    loadState = mutableUiState.value.loadState.onRefreshFailure(),
                    errorMessage = error.userMessage { getString(Res.string.msg_impossibile_caricare_il_corso) },
                )
            }
            return@observeIn
        }
        try {
            val detail = snapshot.courseDetailContract(courseId, today = today())
            val examsState = snapshot.state(UniDatasets.Exams)
            val statsState = snapshot.state(UniDatasets.ExamStatistics)
            mutableUiState.value = mutableUiState.value.copy(
                course = detail.course,
                professorContact = detail.professorContact,
                examRounds = detail.examRounds,
                statistics = detail.statistics,
                isExamsLoading = examsState.refreshing && examsState.value == null,
                isStatisticsLoading = statsState.refreshing && statsState.value == null,
                loadState = FeatureLoadState.Content,
                errorMessage = null,
            )
            syllabusState.error?.let { throw it }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableUiState.value = mutableUiState.value.copy(
                loadState = mutableUiState.value.loadState.onRefreshFailure(),
                errorMessage = error.userMessage { getString(Res.string.msg_impossibile_caricare_il_corso) },
            )
        }
    }

    fun refresh(force: Boolean = false) {
        repository.didactics.refresh(dataRequests, force)
    }

    fun toggleBooking(examId: String) {
        if (mutableUiState.value.mutatingExamId != null) return
        val session = mutableUiState.value.examRounds.firstOrNull { it.id == examId } ?: return
        mutableUiState.value = mutableUiState.value.copy(mutatingExamId = examId)
        viewModelScope.launch {
            try {
                if (!session.isBooked && !session.canBook) {
                    val errorRes = if (session.isSurveyPending && !session.isBookingFuture && !session.isBookingClosed) {
                        Res.string.ui_exam_survey_required_error
                    } else {
                        Res.string.ui_exam_not_yet_bookable
                    }
                    toastSink.error(errorRes)
                    return@launch
                }
                val message = repository.didactics.toggleExamBooking(examId, today())
                toastSink.success(message)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val message = error.userMessage { readAppString(Res.string.msg_operazione_sull_appello_non_riuscita) }
                toastSink.error(message)
            } finally {
                mutableUiState.value = mutableUiState.value.copy(mutatingExamId = null)
            }
        }
    }

    fun openCalendar(examId: String, openUrl: (String) -> Unit) {
        val url = mutableUiState.value.examRounds.firstOrNull { it.id == examId }?.calendarUrl
        viewModelScope.launch {
            if (url == null) {
                toastSink.error(Res.string.ui_exam_calendar_date_missing)
                return@launch
            }
            try {
                openUrl(url)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                toastSink.error(Res.string.ui_exam_calendar_open_failed)
            }
        }
    }
}
