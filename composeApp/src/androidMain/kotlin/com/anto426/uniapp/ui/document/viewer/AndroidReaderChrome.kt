package com.anto426.uniapp.ui.document.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButton
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButtonVariant
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.interaction.liquidClickable
import com.anto426.liquidmonet.components.navigation.floatingtoolbar.LiquidFloatingToolbar
import com.anto426.liquidmonet.components.navigation.floatingtoolbar.LiquidToolbarAction
import com.anto426.liquidmonet.glass.LiquidGlass
import com.anto426.liquidmonet.glass.LiquidGlassBackdropPolicy
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.motion.LiquidMotion
import com.anto426.liquidmonet.motion.animateLiquidFloatAsState
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.shapes.Capsule
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

/**
 * Apple QuickLook-inspired unified compact top bar:
 * Single translucent LiquidGlass capsule with Back, Document Title + live metadata subtitle,
 * and 3 intuitive 1-tap actions (Search, Share PDF, Options).
 * Uses [animateLiquidFloatAsState] and unmounts hidden chrome so it never intercepts touches over the PDF.
 */
@Composable
internal fun ReaderTopChrome(
    title: String,
    subtitle: String?,
    visible: Boolean,
    backdropState: Backdrop?,
    isSearchActive: Boolean,
    searchQuery: String,
    isSearching: Boolean,
    hitCount: Int,
    activeHitIndex: Int,
    isSharingPdf: Boolean,
    onBack: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNextHit: () -> Unit,
    onPrevHit: () -> Unit,
    onOpenSearchResults: () -> Unit,
    onOpenSettings: () -> Unit,
    onSharePdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibilityProgress by animateLiquidFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = LiquidMotion.tween(LiquidMotion.FastDurationMillis),
        label = "ReaderTopChromeVisibility",
    )
    if (visibilityProgress <= 0.01f) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = visibilityProgress
                translationY = (1f - visibilityProgress) * (-24.dp.toPx())
            },
    ) {
        if (!isSearchActive) {
            DocumentViewerFloatingHeader(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                backdropState = backdropState,
                trailingActions = {
                    LiquidIconButton(
                        icon = LiquidIcons.Search,
                        onClick = { onToggleSearch(true) },
                        size = 40.dp,
                        iconSize = 19.dp,
                        variant = LiquidIconButtonVariant.Ghost,
                        contentDescription = stringResource(Res.string.ui_document_viewer_search_word),
                    )
                    if (isSharingPdf) {
                        Box(
                            modifier = Modifier.size(40.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LiquidLoading(
                                size = LiquidLoadingSize.Small,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        LiquidIconButton(
                            icon = LiquidIcons.Share,
                            onClick = onSharePdf,
                            size = 40.dp,
                            iconSize = 19.dp,
                            variant = LiquidIconButtonVariant.Ghost,
                            contentDescription = stringResource(Res.string.ui_document_viewer_share_pdf),
                        )
                    }
                    LiquidIconButton(
                        icon = LiquidIcons.MoreVert,
                        onClick = onOpenSettings,
                        size = 40.dp,
                        iconSize = 19.dp,
                        variant = LiquidIconButtonVariant.Ghost,
                        contentDescription = stringResource(Res.string.ui_document_viewer_appearance_title),
                    )
                },
            )
        } else {
            InlineSearchFloatingBar(
                backdropState = backdropState,
                query = searchQuery,
                isSearching = isSearching,
                hitCount = hitCount,
                activeHitIndex = activeHitIndex,
                onQueryChange = onSearchQueryChange,
                onPrevHit = onPrevHit,
                onNextHit = onNextHit,
                onOpenResults = onOpenSearchResults,
                onClose = { onToggleSearch(false) },
            )
        }
    }
}

@Composable
private fun InlineSearchFloatingBar(
    backdropState: Backdrop?,
    query: String,
    isSearching: Boolean,
    hitCount: Int,
    activeHitIndex: Int,
    onQueryChange: (String) -> Unit,
    onPrevHit: () -> Unit,
    onNextHit: () -> Unit,
    onOpenResults: () -> Unit,
    onClose: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val barShape = remember { Capsule() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        LiquidGlass(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            backdrop = backdropState ?: emptyBackdrop(),
            backdropPolicy = if (backdropState != null) {
                LiquidGlassBackdropPolicy.ExplicitFirst
            } else {
                LiquidGlassBackdropPolicy.SceneFirst
            },
            containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
            shape = barShape,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = LiquidIcons.Search,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.ui_document_viewer_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onNextHit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }

                when {
                    isSearching -> {
                        LiquidLoading(
                            size = LiquidLoadingSize.Small,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(16.dp),
                        )
                    }

                    query.isNotBlank() && hitCount > 0 -> {
                        Box(
                            modifier = Modifier
                                .clip(barShape)
                                .background(colorScheme.primary.copy(alpha = 0.16f))
                                .liquidClickable(
                                    shape = barShape,
                                    role = Role.Button,
                                    onClick = onOpenResults,
                                )
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${activeHitIndex + 1}/$hitCount",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }

                    query.trim().length >= 2 -> {
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }

                if (hitCount > 1) {
                    LiquidIconButton(
                        icon = LiquidIcons.KeyboardArrowUp,
                        onClick = onPrevHit,
                        size = 36.dp,
                        iconSize = 18.dp,
                        variant = LiquidIconButtonVariant.Ghost,
                        contentDescription = stringResource(Res.string.ui_document_viewer_search_all_results),
                    )
                    LiquidIconButton(
                        icon = LiquidIcons.KeyboardArrowDown,
                        onClick = onNextHit,
                        size = 36.dp,
                        iconSize = 18.dp,
                        variant = LiquidIconButtonVariant.Ghost,
                        contentDescription = stringResource(Res.string.ui_document_viewer_search_all_results),
                    )
                }

                LiquidIconButton(
                    icon = LiquidIcons.Close,
                    onClick = onClose,
                    size = 40.dp,
                    iconSize = 19.dp,
                    variant = LiquidIconButtonVariant.Ghost,
                    contentDescription = stringResource(Res.string.ui_search_close),
                )
            }
        }
    }
}

/**
 * Minimal Apple QuickLook floating bottom pill:
 * - Shows a compact floating LiquidGlass capsule with page position (`3 / 14`) on multi-page docs:
 *   tap to open the Pages/Outline/Notes navigator, or drag horizontally across the pill to scrub pages.
 * - When zoomed >= 112%, places a companion zoom reset pill right beside it.
 * - Uses [animateLiquidFloatAsState] and unmounts hidden pills so they never steal touches.
 */
@Composable
internal fun ReaderQuickLookBottomPill(
    visible: Boolean,
    backdropState: Backdrop?,
    currentPage: Int,
    pageCount: Int,
    zoomScale: Float,
    onScrubPage: (Int) -> Unit,
    onOpenNavigator: () -> Unit,
    onResetZoom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val capsuleShape = remember { Capsule() }
    val backdropPolicy = if (backdropState != null) {
        LiquidGlassBackdropPolicy.ExplicitFirst
    } else {
        LiquidGlassBackdropPolicy.SceneFirst
    }
    val isZoomed = zoomScale >= DOCUMENT_ZOOM_SNAP_THRESHOLD
    val hasContent = pageCount > 1 || isZoomed
    val latestCurrentPage = rememberUpdatedState(currentPage)
    val latestOnScrubPage = rememberUpdatedState(onScrubPage)
    var dragCarryPx by remember { mutableFloatStateOf(0f) }

    val visibilityProgress by animateLiquidFloatAsState(
        targetValue = if (visible && hasContent) 1f else 0f,
        animationSpec = LiquidMotion.tween(LiquidMotion.FastDurationMillis),
        label = "ReaderBottomPillVisibility",
    )
    if (visibilityProgress <= 0.01f) return
    Box(
        modifier = modifier.graphicsLayer {
            alpha = visibilityProgress
            translationY = (1f - visibilityProgress) * (24.dp.toPx())
        },
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pageCount > 1) {
                val pageCounterDesc = stringResource(
                    Res.string.ui_document_viewer_page_of,
                    currentPage + 1,
                    pageCount,
                )
                LiquidGlass(
                    modifier = Modifier
                        .liquidClickable(
                            shape = capsuleShape,
                            role = Role.Button,
                            onClick = onOpenNavigator,
                        )
                        .pointerInput(pageCount) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragCarryPx = 0f },
                                onDragEnd = { dragCarryPx = 0f },
                                onDragCancel = { dragCarryPx = 0f },
                            ) { change, dragAmount ->
                                change.consume()
                                dragCarryPx += dragAmount
                                val stepPx = 22.dp.toPx()
                                val deltaPages = (dragCarryPx / stepPx).toInt()
                                if (deltaPages != 0) {
                                    dragCarryPx -= deltaPages * stepPx
                                    val next = (latestCurrentPage.value + deltaPages)
                                        .coerceIn(0, pageCount - 1)
                                    if (next != latestCurrentPage.value) {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        latestOnScrubPage.value(next)
                                    }
                                }
                            }
                        }
                        .semantics(mergeDescendants = true) {
                            contentDescription = pageCounterDesc
                        },
                    backdrop = backdropState ?: emptyBackdrop(),
                    backdropPolicy = backdropPolicy,
                    containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
                    shape = capsuleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = LiquidIcons.MenuBook,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${currentPage + 1} / $pageCount",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = LiquidIcons.KeyboardArrowUp,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            if (isZoomed) {
                val zoomPercent = "${(zoomScale * 100f).roundToInt()}%"
                val resetDesc = stringResource(Res.string.ui_document_viewer_reset_zoom)
                LiquidGlass(
                    modifier = Modifier
                        .liquidClickable(
                            shape = capsuleShape,
                            role = Role.Button,
                            onClick = onResetZoom,
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = "$zoomPercent · $resetDesc"
                        },
                    backdrop = backdropState ?: emptyBackdrop(),
                    backdropPolicy = backdropPolicy,
                    containerColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
                    shape = capsuleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = zoomPercent,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = LiquidIcons.Close,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Single-row floating LiquidFloatingToolbar for text selection actions (replaces the bottom pill
 * only while text is selected via long-press).
 */
@Composable
internal fun ReaderSelectionBar(
    backdropState: Backdrop?,
    onCopy: () -> Unit,
    onExpandLine: () -> Unit,
    onSearchSelection: () -> Unit,
    onShareSelection: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copyLabel = stringResource(Res.string.ui_document_viewer_copy)
    val lineLabel = stringResource(Res.string.ui_document_viewer_select_line)
    val searchLabel = stringResource(Res.string.ui_document_viewer_search_word)
    val shareLabel = stringResource(Res.string.ui_document_viewer_share_text)
    val closeLabel = stringResource(Res.string.ui_ticket_close)

    LiquidFloatingToolbar(
        actions = listOf(
            LiquidToolbarAction(
                icon = LiquidIcons.Copy,
                contentDescription = copyLabel,
                label = copyLabel,
                selected = true,
                onClick = onCopy,
            ),
            LiquidToolbarAction(
                icon = LiquidIcons.Assignment,
                contentDescription = lineLabel,
                onClick = onExpandLine,
            ),
            LiquidToolbarAction(
                icon = LiquidIcons.Search,
                contentDescription = searchLabel,
                onClick = onSearchSelection,
            ),
            LiquidToolbarAction(
                icon = LiquidIcons.Share,
                contentDescription = shareLabel,
                onClick = onShareSelection,
            ),
            LiquidToolbarAction(
                icon = LiquidIcons.Close,
                contentDescription = closeLabel,
                onClick = onDismiss,
            ),
        ),
        backdrop = backdropState ?: emptyBackdrop(),
        backdropPolicy = if (backdropState != null) {
            LiquidGlassBackdropPolicy.ExplicitFirst
        } else {
            LiquidGlassBackdropPolicy.SceneFirst
        },
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}
