package com.anto426.uniapp.ui.services

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.services.presentation.DocumentsUiState
import com.anto426.uniapp.ui.components.items.ItalianNewsLocaleList
import com.anto426.uniapp.ui.components.items.formatCompactNewsDate
import com.anto426.uniapp.ui.components.items.formatEditorialNewsDate
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenLazyColumn
import com.anto426.uniapp.ui.components.layout.uniListEntranceOrder
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.anto426.unisdk.model.UniversityDocument
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.ktor.http.Url
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun DocumentsScreen(
    uiState: DocumentsUiState,
    onOpenDocument: (url: String, title: String) -> Unit,
    onLoadMore: () -> Unit,
) {
    UniScreenLazyColumn {
        if (uiState.items.isEmpty() && uiState.loadState != FeatureLoadState.Loading) {
            item(key = "documents-empty-${uiState.query}", contentType = "empty-state") {
                UniExpressiveStatusState(
                    title = stringResource(Res.string.ui_documents_empty),
                    description = stringResource(Res.string.ui_documents_empty_desc),
                    inline = true,
                    mainIcon = if (uiState.query.isNotBlank()) LiquidIcons.Search else LiquidIcons.Assignment,
                )
            }
        } else if (uiState.items.isNotEmpty()) {
            itemsIndexed(
                items = uiState.items,
                key = { index, item -> "doc|${item.id}|$index" },
                contentType = { _, _ -> "document-card" },
            ) { index, document ->
                if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.items.lastIndex - 3) {
                    LaunchedEffect(uiState.items.size) {
                        onLoadMore()
                    }
                }
                UniAnimatedEntrance(order = uniListEntranceOrder(index, offset = 0)) {
                    DocumentResultCard(
                        document = document,
                        onOpenDocument = onOpenDocument,
                    )
                }
            }
        }
    }
}

private data class DocumentCardVisuals(
    val icon: ImageVector,
    val accentColor: Color,
    val formatTag: String,
    val categoryLabel: String,
)

@Composable
private fun resolveDocumentCardVisuals(
    document: UniversityDocument,
    primaryUrl: String?,
): DocumentCardVisuals {
    val colorScheme = MaterialTheme.colorScheme
    val fallbackCategory = stringResource(Res.string.nav_route_documents_title)
    val rawCategory = document.category?.name?.trim()?.takeIf(String::isNotBlank)
    val categoryLower = (rawCategory ?: document.category?.group.orEmpty()).lowercase()
    val titleLower = document.title.lowercase()
    val formatTag = remember(document.format, primaryUrl) {
        resolveDocumentFormatTag(document.format, primaryUrl)
    }

    val isRegulation = categoryLower.contains("regolament") ||
        categoryLower.contains("guida") ||
        categoryLower.contains("statut") ||
        titleLower.contains("regolamento") ||
        titleLower.contains("statuto")
    val isCalendar = categoryLower.contains("calendar") ||
        categoryLower.contains("orari") ||
        categoryLower.contains("scadenz") ||
        titleLower.contains("calendario")
    val isFees = categoryLower.contains("tass") ||
        categoryLower.contains("bors") ||
        categoryLower.contains("contrib")
    val isNotice = categoryLower.contains("band") ||
        categoryLower.contains("concors") ||
        categoryLower.contains("avvis") ||
        categoryLower.contains("decret")
    val isWeb = formatTag == "WEB"

    val icon = when {
        isRegulation -> LiquidIcons.MenuBook
        isCalendar -> LiquidIcons.Calendar
        isFees -> LiquidIcons.CreditCard
        isNotice -> LiquidIcons.Badge
        isWeb -> LiquidIcons.Globe
        else -> LiquidIcons.Assignment
    }

    val accentColor = when {
        formatTag == "DOC" || isCalendar || isWeb -> colorScheme.secondary
        isRegulation || isFees || formatTag == "XLS" -> colorScheme.tertiary
        else -> colorScheme.primary
    }

    val categoryLabel = remember(rawCategory, fallbackCategory) {
        formatDocumentCategory(rawCategory) ?: fallbackCategory
    }

    return DocumentCardVisuals(
        icon = icon,
        accentColor = accentColor,
        formatTag = formatTag,
        categoryLabel = categoryLabel,
    )
}

