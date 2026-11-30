package com.anto426.uniapp.didactics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.contract.QuestionnaireForm
import com.anto426.uniapp.data.contract.toQuestionnaireForm
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.feedback.runtime.warning
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefresh
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.anto426.uniapp.localization.readAppString
import uniapp.composeapp.generated.resources.*

enum class QuestionnaireStep {
    FIRST_QUESTION,
    QUESTIONS,
}

data class QuestionnaireDetailUiState(
    val title: String,
    val survey: QuestionnaireForm? = null,
    val step: QuestionnaireStep = QuestionnaireStep.FIRST_QUESTION,
    val selectedAnswers: Map<String, Set<String>> = emptyMap(),
    val freeTextAnswers: Map<String, String> = emptyMap(),
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val submitted: Boolean = false,
) {
    val answeredQuestions: Int
        get() = selectedAnswers.count { it.value.isNotEmpty() }

    val totalQuestions: Int
        get() = survey?.pages?.sumOf { it.questions.size } ?: 0

    val progress: Float
        get() = if (totalQuestions == 0) 0f else answeredQuestions.toFloat() / totalQuestions
}

class QuestionnaireDetailViewModel(
    private val courseId: String,
    private val tagList: String,
    title: String,
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(QuestionnaireDetailUiState(title = title))
    val uiState: StateFlow<QuestionnaireDetailUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            mutableUiState.update {
                it.copy(
                    loadState = it.loadState.onRefresh(),
                    errorMessage = null,
                )
            }
            try {
                val survey = dataSource.loadSurveyFirstPage(courseId, tagList).toQuestionnaireForm()
                mutableUiState.update {
                    it.copy(
                        survey = survey,
                        step = QuestionnaireStep.FIRST_QUESTION,
                        selectedAnswers = emptyMap(),
                        freeTextAnswers = emptyMap(),
                        submitted = false,
                        isSubmitting = false,
                        loadState = if (survey.pages.any { page -> page.questions.isNotEmpty() }) {
                            FeatureLoadState.Content
                        } else {
                            FeatureLoadState.Empty
                        },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mutableUiState.update {
                    it.copy(
                        loadState = it.loadState.onRefreshFailure(),
                        errorMessage = error.userMessage { readAppString(Res.string.msg_impossibile_caricare_il_questionario) },
                    )
                }
            }
        }
    }

    fun selectAnswer(questionId: String, answerId: String, multipleChoice: Boolean) {
        mutableUiState.update { state ->
            val selections = state.selectedAnswers.toMutableMap()
            val current = selections[questionId].orEmpty()
            val updatedSelection =
                if (multipleChoice) {
                    current.toMutableSet().apply {
                        if (!add(answerId)) remove(answerId)
                    }
                } else {
                    setOf(answerId)
                }
            if (updatedSelection.isEmpty()) {
                selections.remove(questionId)
            } else {
                selections[questionId] = updatedSelection
            }
            val question = state.survey?.pages
                ?.asSequence()
                ?.flatMap { it.questions.asSequence() }
                ?.firstOrNull { it.questionId == questionId }
            val hasOpenTextOptions = question?.answers?.any { it.freeText } == true
            val keepsOpenText = !hasOpenTextOptions ||
                question.answers.any { it.freeText && it.answerId in updatedSelection }
            val updatedFreeText = if (keepsOpenText) {
                state.freeTextAnswers
            } else {
                state.freeTextAnswers - questionId
            }
            state.copy(
                selectedAnswers = selections,
                freeTextAnswers = updatedFreeText,
            )
        }
    }

    fun updateFreeText(questionId: String, value: String) {
        mutableUiState.update { state ->
            val question = state.survey?.pages
                ?.asSequence()
                ?.flatMap { it.questions.asSequence() }
                ?.firstOrNull { it.questionId == questionId }
            val hasOpenTextOptions = question?.answers?.any { it.freeText } == true
            val selected = state.selectedAnswers[questionId].orEmpty()
            if (hasOpenTextOptions && question.answers.none { it.freeText && it.answerId in selected }) {
                return@update state
            }
            state.copy(
                freeTextAnswers = state.freeTextAnswers + (questionId to value),
            )
        }
    }

    fun submit() {
        val state = mutableUiState.value
        if (state.isSubmitting || state.submitted) return
        val survey = state.survey ?: return
        val missingRequired =
            survey.pages.flatMap { it.questions }.any { question ->
                question.required && state.selectedAnswers[question.questionId].isNullOrEmpty()
            }
        if (missingRequired) {
            toastSink.warning(Res.string.msg_survey_answer_required)
            return
        }

        viewModelScope.launch {
            mutableUiState.update { it.copy(isSubmitting = true) }
            try {
                if (state.step == QuestionnaireStep.FIRST_QUESTION) {
                    val nextForm = repository.didactics.loadQuestionnairePages(
                        courseId = courseId,
                        form = survey,
                        selectedAnswers = state.selectedAnswers,
                        freeTextAnswers = state.freeTextAnswers,
                    ).withOptionalLastQuestion()
                    mutableUiState.update {
                        it.copy(
                            survey = nextForm,
                            step = QuestionnaireStep.QUESTIONS,
                            selectedAnswers = emptyMap(),
                            freeTextAnswers = emptyMap(),
                            isSubmitting = false,
                            loadState = if (nextForm.pages.any { page -> page.questions.isNotEmpty() }) {
                                FeatureLoadState.Content
                            } else {
                                FeatureLoadState.Empty
                            },
                        )
                    }
                } else {
                    val message = repository.didactics.submitQuestionnaire(
                        courseId = courseId,
                        form = survey,
                        selectedAnswers = state.selectedAnswers,
                        freeTextAnswers = state.freeTextAnswers,
                    )
                    mutableUiState.update { it.copy(isSubmitting = false, submitted = true) }
                    toastSink.success(message)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val message = error.userMessage { readAppString(Res.string.msg_impossibile_salvare_il_questionario) }
                mutableUiState.update { it.copy(isSubmitting = false) }
                toastSink.error(message)
            }
        }
    }
}

private fun QuestionnaireForm.withOptionalLastQuestion(): QuestionnaireForm {
    val totalQuestions = pages.sumOf { it.questions.size }
    if (totalQuestions <= 1) return this
    val lastNonEmptyPageIndex = pages.indexOfLast { it.questions.isNotEmpty() }
    if (lastNonEmptyPageIndex < 0) return this
    return copy(
        pages = pages.mapIndexed { pageIndex, page ->
            if (pageIndex != lastNonEmptyPageIndex) {
                page
            } else {
                val lastQuestionIndex = page.questions.lastIndex
                page.copy(
                    questions = page.questions.mapIndexed { qIndex, question ->
                        if (qIndex == lastQuestionIndex) question.copy(required = false) else question
                    },
                )
            }
        },
    )
}
