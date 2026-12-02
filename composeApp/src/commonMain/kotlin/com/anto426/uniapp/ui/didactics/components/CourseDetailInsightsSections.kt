package com.anto426.uniapp.ui.didactics.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.charts.barchart.LiquidBarChart
import com.anto426.liquidmonet.components.charts.donutchart.LiquidDonutChart
import com.anto426.liquidmonet.components.charts.linechart.LiquidLineChart
import com.anto426.liquidmonet.components.charts.model.LiquidBarChartStyle
import com.anto426.liquidmonet.components.charts.model.LiquidChartEntry
import com.anto426.liquidmonet.components.charts.model.LiquidDonutChartStyle
import com.anto426.liquidmonet.components.charts.model.LiquidLineChartStyle
import com.anto426.liquidmonet.components.charts.model.LiquidLineSeries
import com.anto426.liquidmonet.components.charts.model.LiquidLineStyle
import com.anto426.liquidmonet.components.charts.model.LiquidPieEntry
import com.anto426.liquidmonet.components.charts.model.formatLiquidChartValue
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.liquidmonet.components.selection.chip.LiquidChip
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.data.contract.CourseExamStatistics
import com.anto426.uniapp.data.contract.ExamSession
import com.anto426.uniapp.ui.components.display.UniInsetGroup
import com.anto426.uniapp.ui.components.display.UniInsetRow
import com.anto426.uniapp.ui.components.items.ExamSessionItem
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniHorizontalChipRow
import com.anto426.uniapp.ui.components.layout.uniListEntranceOrder
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private val GradeBucketLabels = listOf(
    "18", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "29", "30", "30L",
)

