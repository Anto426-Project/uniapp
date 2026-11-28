package com.anto426.uniapp.ui.components.items

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.cards.statuscard.LiquidStatusType
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.data.contract.NewsContentFormatter
import com.anto426.uniapp.data.contract.NewsItem
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.ktor.http.Url
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

internal val ItalianNewsLocaleList = LocaleList(Locale("it"))

internal data class NewsCategoryVisuals(
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val color: Color,
)

internal data class NewsDateTileParts(
    val day: String,
    val monthShort: String,
    val time: String?,
)

@Composable
internal fun resolveNewsCategoryVisuals(
    type: LiquidStatusType,
    category: String,
    publishedAt: String,
    categoryLabel: String? = null,
): NewsCategoryVisuals {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors
    val sourceLabel = categoryLabel ?: category.trim().takeIf { value ->
        value.isNotBlank() && !value.all(Char::isDigit)
    }
    val dateLabel = formatCompactNewsDate(publishedAt, includeTime = true)
        .ifBlank { stringResource(Res.string.ui_news_official_notice) }

    return when {
        type == LiquidStatusType.Warning -> NewsCategoryVisuals(
            label = sourceLabel ?: "Avviso",
            subtitle = dateLabel,
            icon = LiquidIcons.Notifications,
            color = glassColors.warning,
        )
        type == LiquidStatusType.Error -> NewsCategoryVisuals(
            label = sourceLabel ?: "Importante",
            subtitle = dateLabel,
            icon = LiquidIcons.Warning,
            color = glassColors.error,
        )
        type == LiquidStatusType.Success -> NewsCategoryVisuals(
            label = sourceLabel ?: stringResource(Res.string.ui_news_generic),
            subtitle = dateLabel,
            icon = LiquidIcons.Calendar,
            color = glassColors.success,
        )
        sourceLabel != null -> {
            val isDepartment = sourceLabel.contains("dip", ignoreCase = true)
            val isCourse = sourceLabel.contains("cors", ignoreCase = true)
            val isUniversity = sourceLabel.contains("ateneo", ignoreCase = true)
            NewsCategoryVisuals(
                label = sourceLabel,
                subtitle = dateLabel,
                icon = when {
                    isDepartment -> LiquidIcons.Star
                    isUniversity -> LiquidIcons.Home
                    else -> LiquidIcons.MenuBook
                },
                color = when {
                    isDepartment -> colorScheme.tertiary
                    isCourse -> colorScheme.secondary
                    else -> colorScheme.primary
                },
            )
        }
        else -> NewsCategoryVisuals(
            label = stringResource(Res.string.ui_news_generic),
            subtitle = dateLabel,
            icon = LiquidIcons.MenuBook,
            color = colorScheme.primary,
        )
    }
}

/**
 * Standardized editorial news card shared identically across both the Home carousel
 * (`homeCard = true`) and the News list (`homeCard = false`), matching `DocumentResultCard`:
 * 48×68dp date tile, capped category pill + tabular date, cleaned 2-line title, and uniform footer.
 */
