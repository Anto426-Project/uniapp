package com.anto426.uniapp.ui.components.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.data.contract.NewsContentFormatter
import com.anto426.uniapp.data.contract.NewsItem
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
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
    val dateLabel = formatEditorialNewsDate(publishedAt)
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
 * Clean Apple News × Liquid Glass editorial card.
 *
 * - Hero variant (`homeCard = true` or `featured = true`): generous 24dp glass card with
 *   subtle category capsule, single human-readable date, bold headline, optional 2-line excerpt,
 *   and quiet editorial footer action.
 * - List variant (`homeCard = false, featured = false`): streamlined 20dp glass card with
 *   eyebrow dot + category, single date, crisp 2-line headline, optional excerpt, and chevron.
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
    val excerpt = remember(news.description, news.fullContent, displayTitle) {
        extractNewsExcerpt(
            rawDescription = news.description,
            rawFullContent = news.fullContent,
            displayTitle = displayTitle,
        )
    }
    val editorialDate = remember(news.publishedAt) {
        formatEditorialNewsDate(news.publishedAt)
    }
    val isHero = homeCard || featured

    if (isHero) {
        LiquidCard(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer(clip = false)
                .semantics(mergeDescendants = true) {},
            shape = RoundedRectangle(24.dp),
            contentPadding = PaddingValues(0.dp),
            onClick = onClick,
            clipContent = true,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                        if (editorialDate.isNotBlank()) {
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = editorialDate,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            lineHeight = 23.sp,
                            localeList = ItalianNewsLocaleList,
                            lineBreak = LineBreak.Heading,
                            hyphens = Hyphens.None,
                        ),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.35).sp,
                        color = colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (excerpt != null) {
                        Text(
                            text = excerpt,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                localeList = ItalianNewsLocaleList,
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                LiquidHorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(Res.string.ui_news_read_more),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = visuals.color,
                    )
                    Icon(
                        imageVector = LiquidIcons.ChevronRight,
                        contentDescription = stringResource(Res.string.ui_details),
                        tint = visuals.color,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    } else {
        LiquidCard(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer(clip = false)
                .semantics(mergeDescendants = true) {},
            shape = RoundedRectangle(20.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = onClick,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(visuals.color),
                        )
                        Text(
                            text = visuals.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = visuals.color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (editorialDate.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = editorialDate,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 20.5.sp,
                                localeList = ItalianNewsLocaleList,
                                lineBreak = LineBreak.Heading,
                                hyphens = Hyphens.None,
                            ),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
                            color = colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (excerpt != null) {
                            Text(
                                text = excerpt,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    localeList = ItalianNewsLocaleList,
                                ),
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Icon(
                        imageVector = LiquidIcons.ChevronRight,
                        contentDescription = stringResource(Res.string.ui_details),
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact editorial row designed to sit inside a grouped `LiquidCard` (e.g. Home lower feed),
 * giving a scannable overview of recent university notices without visual chrome bloat.
 */
@Composable
fun UniNewsGroupedRow(
    news: NewsItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val visuals = resolveNewsCategoryVisuals(
        type = news.type,
        category = news.category,
        publishedAt = news.publishedAt,
    )
    val displayTitle = remember(news.title) { NewsContentFormatter.formatTitle(news.title) }
    val editorialDate = remember(news.publishedAt) { formatEditorialNewsDate(news.publishedAt) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(visuals.color),
                )
                Text(
                    text = visuals.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = visuals.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (editorialDate.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                    Text(
                        text = editorialDate,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Text(
                text = displayTitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.5.sp,
                    localeList = ItalianNewsLocaleList,
                    lineBreak = LineBreak.Heading,
                    hyphens = Hyphens.None,
                ),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.15).sp,
                color = colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = LiquidIcons.ChevronRight,
            contentDescription = stringResource(Res.string.ui_details),
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(16.dp),
        )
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
            .background(accentColor.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val isoDateTimeRegex =
    Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})(?:[T\s](\d{1,2}:\d{2})(?::\d{2})?)?.*$""")
private val italianDateTimeRegex =
    Regex("""^(\d{1,2})/(\d{1,2})/(\d{4})(?:[\s•\-]+(\d{1,2}:\d{2}))?.*$""")
private val excerptSpacesRegex = Regex("""\s+""")

private val italianMonthShorts = arrayOf(
    "GEN", "FEB", "MAR", "APR", "MAG", "GIU",
    "LUG", "AGO", "SET", "OTT", "NOV", "DIC",
)

private val editorialMonthShorts = arrayOf(
    "gen", "feb", "mar", "apr", "mag", "giu",
    "lug", "ago", "set", "ott", "nov", "dic",
)

internal fun extractNewsExcerpt(
    rawDescription: String,
    rawFullContent: String,
    displayTitle: String,
): String? {
    val candidate = rawDescription.ifBlank { rawFullContent }
    if (candidate.isBlank()) return null
    val plain = NewsContentFormatter.toPlainText(candidate)
        .replace(excerptSpacesRegex, " ")
        .trim()
    if (plain.length < 18) return null
    val normalizedTitle = displayTitle.trim().lowercase()
    val normalizedPlain = plain.lowercase()
    if (normalizedPlain == normalizedTitle) return null
    val cleaned = if (normalizedTitle.length >= 10 && normalizedPlain.startsWith(normalizedTitle)) {
        plain.drop(displayTitle.trim().length).trimStart(' ', '.', ':', '-', '–', '—', '•')
    } else {
        plain
    }
    return cleaned.takeIf { it.length >= 16 }
}

internal fun formatEditorialNewsDate(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val isoMatch = isoDateTimeRegex.matchEntire(trimmed)
    if (isoMatch != null) {
        val year = isoMatch.groupValues[1]
        val month = isoMatch.groupValues[2].toIntOrNull()
        val day = isoMatch.groupValues[3].toIntOrNull()
        if (day != null && day in 1..31 && month != null && month in 1..12) {
            return "$day ${editorialMonthShorts[month - 1]} $year"
        }
    }
    val itMatch = italianDateTimeRegex.matchEntire(trimmed)
    if (itMatch != null) {
        val day = itMatch.groupValues[1].toIntOrNull()
        val month = itMatch.groupValues[2].toIntOrNull()
        val year = itMatch.groupValues[3]
        if (day != null && day in 1..31 && month != null && month in 1..12) {
            return "$day ${editorialMonthShorts[month - 1]} $year"
        }
    }
    return trimmed
}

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
