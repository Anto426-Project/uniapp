package com.anto426.uniapp.ui.document.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anto426.docengine.DocumentMetadata
import com.anto426.docengine.PageAnnotation
import com.anto426.docengine.PageInfo
import com.anto426.docengine.ReadingTheme
import com.anto426.docengine.SearchHit
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButton
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButtonVariant
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingStyle
import com.anto426.liquidmonet.components.feedback.sheet.LiquidSheet
import com.anto426.liquidmonet.components.interaction.liquidClickable
import com.anto426.liquidmonet.components.selection.chip.LiquidChip
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegment
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegmentedControl
import com.anto426.liquidmonet.components.selection.segmentedcontrol.LiquidSegmentedControlSize
import com.anto426.liquidmonet.glass.LiquidGlassBackdropPolicy
import com.anto426.liquidmonet.glass.LiquidGlassLegibility
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.ui.components.layout.UniHorizontalChipRow
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.anto426.uniapp.ui.document.CachedDocumentEntry
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
private fun rememberReaderSheetBackdrop(): Backdrop {
    val colorScheme = MaterialTheme.colorScheme
    val base = colorScheme.surfaceContainerLow
    val accentTint = colorScheme.primary.copy(alpha = 0.06f)
    return rememberCanvasBackdrop {
        drawRect(base)
        drawRect(accentTint)
    }
}

/**
 * Clean Pages / Outline / Notes browser sheet.
 * Uses the app scene backdrop (`SceneFirst` + `Standard` legibility) so sheets and inner controls
 * maintain crisp contrast over bright white PDF pages.
 */