@Composable
fun UniNewsCard(
    news: NewsItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fixedHeight: Dp? = null,
    categoryLabel: String? = null,
    homeCard: Boolean = false,
    featured: Boolean = false,
) {
    val colorScheme = MaterialTheme.colorScheme
    val visuals = resolveNewsCategoryVisuals(
        type = news.type,
        category = news.category,
        publishedAt = news.publishedAt,
        categoryLabel = categoryLabel,
    )
    val displayTitle = remember(news.title) { NewsContentFormatter.formatTitle(news.title) }
    val sourceHost = remember(news.sourceUrl) {
        news.sourceUrl
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { Url(raw).host.removePrefix("www.") }.getOrNull() }
            ?.takeIf { it.isNotBlank() }
    }
    val dateParts = remember(news.publishedAt) { parseNewsDateParts(news.publishedAt) }
    val footerFallback = stringResource(Res.string.ui_news_official_notice)
    val footerContext = remember(sourceHost, footerFallback) {
        when {
            sourceHost == null -> footerFallback
            sourceHost.startsWith("apistrapi.", ignoreCase = true) ->
                sourceHost.removePrefix("apistrapi.").ifBlank { footerFallback }
            else -> sourceHost
        }
    }
    val topMetaText = remember(news.publishedAt, homeCard, visuals.subtitle) {
        val compact = formatCompactNewsDate(news.publishedAt, includeTime = !homeCard)
        compact.ifBlank { visuals.subtitle }
    }

    LiquidCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false)
            .semantics(mergeDescendants = true) {}
            .then(if (fixedHeight != null) Modifier.height(fixedHeight) else Modifier),
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(14.dp),
        border = BorderStroke(1.dp, visuals.color.copy(alpha = 0.16f)),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            NewsDateTile(
                dateParts = dateParts,
                fallbackIcon = visuals.icon,
                accentColor = visuals.color,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 1. Standardized top metadata row: capped category pill + right-aligned tabular date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f, fill = false)) {
                        NewsCategoryPill(
                            label = visuals.label,
                            accentColor = visuals.color,
                            icon = visuals.icon,
                        )
                    }
                    if (topMetaText.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = topMetaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 2. Standardized 2-line cleaned title block for uniform height across Home & News
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        localeList = ItalianNewsLocaleList,
                        lineBreak = LineBreak.Simple,
                        hyphens = Hyphens.None,
                    ),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = colorScheme.onSurface,
                    minLines = 2,
                    maxLines = if (featured && !homeCard) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 3. Always-present balanced 22dp source footer bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(visuals.color.copy(alpha = 0.85f)),
                        )
                        Text(
                            text = footerContext,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = LiquidIcons.ChevronRight,
                        contentDescription = stringResource(Res.string.ui_details),
                        tint = visuals.color.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsCategoryPill(
    label: String,
    accentColor: Color,
    icon: ImageVector? = null,
) {
    Row(
        modifier = Modifier
            .clip(Capsule())
            .background(accentColor.copy(alpha = 0.13f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Standardized 48×68dp editorial date tile matching `DocumentFormatTile` in `DocumentsScreen`.
 * Shows bold tabular day + Italian 3-letter month ribbon when parseable, or semantic icon fallback.
 */
@Composable
private fun NewsDateTile(
    dateParts: NewsDateTileParts?,
    fallbackIcon: ImageVector,
    accentColor: Color,
) {
    val tileShape = remember { RoundedRectangle(14.dp) }
    Column(
        modifier = Modifier
            .width(48.dp)
            .height(68.dp)
            .clip(tileShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f),
                        accentColor.copy(alpha = 0.08f),
                    ),
                ),
            )
            .border(
                width = 0.75.dp,
                color = accentColor.copy(alpha = 0.24f),
                shape = tileShape,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (dateParts != null) {
                Text(
                    text = dateParts.day,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = accentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            } else {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentColor.copy(alpha = 0.17f))
                .padding(vertical = 3.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dateParts?.monthShort ?: "NEWS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = accentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val isoDateTimeRegex =
    Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})(?:[T\s](\d{1,2}:\d{2})(?::\d{2})?)?.*$""")
private val italianDateTimeRegex =
    Regex("""^(\d{1,2})/(\d{1,2})/(\d{4})(?:[\s•\-]+(\d{1,2}:\d{2}))?.*$""")

private val italianMonthShorts = arrayOf(
    "GEN", "FEB", "MAR", "APR", "MAG", "GIU",
    "LUG", "AGO", "SET", "OTT", "NOV", "DIC",
)

internal fun parseNewsDateParts(raw: String): NewsDateTileParts? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null

    val isoMatch = isoDateTimeRegex.matchEntire(trimmed)
    val dayInt: Int
    val monthInt: Int
    val time: String?
    if (isoMatch != null) {
        monthInt = isoMatch.groupValues[2].toIntOrNull() ?: return null
        dayInt = isoMatch.groupValues[3].toIntOrNull() ?: return null
        time = isoMatch.groupValues[4].takeIf(String::isNotBlank)
    } else {
        val itMatch = italianDateTimeRegex.matchEntire(trimmed) ?: return null
        dayInt = itMatch.groupValues[1].toIntOrNull() ?: return null
        monthInt = itMatch.groupValues[2].toIntOrNull() ?: return null
        time = itMatch.groupValues[4].takeIf(String::isNotBlank)
    }

    if (dayInt !in 1..31 || monthInt !in 1..12) return null
    val dayText = dayInt.toString().padStart(2, '0')
    return NewsDateTileParts(
        day = dayText,
        monthShort = italianMonthShorts[monthInt - 1],
        time = time,
    )
}

internal fun formatCompactNewsDate(raw: String, includeTime: Boolean): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val isoMatch = isoDateTimeRegex.matchEntire(trimmed)
    if (isoMatch != null) {
        val year = isoMatch.groupValues[1]
        val month = isoMatch.groupValues[2].padStart(2, '0')
        val day = isoMatch.groupValues[3].padStart(2, '0')
        val time = isoMatch.groupValues[4]
        return if (includeTime && time.isNotBlank()) "$day/$month/$year • $time" else "$day/$month/$year"
    }
    val itMatch = italianDateTimeRegex.matchEntire(trimmed)
    if (itMatch != null) {
        val day = itMatch.groupValues[1].padStart(2, '0')
        val month = itMatch.groupValues[2].padStart(2, '0')
        val year = itMatch.groupValues[3]
        val time = itMatch.groupValues[4]
        return if (includeTime && time.isNotBlank()) "$day/$month/$year • $time" else "$day/$month/$year"
    }
    return trimmed
}
