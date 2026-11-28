package com.anto426.uniapp.ui.services

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.services.presentation.DocumentsUiState
import com.anto426.uniapp.ui.components.items.ItalianNewsLocaleList
import com.anto426.uniapp.ui.components.items.formatCompactNewsDate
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
        categoryLower.contains("avvis")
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
        isRegulation || isFees -> colorScheme.tertiary
        isCalendar || isWeb -> colorScheme.secondary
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
 * Standardized Apple Files × Liquid Monet document card.
 * Enforces uniform card proportions across every item via a fixed file-type tile,
 * capped top category + tabular metadata row, normalized 2-line title rhythm, and
 * an always-present contextual footer bar.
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
    val formattedDate = remember(document.date) { formatDocumentDate(document.date) }
    val metadataLine = remember(formattedDate, pageBadgeText) {
        listOfNotNull(
            formattedDate,
            pageBadgeText?.takeIf(String::isNotBlank),
        ).joinToString(" • ")
    }

    val sourceHost = remember(primaryUrl, secondarySourceUrl) {
        extractDocumentHost(primaryUrl ?: secondarySourceUrl)
    }
    val footerContext = remember(document.departments, document.courses, sourceHost) {
        (document.departments + document.courses)
            .map(::formatDocumentCategory)
            .filterNotNull()
            .distinct()
            .take(2)
            .joinToString(" • ")
            .takeIf(String::isNotBlank)
            ?: sourceHost
            ?: "unimol.it"
    }

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false)
            .semantics(mergeDescendants = true) {},
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(14.dp),
        border = BorderStroke(1.dp, visuals.accentColor.copy(alpha = 0.16f)),
        onClick = primaryUrl?.let { url -> { onOpenDocument(url, displayTitle) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            DocumentFormatTile(
                icon = visuals.icon,
                formatTag = visuals.formatTag,
                accentColor = visuals.accentColor,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 1. Standardized top row: capped category pill + right-aligned tabular date/page
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(Capsule())
                            .background(visuals.accentColor.copy(alpha = 0.13f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = visuals.categoryLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = visuals.accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (metadataLine.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = metadataLine,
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

                // 2. Standardized 2-line title block (uniform card height across the whole list)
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 3. Always-present balanced footer bar (scope/domain + action cue)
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
                                .background(visuals.accentColor.copy(alpha = 0.85f)),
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

                    if (secondarySourceUrl != null) {
                        Row(
                            modifier = Modifier
                                .clip(Capsule())
                                .background(visuals.accentColor.copy(alpha = 0.11f))
                                .border(
                                    width = 0.75.dp,
                                    color = visuals.accentColor.copy(alpha = 0.22f),
                                    shape = Capsule(),
                                )
                                .clickable(role = Role.Button) {
                                    onOpenDocument(secondarySourceUrl, displayTitle)
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = LiquidIcons.OpenInNew,
                                contentDescription = null,
                                tint = visuals.accentColor,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = stringResource(Res.string.ui_documents_source_page),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = visuals.accentColor,
                                maxLines = 1,
                            )
                        }
                    } else if (primaryUrl != null) {
                        Icon(
                            imageVector = LiquidIcons.ChevronRight,
                            contentDescription = stringResource(Res.string.ui_documents_open),
                            tint = visuals.accentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Standardized 48×66dp Apple Files–inspired document thumbnail tile showing semantic icon
 * and bold bottom format ribbon (PDF, DOCX, XLS, WEB, DOC).
 */
@Composable
private fun DocumentFormatTile(
    icon: ImageVector,
    formatTag: String,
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
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentColor.copy(alpha = 0.17f))
                .padding(vertical = 3.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = formatTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = accentColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val fileExtensionRegex = Regex("""\.(pdf|docx?|xlsx?|pptx?|zip|rar|odt|rtf|txt|html?)$""", RegexOption.IGNORE_CASE)
private val multiWhitespaceRegex = Regex("""\s+""")
private val preservedAcronyms = setOf(
    "UNIMOL", "CFU", "PDF", "DSU", "ISEE", "MIUR", "MUR", "PEC", "SPID", "CIE",
    "GPA", "LM", "L", "AA", "A.A.", "B1", "B2", "C1", "C2", "A1", "A2",
    "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
    "Erasmus", "ERASMUS", "COVID", "GDPR", "EU", "UE", "PNRR", "CUS", "CLA",
)

internal fun formatDocumentTitle(raw: String): String {
    val cleaned = raw
        .trim()
        .replace(fileExtensionRegex, "")
        .replace('_', ' ')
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

private fun extractDocumentHost(rawUrl: String?): String? {
    val trimmed = rawUrl?.trim()?.takeIf(String::isNotBlank) ?: return null
    return runCatching { Url(trimmed).host.removePrefix("www.") }
        .getOrNull()
        ?.takeIf(String::isNotBlank)
}