@Composable
internal fun DocumentNavigatorSheet(
    entry: CachedDocumentEntry,
    pages: List<PageInfo>,
    outline: List<FlatOutlineNode>,
    annotations: List<PageAnnotation>,
    currentPage: Int,
    readingTheme: ReadingTheme,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val availableTabs = remember(outline.isNotEmpty(), annotations.isNotEmpty()) {
        buildList {
            add(DocumentNavigatorTab.PAGES)
            if (outline.isNotEmpty()) add(DocumentNavigatorTab.OUTLINE)
            if (annotations.isNotEmpty()) add(DocumentNavigatorTab.NOTES)
        }
    }
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeTabIndex = selectedTabIndex.coerceIn(0, availableTabs.lastIndex)
    val activeTab = availableTabs[safeTabIndex]

    val tabSegments = availableTabs.map { tab ->
        when (tab) {
            DocumentNavigatorTab.PAGES -> LiquidSegment(
                label = stringResource(Res.string.ui_document_viewer_pages_grid),
                icon = LiquidIcons.Assignment,
            )
            DocumentNavigatorTab.OUTLINE -> LiquidSegment(
                label = stringResource(Res.string.ui_document_viewer_outline_title),
                icon = LiquidIcons.MenuBook,
            )
            DocumentNavigatorTab.NOTES -> LiquidSegment(
                label = stringResource(Res.string.ui_document_viewer_annotations),
                badge = annotations.size.toString(),
                icon = LiquidIcons.SpeechBubble,
            )
        }
    }

    val sheetTitle = stringResource(
        if (tabSegments.size > 1) Res.string.ui_document_viewer_navigator_title
        else Res.string.ui_document_viewer_pages_grid,
    )
    val sheetSubtitle = if (pages.size == 1) {
        stringResource(Res.string.ui_document_viewer_page_single)
    } else {
        stringResource(Res.string.ui_document_viewer_page_counter, pages.size)
    }

    val sheetColorScheme = MaterialTheme.colorScheme
    val sheetBackdrop = rememberReaderSheetBackdrop()
    LiquidSheet(
        onDismissRequest = onDismiss,
        title = sheetTitle,
        subtitle = sheetSubtitle,
        backdrop = sheetBackdrop,
        backdropPolicy = LiquidGlassBackdropPolicy.ExplicitFirst,
        legibility = LiquidGlassLegibility.Standard,
        containerColor = sheetColorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tabSegments.size > 1) {
                LiquidSegmentedControl(
                    segments = tabSegments,
                    selectedIndex = safeTabIndex,
                    onSegmentSelected = { selectedTabIndex = it },
                    size = LiquidSegmentedControlSize.Compact,
                )
            }

            when (activeTab) {
                DocumentNavigatorTab.PAGES -> {
                    PagesThumbnailGrid(
                        entry = entry,
                        pages = pages,
                        currentPage = currentPage,
                        readingTheme = readingTheme,
                        onSelectPage = { pageIndex ->
                            onSelectPage(pageIndex)
                            onDismiss()
                        },
                    )
                }

                DocumentNavigatorTab.OUTLINE -> {
                    OutlineList(
                        nodes = outline,
                        onSelectPage = { pageIndex ->
                            onSelectPage(pageIndex)
                            onDismiss()
                        },
                    )
                }

                DocumentNavigatorTab.NOTES -> {
                    AnnotationsList(
                        annotations = annotations,
                        onSelectPage = { pageIndex ->
                            onSelectPage(pageIndex)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PagesThumbnailGrid(
    entry: CachedDocumentEntry,
    pages: List<PageInfo>,
    currentPage: Int,
    readingTheme: ReadingTheme,
    onSelectPage: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { RoundedRectangle(14.dp) }
    val thumbShape = remember { RoundedRectangle(10.dp) }
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = currentPage.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 96.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = pages,
            key = { page -> page.index },
            contentType = { "page-thumb" },
        ) { page ->
            val isCurrent = page.index == currentPage
            var thumb by remember(entry, page.index, readingTheme) {
                mutableStateOf(entry.getCachedThumbnail(page.index, readingTheme))
            }
            LaunchedEffect(entry, page.index, readingTheme) {
                if (thumb == null) {
                    thumb = entry.getOrRenderThumbnail(page.index, readingTheme)
                }
            }
            val thumbPainter = remember(thumb) {
                thumb?.let { BitmapPainter(image = it, filterQuality = FilterQuality.Low) }
            }
            val aspect = (page.width / page.height.coerceAtLeast(1f)).coerceIn(0.6f, 1.4f)

            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(clip = false)
                    .semantics(mergeDescendants = true) { selected = isCurrent },
                shape = cardShape,
                border = if (isCurrent) {
                    BorderStroke(1.5.dp, colorScheme.primary)
                } else {
                    BorderStroke(0.5.dp, colorScheme.outlineVariant.copy(alpha = 0.25f))
                },
                contentPadding = PaddingValues(6.dp),
                onClick = { onSelectPage(page.index) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .clip(thumbShape)
                            .background(colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumbPainter != null) {
                            Image(
                                painter = thumbPainter,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LiquidLoading(
                                style = LiquidLoadingStyle.Dots,
                                size = LiquidLoadingSize.Small,
                            )
                        }
                    }
                    Text(
                        text = "${page.index + 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlineList(
    nodes: List<FlatOutlineNode>,
    onSelectPage: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { RoundedRectangle(14.dp) }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(
            items = nodes,
            key = { index, node -> "outline|$index|${node.page}|${node.title}" },
            contentType = { _, _ -> "outline-item" },
        ) { _, node ->
            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(clip = false),
                shape = cardShape,
                contentPadding = PaddingValues(
                    start = (12 + node.depth * 14).dp,
                    end = 12.dp,
                    top = 11.dp,
                    bottom = 11.dp,
                ),
                onClick = { onSelectPage(node.page) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (node.depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    LiquidBadge(
                        text = "${node.page + 1}",
                        containerColor = colorScheme.primary.copy(alpha = 0.16f),
                        contentColor = colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnotationsList(
    annotations: List<PageAnnotation>,
    onSelectPage: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { RoundedRectangle(18.dp) }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(
            items = annotations,
            key = { index, ann -> "ann|$index|${ann.page}|${ann.subtype}" },
            contentType = { _, _ -> "annotation-item" },
        ) { _, ann ->
            val pageLabel = stringResource(Res.string.ui_document_viewer_page_short, ann.page + 1)
            val title = ann.author?.takeIf(String::isNotBlank) ?: ann.subtype
            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(clip = false),
                shape = cardShape,
                contentPadding = PaddingValues(0.dp),
            ) {
                SheetActionRow(
                    title = title,
                    subtitle = ann.contents?.trim()?.takeIf(String::isNotBlank),
                    icon = LiquidIcons.SpeechBubble,
                    iconTint = colorScheme.primary,
                    onClick = { onSelectPage(ann.page) },
                    trailingBadge = pageLabel,
                    showDivider = false,
                )
            }
        }
    }
}

/**
 * Reading & Quick Actions sheet:
 * - 4 interactive theme tiles (Original, Sepia, Dark, Contrast)
 * - High-contrast Reading Mode segmented control (Continuous / Single page)
 * - 1-handed Zoom stepper (- / 100% / +)
 * - Grouped actions (Rotate 90° with degree badge, Copy page text, Open in browser)
 * - Clean singular/plural document summary footer
 */
@Composable
internal fun DocumentSettingsSheet(
    metadata: DocumentMetadata,
    readingTheme: ReadingTheme,
    viewMode: ReaderViewMode,
    rotationDegrees: Int,
    zoomScale: Float,
    onSelectTheme: (ReadingTheme) -> Unit,
    onSelectViewMode: (ReaderViewMode) -> Unit,
    onStepZoom: (Float) -> Unit,
    onResetZoom: () -> Unit,
    onRotate90: () -> Unit,
    onCopyPageText: () -> Unit,
    onOpenExternally: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val groupShape = remember { RoundedRectangle(22.dp) }
    val zoomPillShape = remember { Capsule() }

    val themeChoices = listOf(
        Triple(ReadingTheme.ORIGINAL, stringResource(Res.string.ui_document_viewer_theme_original), Color(0xFFFAFAFC) to Color(0xFF1E222B)),
        Triple(ReadingTheme.SEPIA, stringResource(Res.string.ui_document_viewer_theme_sepia), Color(0xFFF6EFE0) to Color(0xFF5D462B)),
        Triple(ReadingTheme.DARK, stringResource(Res.string.ui_document_viewer_theme_dark), Color(0xFF1D2026) to Color(0xFFE6EAF2)),
        Triple(ReadingTheme.HIGH_CONTRAST_DARK, stringResource(Res.string.ui_document_viewer_theme_contrast), Color(0xFF000000) to Color(0xFFFFFFFF)),
    )

    val pageCountLabel = if (metadata.pageCount == 1) {
        stringResource(Res.string.ui_document_viewer_page_single)
    } else {
        stringResource(Res.string.ui_document_viewer_page_counter, metadata.pageCount)
    }
    val summaryLine = buildList {
        add(metadata.sourceFormat.name)
        add(pageCountLabel)
        if (metadata.fileSizeBytes > 0) {
            add(formatDocumentFileSize(metadata.fileSizeBytes))
        }
        metadata.author?.trim()?.takeIf(String::isNotBlank)?.let(::add)
    }.joinToString(" · ")

    val zoomPercent = "${(zoomScale * 100f).roundToInt()}%"
    val canZoomOut = zoomScale > DOCUMENT_MIN_ZOOM + 0.05f
    val canZoomIn = zoomScale < DOCUMENT_MAX_ZOOM - 0.05f
    val normalizedRotation = ((rotationDegrees % 360) + 360) % 360

    val sheetBackdrop = rememberReaderSheetBackdrop()
    LiquidSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.ui_document_viewer_appearance_title),
        backdrop = sheetBackdrop,
        backdropPolicy = LiquidGlassBackdropPolicy.ExplicitFirst,
        legibility = LiquidGlassLegibility.Standard,
        containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Reading Theme Tiles (Originale, Seppia, Scuro, Contrasto)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                themeChoices.forEach { (theme, label, colors) ->
                    key(theme) {
                        ThemeLiquidCard(
                            label = label,
                            swatchSurface = colors.first,
                            swatchInk = colors.second,
                            selected = readingTheme == theme,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTheme(theme)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 2. Reading Mode Segmented Control (Continuo / Pagina singola)
            val continuousLabel = stringResource(Res.string.ui_document_viewer_mode_continuous)
            val singlePageLabel = stringResource(Res.string.ui_document_viewer_mode_single_page)
            val viewModeSegments = remember(continuousLabel, singlePageLabel) {
                listOf(
                    LiquidSegment(label = continuousLabel),
                    LiquidSegment(label = singlePageLabel),
                )
            }
            LiquidSegmentedControl(
                segments = viewModeSegments,
                selectedIndex = if (viewMode == ReaderViewMode.CONTINUOUS) 0 else 1,
                onSegmentSelected = { idx ->
                    val target = if (idx == 0) ReaderViewMode.CONTINUOUS else ReaderViewMode.SINGLE_PAGE
                    if (target != viewMode) onSelectViewMode(target)
                },
                size = LiquidSegmentedControlSize.Medium,
            )

            // 3. Compact 1-Handed Zoom Control
            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(clip = false),
                shape = groupShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = LiquidIcons.Search,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.liquidIconContainer(
                                containerSize = 34.dp,
                                iconSize = 18.dp,
                                containerColor = colorScheme.primary.copy(alpha = 0.16f),
                                shape = RoundedRectangle(10.dp),
                            ),
                        )
                        Text(
                            text = stringResource(Res.string.ui_document_viewer_zoom_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        LiquidIconButton(
                            icon = LiquidIcons.Remove,
                            onClick = { onStepZoom(-0.5f) },
                            enabled = canZoomOut,
                            size = 36.dp,
                            iconSize = 18.dp,
                            variant = LiquidIconButtonVariant.Standard,
                            contentDescription = stringResource(Res.string.ui_document_viewer_reset_zoom),
                        )
                        Box(
                            modifier = Modifier
                                .clip(zoomPillShape)
                                .background(
                                    if (canZoomOut) colorScheme.primary.copy(alpha = 0.16f)
                                    else colorScheme.onSurface.copy(alpha = 0.06f),
                                )
                                .liquidClickable(
                                    shape = zoomPillShape,
                                    role = Role.Button,
                                    enabled = canZoomOut,
                                    onClick = onResetZoom,
                                )
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = zoomPercent,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = if (canZoomOut) colorScheme.primary else colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                        LiquidIconButton(
                            icon = LiquidIcons.Add,
                            onClick = { onStepZoom(+0.5f) },
                            enabled = canZoomIn,
                            size = 36.dp,
                            iconSize = 18.dp,
                            variant = LiquidIconButtonVariant.Standard,
                            contentDescription = stringResource(Res.string.ui_document_viewer_zoom_label),
                        )
                    }
                }
            }

            // 4. Grouped Actions Card
            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(clip = false),
                shape = groupShape,
                contentPadding = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SheetActionRow(
                        title = stringResource(Res.string.ui_document_viewer_rotate),
                        icon = LiquidIcons.Refresh,
                        iconTint = colorScheme.primary,
                        trailingBadge = "$normalizedRotation°",
                        onClick = onRotate90,
                        showDivider = true,
                    )
                    SheetActionRow(
                        title = stringResource(Res.string.ui_document_viewer_copy_page_text),
                        icon = LiquidIcons.Copy,
                        iconTint = colorScheme.secondary,
                        onClick = {
                            onCopyPageText()
                            onDismiss()
                        },
                        showDivider = true,
                    )
                    SheetActionRow(
                        title = stringResource(Res.string.ui_document_viewer_open_external),
                        icon = LiquidIcons.OpenInNew,
                        iconTint = colorScheme.tertiary,
                        onClick = {
                            onDismiss()
                            onOpenExternally()
                        },
                        showDivider = false,
                    )
                }
            }

            // 5. Compact 1-line document metadata footer
            Text(
                text = summaryLine,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun ThemeLiquidCard(
    label: String,
    swatchSurface: Color,
    swatchInk: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { RoundedRectangle(18.dp) }
    val swatchShape = remember { RoundedRectangle(11.dp) }

    LiquidCard(
        modifier = modifier
            .graphicsLayer(clip = false)
            .semantics(mergeDescendants = true) { this.selected = selected },
        shape = cardShape,
        border = if (selected) {
            BorderStroke(1.5.dp, colorScheme.primary)
        } else {
            BorderStroke(0.5.dp, colorScheme.outlineVariant.copy(alpha = 0.28f))
        },
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(swatchShape)
                    .background(swatchSurface)
                    .border(
                        width = 0.5.dp,
                        color = swatchInk.copy(alpha = 0.16f),
                        shape = swatchShape,
                    )
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Aa",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = swatchInk,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colorScheme.primary else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetActionRow(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailingBadge: String? = null,
    showDivider: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rowShape = remember { RoundedRectangle(14.dp) }
    val iconShape = remember { RoundedRectangle(10.dp) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidClickable(shape = rowShape, role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.liquidIconContainer(
                    containerSize = 34.dp,
                    iconSize = 18.dp,
                    containerColor = iconTint.copy(alpha = 0.16f),
                    shape = iconShape,
                ),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!trailingBadge.isNullOrBlank()) {
                LiquidBadge(
                    text = trailingBadge,
                    containerColor = colorScheme.primary.copy(alpha = 0.16f),
                    contentColor = colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = LiquidIcons.ChevronRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (showDivider) {
            LiquidHorizontalDivider(
                modifier = Modifier.padding(start = 60.dp, end = 14.dp),
                color = colorScheme.onSurface.copy(alpha = 0.08f),
            )
        }
    }
}

/**
 * Full search results sheet with optional Case-Sensitive / Whole-Word filter chips.
 */
@Composable
internal fun DocumentSearchResultsSheet(
    query: String,
    hits: List<SearchHit>,
    activeHitIndex: Int,
    caseSensitive: Boolean,
    wholeWords: Boolean,
    onToggleCaseSensitive: () -> Unit,
    onToggleWholeWords: () -> Unit,
    onSelectHit: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rowShape = remember { RoundedRectangle(14.dp) }

    val sheetBackdrop = rememberReaderSheetBackdrop()
    LiquidSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.ui_document_viewer_search_all_results),
        subtitle = stringResource(Res.string.ui_document_viewer_search_matches, hits.size),
        backdrop = sheetBackdrop,
        backdropPolicy = LiquidGlassBackdropPolicy.ExplicitFirst,
        legibility = LiquidGlassLegibility.Standard,
        containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UniHorizontalChipRow(bleed = 0.dp) {
                LiquidChip(
                    label = stringResource(Res.string.ui_document_viewer_search_case),
                    selected = caseSensitive,
                    leadingIcon = if (caseSensitive) LiquidIcons.Check else null,
                    onClick = onToggleCaseSensitive,
                )
                LiquidChip(
                    label = stringResource(Res.string.ui_document_viewer_search_whole_word),
                    selected = wholeWords,
                    leadingIcon = if (wholeWords) LiquidIcons.Check else null,
                    onClick = onToggleWholeWords,
                )
            }

            if (hits.isEmpty()) {
                UniExpressiveStatusState(
                    title = stringResource(Res.string.ui_document_viewer_search_empty),
                    description = query,
                    inline = true,
                    mainIcon = LiquidIcons.Search,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(
                        items = hits,
                        key = { index, hit -> "hit|$index|${hit.page}" },
                        contentType = { _, _ -> "search-hit" },
                    ) { index, hit ->
                        val isCurrent = index == activeHitIndex
                        val pageLabel = stringResource(Res.string.ui_document_viewer_page_short, hit.page + 1)

                        LiquidCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer(clip = false),
                            shape = rowShape,
                            border = if (isCurrent) {
                                BorderStroke(1.25.dp, colorScheme.primary)
                            } else {
                                null
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            onClick = {
                                onSelectHit(index)
                                onDismiss()
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = hit.snippet.trim().ifBlank { pageLabel },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    color = colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                LiquidBadge(
                                    text = pageLabel,
                                    containerColor = colorScheme.primary.copy(alpha = 0.16f),
                                    contentColor = colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
