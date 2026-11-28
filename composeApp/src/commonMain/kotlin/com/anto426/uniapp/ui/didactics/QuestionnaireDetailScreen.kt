package com.anto426.uniapp.ui.didactics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.itemsIndexed
import com.kyant.shapes.RoundedRectangle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.uniapp.didactics.presentation.QuestionnaireDetailUiState
import com.anto426.uniapp.didactics.presentation.QuestionnaireStep
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenLazyColumn
import com.anto426.uniapp.ui.components.layout.uniListEntranceOrder
import com.anto426.uniapp.ui.didactics.components.SurveyQuestionCard

import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun QuestionnaireDetailScreen(
    uiState: QuestionnaireDetailUiState,
    onAnswerSelected: (String, String, Boolean) -> Unit,
    onFreeTextChanged: (String, String) -> Unit,
    onSubmit: () -> Unit,
) {
    val questions = androidx.compose.runtime.remember(uiState.survey) {
        uiState.survey?.pages.orEmpty().flatMap { page -> page.questions }
    }
    UniScreenLazyColumn {
        item(key = "survey-progress", contentType = "survey-progress") {
            LiquidCard(
                shape = RoundedRectangle(24.dp),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(uiState.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(Res.string.ui_questionnaires_progress, uiState.answeredQuestions, uiState.totalQuestions),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidLinearProgressIndicator(progress = uiState.progress)
                }
            }
        }

        itemsIndexed(
            items = questions,
            key = { index, question -> "${question.pageId}|${question.questionId}|$index" },
            contentType = { _, _ -> "survey-question" },
        ) { index, question ->
            UniAnimatedEntrance(order = uniListEntranceOrder(index, offset = 1)) {
                SurveyQuestionCard(
                    index = index,
                    question = question,
                    selectedAnswers = uiState.selectedAnswers[question.questionId].orEmpty(),
                    freeText = uiState.freeTextAnswers[question.questionId].orEmpty(),
                    onAnswerSelected = onAnswerSelected,
                    onFreeTextChanged = onFreeTextChanged,
                )
            }
        }

        item(key = "survey-submit", contentType = "survey-submit") {
            UniAnimatedEntrance(order = 0) {
                LiquidButton(
                    text = when {
                        uiState.submitted -> stringResource(Res.string.ui_questionnaire_submitted)
                        uiState.step == QuestionnaireStep.FIRST_QUESTION -> stringResource(Res.string.ui_questionnaire_continue)
                        else -> stringResource(Res.string.ui_questionnaire_submit)
                    },
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !uiState.submitted,
                    isLoading = uiState.isSubmitting,
                )
            }
        }
    }
}