@Composable
fun CourseExamRoundsSection(
    examRounds: List<ExamSession>,
    isLoading: Boolean = false,
    mutatingExamId: String? = null,
    onToggleBooking: ((String) -> Unit)? = null,
    onAddToCalendar: ((String) -> Unit)? = null,
    onOpenQuestionnaire: ((ExamSession) -> Unit)? = null,
    onOpenAllExams: (() -> Unit)? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val bookedCount = remember(examRounds) { examRounds.count { it.isBooked } }
    val availableCount = remember(examRounds) { examRounds.size - bookedCount }

    val subtitle = when {
        isLoading && examRounds.isEmpty() -> stringResource(Res.string.ui_loading)
        examRounds.isEmpty() -> stringResource(Res.string.ui_course_exam_rounds_empty)
        bookedCount > 0 && availableCount > 0 -> stringResource(
            Res.string.ui_course_exam_rounds_booked_and_available,
            bookedCount,
            availableCount,
        )
        else -> stringResource(Res.string.ui_professor_rounds_count, examRounds.size)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiquidSectionHeader(
            title = stringResource(Res.string.ui_course_exam_rounds_title),
            subtitle = subtitle,
        )

        when {
            isLoading && examRounds.isEmpty() -> {
                UniInsetGroup(
                    contentPadding = PaddingValues(18.dp),
                    animateEntrance = false,
                ) {
                    LiquidLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            examRounds.isEmpty() -> {
                UniInsetGroup(animateEntrance = false) {
                    UniInsetRow(
                        title = stringResource(Res.string.ui_course_exam_rounds_empty),
                        subtitle = if (onOpenAllExams != null) {
                            stringResource(Res.string.ui_course_exam_rounds_open_all_sub)
                        } else {
                            null
                        },
                        icon = LiquidIcons.Calendar,
                        iconTint = colorScheme.primary,
                        onClick = onOpenAllExams,
                        showDivider = false,
                        titleMaxLines = 2,
                        subtitleMaxLines = 1,
                        trailingContent = if (onOpenAllExams != null) {
                            {
                                LiquidBadge(
                                    text = stringResource(Res.string.ui_course_exam_rounds_open_all),
                                    containerColor = colorScheme.primary.copy(alpha = 0.14f),
                                    contentColor = colorScheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }

            else -> {
                examRounds.forEachIndexed { index, exam ->
                    key("course-exam|${exam.id}|${exam.date}|${exam.time}|$index") {
                        UniAnimatedEntrance(order = uniListEntranceOrder(index, offset = 1)) {
                            ExamSessionItem(
                                exam = exam,
                                isMutating = mutatingExamId != null,
                                onToggleBooking = { onToggleBooking?.invoke(exam.id) },
                                onAddToCalendar = { onAddToCalendar?.invoke(exam.id) },
                                onOpenQuestionnaire = onOpenQuestionnaire?.let { open -> { open(exam) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CourseExamStatisticsSection(
    statistics: CourseExamStatistics?,
    isLoading: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors

    val subtitle = when {
        isLoading && statistics == null -> stringResource(Res.string.ui_course_stats_loading)
        statistics != null -> stringResource(Res.string.ui_course_stats_subtitle, statistics.totalPassedCount)
        else -> stringResource(Res.string.ui_course_stats_empty)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LiquidSectionHeader(
            title = stringResource(Res.string.ui_course_stats_title),
            subtitle = subtitle,
        )

        when {
            isLoading && statistics == null -> {
                UniInsetGroup(
                    contentPadding = PaddingValues(18.dp),
                    animateEntrance = false,
                ) {
                    LiquidLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            statistics == null -> {
                UniInsetGroup(animateEntrance = false) {
                    UniInsetRow(
                        title = stringResource(Res.string.ui_course_stats_empty),
                        icon = LiquidIcons.Analytics,
                        iconTint = colorScheme.onSurfaceVariant,
                        showDivider = false,
                        titleMaxLines = 2,
                    )
                }
            }

            else -> {
                val totalPunctuality = statistics.totalPunctualityCounts.sum().coerceAtLeast(1)
                val onTimePercent = ((statistics.totalPunctualityCounts.getOrElse(0) { 0 }.toFloat() / totalPunctuality) * 100f)
                    .roundToInt()
                    .coerceIn(0, 100)

                // 1. KPI Summary Strip
                UniInsetGroup(
                    contentPadding = PaddingValues(18.dp),
                    animateEntrance = false,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!statistics.isJudgementOnly && statistics.overallAverageGrade != null) {
                            GradesCompactStat(
                                value = gradeMetric(statistics.overallAverageGrade),
                                label = stringResource(Res.string.ui_course_stats_historical_average),
                                valueColor = colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            GradesVerticalHairline()
                            GradesCompactStat(
                                value = statistics.totalPassedCount.toString(),
                                label = stringResource(Res.string.ui_course_stats_passed_total),
                                valueColor = colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            GradesVerticalHairline()
                            GradesCompactStat(
                                value = "$onTimePercent%",
                                label = stringResource(Res.string.ui_course_stats_on_time),
                                valueColor = glassColors.success,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            GradesCompactStat(
                                value = statistics.totalPassedCount.toString(),
                                label = stringResource(Res.string.ui_course_stats_passed_total),
                                valueColor = colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            GradesVerticalHairline()
                            GradesCompactStat(
                                value = "$onTimePercent%",
                                label = stringResource(Res.string.ui_course_stats_on_time),
                                valueColor = glassColors.success,
                                modifier = Modifier.weight(1f),
                            )
                            GradesVerticalHairline()
                            GradesCompactStat(
                                value = statistics.years.size.toString(),
                                label = stringResource(Res.string.ui_course_stats_years_tracked),
                                valueColor = colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 2. Average by Academic Year (only for numeric-grade courses)
                if (!statistics.isJudgementOnly) {
                    val gradedYears = remember(statistics.years) {
                        statistics.years.filter { it.averageGrade != null }
                    }
                    if (gradedYears.isNotEmpty()) {
                        CourseAverageByYearBlock(gradedYears = gradedYears)
                    }

                    // 3. Grade Distribution 18..30L with Year Selector
                    CourseGradeDistributionBlock(statistics = statistics)
                }

                // 4. Passing Punctuality Breakdown (all courses, numeric and judgement)
                CoursePunctualityBlock(statistics = statistics)
            }
        }
    }
}

@Composable
private fun CourseAverageByYearBlock(
    gradedYears: List<com.anto426.uniapp.data.contract.CourseExamYearStats>,
) {
    val colorScheme = MaterialTheme.colorScheme
    val seriesLabel = stringResource(Res.string.ui_course_stats_historical_average)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(Res.string.ui_course_stats_average_by_year),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )

        if (gradedYears.size >= 2) {
            val entries = remember(gradedYears) {
                gradedYears.map { year ->
                    LiquidChartEntry(
                        label = year.academicYearLabel,
                        value = (year.averageGrade ?: 18.0).toFloat(),
                    )
                }
            }
            val minVal = remember(entries) {
                ((entries.minOfOrNull { it.value } ?: 18f) - 1f).coerceAtLeast(17.5f)
            }
            val maxVal = remember(entries) {
                ((entries.maxOfOrNull { it.value } ?: 30f) + 1f).coerceAtMost(31f)
            }
            val series = remember(entries, seriesLabel, colorScheme.primary) {
                listOf(
                    LiquidLineSeries(
                        label = seriesLabel,
                        entries = entries,
                        color = colorScheme.primary,
                        lineStyle = LiquidLineStyle.Solid,
                        showArea = true,
                        showPoints = true,
                    ),
                )
            }

            LiquidLineChart(
                series = series,
                height = 188.dp,
                minValue = minVal,
                maxValue = maxVal,
                showLegend = false,
                showSelection = true,
                style = LiquidLineChartStyle(
                    dashedGridLines = true,
                    smoothCurves = true,
                    areaTopAlpha = 0.20f,
                    dropletRadius = 5.dp,
                ),
                selectionContent = { index, values ->
                    val yearStat = gradedYears.getOrNull(index)
                    val entry = values.firstOrNull()?.second
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = yearStat?.let { "A.A. ${it.academicYearLabel}" } ?: entry?.label.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (yearStat != null) {
                                Text(
                                    text = stringResource(Res.string.ui_career_exams_count, yearStat.passedCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (entry != null) {
                                Text(
                                    text = formatLiquidChartValue(entry.value),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = colorScheme.primary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                },
            )
        } else {
            val single = gradedYears.first()
            UniInsetGroup(animateEntrance = false) {
                UniInsetRow(
                    title = "A.A. ${single.academicYearLabel}",
                    subtitle = stringResource(Res.string.ui_career_exams_count, single.passedCount),
                    icon = LiquidIcons.Analytics,
                    iconTint = colorScheme.primary,
                    showDivider = false,
                    trailingContent = {
                        LiquidBadge(
                            text = "${gradeMetric(single.averageGrade ?: 0.0)} / 30",
                            containerColor = colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = colorScheme.primary,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun CourseGradeDistributionBlock(
    statistics: CourseExamStatistics,
) {
    val colorScheme = MaterialTheme.colorScheme
    val yearsDesc = remember(statistics.years) { statistics.years.sortedByDescending { it.academicYear } }
    var selectedYear by rememberSaveable(statistics.courseCode) {
        mutableStateOf<Int?>(if (yearsDesc.size == 1) yearsDesc.first().academicYear else null)
    }

    val activeCounts = remember(statistics, selectedYear) {
        if (selectedYear == null) {
            statistics.totalGradeCounts
        } else {
            statistics.years.firstOrNull { it.academicYear == selectedYear }?.gradeCounts
                ?: statistics.totalGradeCounts
        }
    }
    val activeTotal = remember(activeCounts) { activeCounts.sum() }
    if (activeTotal <= 0) return

    val barEntries = remember(activeCounts, activeTotal) {
        GradeBucketLabels.mapIndexed { idx, label ->
            val count = activeCounts.getOrElse(idx) { 0 }
            val percentage = (count.toFloat() * 100f) / activeTotal.toFloat()
            LiquidChartEntry(label = label, value = percentage)
        }
    }
    val maxPercent = remember(barEntries) {
        ((barEntries.maxOfOrNull { it.value } ?: 10f) * 1.15f).coerceIn(10f, 100f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.ui_course_stats_distribution_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.ui_course_stats_passed_in_period, activeTotal),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (yearsDesc.size > 1) {
            UniHorizontalChipRow {
                LiquidChip(
                    label = stringResource(Res.string.ui_course_stats_all_years),
                    selected = selectedYear == null,
                    leadingIcon = if (selectedYear == null) LiquidIcons.Check else null,
                    onClick = { selectedYear = null },
                )
                yearsDesc.forEach { yearStat ->
                    key(yearStat.academicYear) {
                        val isSelected = selectedYear == yearStat.academicYear
                        LiquidChip(
                            label = yearStat.academicYearLabel,
                            selected = isSelected,
                            leadingIcon = if (isSelected) LiquidIcons.Check else null,
                            onClick = { selectedYear = yearStat.academicYear },
                        )
                    }
                }
            }
        }

        LiquidBarChart(
            entries = barEntries,
            height = 188.dp,
            barColor = colorScheme.primary,
            style = LiquidBarChartStyle(
                barWidth = 12.dp,
                showXAxisLabels = true,
                dashedGridLines = true,
            ),
            maxValue = maxPercent,
            valueSuffix = "%",
            valueFormatter = { "${it.roundToInt()}%" },
            showSelection = true,
            selectionContent = { index, entry ->
                val count = activeCounts.getOrElse(index) { 0 }
                val pctRounded = ((entry.value * 10f).roundToInt() / 10f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.ui_course_stats_grade_label, entry.label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = "$pctRounded% ($count)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = colorScheme.primary,
                        maxLines = 1,
                    )
                }
            },
        )
    }
}

@Composable
private fun CoursePunctualityBlock(
    statistics: CourseExamStatistics,
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors

    val counts = statistics.totalPunctualityCounts
    val total = counts.sum()
    if (total <= 0) return

    val labelOnTime = stringResource(Res.string.ui_course_stats_punctuality_on_time)
    val labelAfter1 = stringResource(Res.string.ui_course_stats_punctuality_after_1)
    val labelAfter2 = stringResource(Res.string.ui_course_stats_punctuality_after_2)
    val labelLater = stringResource(Res.string.ui_course_stats_punctuality_later)

    val buckets = remember(counts, labelOnTime, labelAfter1, labelAfter2, labelLater, glassColors.success, colorScheme.primary, colorScheme.tertiary, colorScheme.onSurfaceVariant) {
        listOf(
            Triple(labelOnTime, counts.getOrElse(0) { 0 }, glassColors.success),
            Triple(labelAfter1, counts.getOrElse(1) { 0 }, colorScheme.primary),
            Triple(labelAfter2, counts.getOrElse(2) { 0 }, colorScheme.tertiary),
            Triple(labelLater, counts.getOrElse(3) { 0 }, colorScheme.onSurfaceVariant.copy(alpha = 0.72f)),
        ).filter { it.second > 0 }
    }
    if (buckets.isEmpty()) return

    val donutEntries = remember(buckets) {
        buckets.map { (label, count, color) ->
            LiquidPieEntry(
                label = label,
                value = count.toFloat(),
                color = color,
            )
        }
    }
    var selectedLabel by rememberSaveable(statistics.courseCode) { mutableStateOf<String?>(null) }
    val selectedIndex = selectedLabel?.let { lbl ->
        buckets.indexOfFirst { it.first == lbl }.takeIf { it >= 0 }
    }
    val defaultOnTimePct = ((counts.getOrElse(0) { 0 }.toFloat() / total.toFloat()) * 100f).roundToInt()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.ui_course_stats_punctuality_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )

        LiquidDonutChart(
            entries = donutEntries,
            size = 176.dp,
            selectedIndex = selectedIndex,
            showLegend = false,
            style = LiquidDonutChartStyle(
                strokeWidth = 18.dp,
                sliceGapDegrees = 4f,
            ),
            centerContent = { selectedEntry, _ ->
                val activeBucket = selectedIndex?.let { buckets.getOrNull(it) }
                val displayPct = activeBucket?.let {
                    ((it.second.toFloat() / total.toFloat()) * 100f).roundToInt()
                } ?: defaultOnTimePct
                val displayLabel = activeBucket?.first ?: stringResource(Res.string.ui_course_stats_on_time)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "$displayPct%",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = selectedEntry?.color ?: glassColors.success,
                        maxLines = 1,
                    )
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            onEntrySelected = { entry ->
                selectedLabel = entry?.label
            },
        )

        UniInsetGroup(animateEntrance = false) {
            buckets.forEachIndexed { index, (label, count, color) ->
                val pct = ((count.toFloat() / total.toFloat()) * 100f).roundToInt()
                UniInsetRow(
                    title = label,
                    subtitle = stringResource(Res.string.ui_career_exams_count, count),
                    showDivider = index < buckets.lastIndex,
                    minHeight = 56.dp,
                    onClick = {
                        selectedLabel = if (selectedLabel == label) null else label
                    },
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                    },
                    trailingContent = {
                        LiquidBadge(
                            text = "$pct%",
                            containerColor = color.copy(alpha = 0.14f),
                            contentColor = color,
                        )
                    },
                )
            }
        }
    }
}
