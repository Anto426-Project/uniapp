package com.anto426.uniapp.ui.news

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.cards.statuscard.LiquidStatusType
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.navigation.ui.NewsDetailActionHost
import com.anto426.uniapp.navigation.ui.NewsDetailActions
import com.anto426.uniapp.ui.components.items.ItalianNewsLocaleList
import com.anto426.uniapp.ui.components.items.resolveNewsCategoryVisuals
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.document.components.RichMarkdownDocument
import com.anto426.uniapp.ui.document.isTrustedInAppDocumentUrl
import com.anto426.uniapp.ui.document.viewer.hasSupportedDocumentExtension
import com.anto426.uniapp.ui.services.resolveDocumentFormatTag
import com.anto426.uniapp.ui.share.rememberTextSharer
import com.anto426.uniapp.data.contract.NewsContentFormatter
import com.anto426.uniapp.data.contract.newsSourceUrlOrNull
import com.kyant.shapes.RoundedRectangle
import io.ktor.http.Url
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.Res
import uniapp.composeapp.generated.resources.ui_documents_open
import uniapp.composeapp.generated.resources.ui_news_attachment_document

@Composable
internal fun NewsDetailScreen(
    title: String,
    description: String,
    fullContent: String,
    newsKey: String = "",
    onBack: () -> Unit = {},
    category: String = "",
    publishedAt: String = "",
    sourceUrl: String? = null,
    type: LiquidStatusType = LiquidStatusType.Info,
    onOpenSource: ((String) -> Unit)? = null,
    onOpenDocument: ((url: String, title: String) -> Unit)? = null,
    newsDetailActionHost: NewsDetailActionHost? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cleanNewsTitle = remember(title) { NewsContentFormatter.formatTitle(title) }

    val attachmentFallbackLabel = stringResource(Res.string.ui_news_attachment_document)
    val openDocumentSubtitle = stringResource(Res.string.ui_documents_open)
    val formatted = remember(title, description, fullContent, sourceUrl, attachmentFallbackLabel) {
        NewsContentFormatter.formatArticle(
            title = title,
            rawDescription = description,
            rawContent = fullContent,
            sourceUrl = sourceUrl,
            attachmentFallbackLabel = attachmentFallbackLabel,
        )
    }

    val originalUrl = remember(sourceUrl) { sourceUrl.newsSourceUrlOrNull() }
    val visuals = resolveNewsCategoryVisuals(
        type = type,
        category = category,
        publishedAt = publishedAt,
    )

    val openLink: ((url: String, preferredTitle: String?) -> Unit)? = remember(
        onOpenDocument,
        onOpenSource,
        cleanNewsTitle,
    ) {
        if (onOpenDocument == null && onOpenSource == null) {
            null
        } else {
            { targetUrl, preferredTitle ->
                if (onOpenDocument != null && shouldOpenNewsUrlInDocumentViewer(targetUrl)) {
                    val resolvedTitle = preferredTitle?.trim()?.takeIf(String::isNotBlank)
                        ?: cleanNewsTitle
                    onOpenDocument(targetUrl, resolvedTitle)
                } else {
                    onOpenSource?.invoke(targetUrl)
                }
            }
        }
    }

    val shareText = rememberTextSharer()
    val onShare = remember(cleanNewsTitle, description, originalUrl, shareText) {
        {
            val payload = buildString {
                if (cleanNewsTitle.isNotBlank()) append(cleanNewsTitle).append("\n\n")
                if (description.isNotBlank()) append(description.trim()).append("\n\n")
                if (!originalUrl.isNullOrBlank()) append(originalUrl)
            }.trim()
            shareText(payload)
        }
    }

    val onOpenOriginal = remember(originalUrl, openLink, cleanNewsTitle) {
        if (originalUrl != null && openLink != null) {
            { openLink(originalUrl, cleanNewsTitle) }
        } else {
            null
        }
    }

    DisposableEffect(newsDetailActionHost, onOpenOriginal, onShare) {
        if (newsDetailActionHost != null) {
            val actions = NewsDetailActions(
                onOpenOriginal = onOpenOriginal,
                onShare = onShare,
            )
            newsDetailActionHost.register(actions)
            onDispose { newsDetailActionHost.unregister(actions) }
        } else {
            onDispose {}
        }
    }

    UniScreenColumn {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Testata essenziale e titolo di forte rilievo tipografico (senza contenitore card)
            UniAnimatedEntrance(order = 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = visuals.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = visuals.color,
                            maxLines = 1,
                        )
                        if (visuals.subtitle.isNotBlank()) {
                            Text(
                                text = "• ${visuals.subtitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (title.isNotBlank()) {
                        Text(
                            text = NewsContentFormatter.formatTitle(title),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                localeList = ItalianNewsLocaleList,
                                lineBreak = LineBreak.Simple,
                                hyphens = Hyphens.None,
                            ),
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 33.sp,
                            color = colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            LiquidHorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.25f))

            // 2. Corpo dell'articolo formattato direttamente su pagina
            val bodyMarkdown = formatted.articleMarkdown.ifBlank { formatted.summaryText }
            if (bodyMarkdown.isNotBlank()) {
                UniAnimatedEntrance(order = 1) {
                    RichMarkdownDocument(
                        markdown = bodyMarkdown,
                        localeList = ItalianNewsLocaleList,
                        onLinkClick = openLink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                    )
                }
            }

            // 3. Allegati / documenti estratti
            if (formatted.attachments.isNotEmpty() && openLink != null) {
                Spacer(Modifier.height(2.dp))
                LiquidHorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.25f))
                UniAnimatedEntrance(order = 2) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        formatted.attachments.forEach { attachment ->
                            val opensInDocumentEngine = remember(attachment.url, onOpenDocument) {
                                onOpenDocument != null && shouldOpenNewsUrlInDocumentViewer(attachment.url)
                            }
                            val host = remember(attachment.url) {
                                runCatching { Url(attachment.url).host.removePrefix("www.") }.getOrNull().orEmpty()
                            }
                            val formatTag = remember(attachment.url) {
                                resolveDocumentFormatTag(null, attachment.url)
                            }
                            val secondaryText = if (opensInDocumentEngine) openDocumentSubtitle else host
                            LiquidCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer(clip = false),
                                shape = RoundedRectangle(18.dp),
                                contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp),
                                border = BorderStroke(1.dp, visuals.color.copy(alpha = 0.16f)),
                                onClick = { openLink(attachment.url, attachment.label) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedRectangle(11.dp))
                                            .background(visuals.color.copy(alpha = 0.13f))
                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (formatTag == "WEB") LiquidIcons.Globe else LiquidIcons.Assignment,
                                                contentDescription = null,
                                                tint = visuals.color,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = formatTag,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = 0.4.sp,
                                                ),
                                                color = visuals.color,
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = attachment.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (secondaryText.isNotBlank()) {
                                            Text(
                                                text = secondaryText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = LiquidIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = visuals.color.copy(alpha = 0.78f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val nonViewerAssetExtensions = setOf(
    "zip", "rar", "7z", "tar", "gz",
    "jpg", "jpeg", "png", "gif", "webp", "svg", "bmp", "avif",
    "mp4", "mov", "webm", "mp3", "wav",
)

/**
 * Routes UniMol documents (PDF, DOCX/DOC, ODT, RTF, MD, TXT, or Strapi `/uploads/` assets)
 * directly to the in-app `doc-engine` [AppRoute.DocumentViewer] instead of the external browser.
 */
internal fun shouldOpenNewsUrlInDocumentViewer(rawUrl: String): Boolean {
    if (!isTrustedInAppDocumentUrl(rawUrl)) return false
    val cleanPath = rawUrl.trim().substringBefore('?').substringBefore('#')
    val ext = cleanPath.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    if (ext in nonViewerAssetExtensions) return false
    if (hasSupportedDocumentExtension(cleanPath)) return true
    return cleanPath.lowercase().contains("/uploads/")
}

internal fun formatNewsBody(
    description: String,
    fullContent: String,
    summaryHeading: String,
    articleHeading: String,
): String =
    NewsContentFormatter.formatMarkdownBody(
        description = description,
        fullContent = fullContent,
        summaryHeading = summaryHeading,
        articleHeading = articleHeading,
    )