/**
 * Clean Apple Files × Liquid Glass document row card:
 * 42dp tinted icon tile matching the Home bento tiles, readable CamelCase-cleaned title,
 * single compact metadata line (format tag · category · human date · optional scope),
 * and zero internal backend hostnames.
 */
@Composable
private fun DocumentResultCard(
    document: UniversityDocument,
    onOpenDocument: (url: String, title: String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val primaryUrl = document.url?.trim()?.takeIf(String::isNotBlank)
        ?: document.sourcePage?.trim()?.takeIf(String::isNotBlank)
    val secondarySourceUrl = document.sourcePage?.trim()?.takeIf {
        it.isNotBlank() && it != primaryUrl
    }

    val visuals = resolveDocumentCardVisuals(document, primaryUrl)
    val displayTitle = remember(document.title) { formatDocumentTitle(document.title) }
    val pageBadgeText = document.page?.let { stringResource(Res.string.ui_documents_page_badge, it) }
    val editorialDate = remember(document.date) {
        document.date?.trim()?.takeIf(String::isNotBlank)?.let(::formatEditorialNewsDate)?.takeIf(String::isNotBlank)
    }
    val scopeLabel = remember(document.departments, document.courses) {
        (document.departments + document.courses)
            .map(::formatDocumentCategory)
            .filterNotNull()
            .distinct()
            .firstOrNull()
    }
    val metadataLine = remember(visuals.categoryLabel, editorialDate, pageBadgeText, scopeLabel) {
        listOfNotNull(
            visuals.categoryLabel.takeIf(String::isNotBlank),
            editorialDate,
            pageBadgeText?.takeIf(String::isNotBlank),
            scopeLabel?.takeIf { !it.equals(visuals.categoryLabel, ignoreCase = true) },
        ).joinToString(" · ")
    }

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false)
            .semantics(mergeDescendants = true) {},
        shape = RoundedRectangle(20.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = primaryUrl?.let { url -> { onOpenDocument(url, displayTitle) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = visuals.icon,
                contentDescription = null,
                tint = visuals.accentColor,
                modifier = Modifier.liquidIconContainer(
                    containerSize = 42.dp,
                    iconSize = 20.dp,
                    containerColor = visuals.accentColor.copy(alpha = 0.14f),
                    shape = RoundedRectangle(12.dp),
                ),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        localeList = ItalianNewsLocaleList,
                        lineBreak = LineBreak.Heading,
                        hyphens = Hyphens.None,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.15).sp,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedRectangle(6.dp))
                            .background(visuals.accentColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = visuals.formatTag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = visuals.accentColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    if (metadataLine.isNotBlank()) {
                        Text(
                            text = metadataLine,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (secondarySourceUrl != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(Capsule())
                        .background(visuals.accentColor.copy(alpha = 0.12f))
                        .clickable(role = Role.Button) {
                            onOpenDocument(secondarySourceUrl, displayTitle)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LiquidIcons.OpenInNew,
                        contentDescription = stringResource(Res.string.ui_documents_source_page),
                        tint = visuals.accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else if (primaryUrl != null) {
                Icon(
                    imageVector = LiquidIcons.ChevronRight,
                    contentDescription = stringResource(Res.string.ui_documents_open),
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private val fileExtensionRegex = Regex("""\.(pdf|docx?|xlsx?|pptx?|zip|rar|odt|rtf|txt|html?)$""", RegexOption.IGNORE_CASE)
private val multiWhitespaceRegex = Regex("""\s+""")
private val camelLowerToUpperRegex = Regex("""([a-zà-öø-ÿ])([A-ZÀ-ÖØ-Þ])""")
private val camelAcronymToWordRegex = Regex("""([A-ZÀ-ÖØ-Þ]+)([A-ZÀ-ÖØ-Þ][a-zà-öø-ÿ])""")
private val wordToYearRegex = Regex("""([A-Za-zÀ-ÿ])(\d{4}\b)""")
private val preservedAcronyms = setOf(
    "UNIMOL", "CFU", "PDF", "DSU", "ISEE", "MIUR", "MUR", "PEC", "SPID", "CIE",
    "GPA", "LM", "L", "AA", "A.A.", "B1", "B2", "C1", "C2", "A1", "A2",
    "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
    "DR", "DDG", "Erasmus", "ERASMUS", "COVID", "GDPR", "EU", "UE", "PNRR", "CUS", "CLA",
)

internal fun formatDocumentTitle(raw: String): String {
    val cleaned = raw
        .trim()
        .replace(fileExtensionRegex, "")
        .replace('_', ' ')
        .replace(camelLowerToUpperRegex, "$1 $2")
        .replace(camelAcronymToWordRegex, "$1 $2")
        .replace(wordToYearRegex, "$1 $2")
        .replace(multiWhitespaceRegex, " ")
        .trim()
    if (cleaned.isEmpty()) return raw.trim()

    val letters = cleaned.filter(Char::isLetter)
    val uppercaseRatio = if (letters.isEmpty()) 0f else letters.count(Char::isUpperCase).toFloat() / letters.length
    if (uppercaseRatio < 0.78f || letters.length < 6) {
        return cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    val tokens = cleaned.split(' ')
    return tokens.mapIndexed { index, token ->
        val bare = token.trim('(', ')', '[', ']', ',', ';', ':', '.', '"', '\'')
        val upper = bare.uppercase()
        when {
            bare.isEmpty() -> token
            upper in preservedAcronyms || upper.startsWith("L-") || upper.startsWith("LM-") -> token.uppercase()
            index == 0 -> token.lowercase().replaceFirstChar { it.titlecase() }
            else -> token.lowercase()
        }
    }.joinToString(" ")
}

internal fun formatDocumentCategory(raw: String?): String? {
    val cleaned = raw
        ?.trim()
        ?.replace('_', ' ')
        ?.replace(multiWhitespaceRegex, " ")
        ?.takeIf(String::isNotBlank)
        ?: return null
    val letters = cleaned.filter(Char::isLetter)
    val mostlyUpper = letters.length >= 4 && letters.count(Char::isUpperCase) * 4 >= letters.length * 3
    val normalized = if (mostlyUpper) cleaned.lowercase() else cleaned
    return normalized.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

internal fun formatDocumentDate(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf(String::isNotBlank) ?: return null
    return formatCompactNewsDate(trimmed, includeTime = false).takeIf(String::isNotBlank)
}

internal fun resolveDocumentFormatTag(rawFormat: String?, url: String?): String {
    val explicit = rawFormat
        ?.trim()
        ?.removePrefix(".")
        ?.uppercase()
        ?.takeIf(String::isNotBlank)
    val candidate = explicit ?: extractUrlExtension(url)
    return when (candidate) {
        "PDF" -> "PDF"
        "DOCX", "DOC", "ODT", "RTF" -> "DOC"
        "XLSX", "XLS", "ODS", "CSV" -> "XLS"
        "PPTX", "PPT", "ODP" -> "PPT"
        "ZIP", "RAR", "7Z" -> "ZIP"
        "HTML", "HTM", "PHP", "ASPX", "WEB" -> "WEB"
        null -> if (url != null) "WEB" else "DOC"
        else -> candidate.take(4)
    }
}

private fun extractUrlExtension(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf(String::isNotBlank) ?: return null
    val path = runCatching { Url(trimmed).encodedPath }.getOrNull() ?: trimmed
    val lastSegment = path.substringAfterLast('/', "")
    val ext = lastSegment.substringAfterLast('.', "").uppercase()
    return ext.takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
}
