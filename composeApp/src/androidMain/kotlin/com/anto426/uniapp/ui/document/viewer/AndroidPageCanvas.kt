package com.anto426.uniapp.ui.document.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anto426.docengine.PageInfo
import com.anto426.docengine.PageLink
import com.anto426.docengine.PageRect
import com.anto426.docengine.ReadingTheme
import com.anto426.docengine.SearchHit
import com.anto426.docengine.TextSelection
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingStyle
import com.anto426.uniapp.ui.document.CachedDocumentEntry
import com.anto426.uniapp.ui.document.PageRenderKey
import com.kyant.shapes.RoundedRectangle

/**
 * Renders a single GPU hardware page bitmap with zero decorative Canvas nodes:
 * search highlights and text-selection quads are painted directly in [Modifier.drawWithContent].
 *
 * Interaction model:
 * - Single tap: opens a hit link if present, otherwise toggles floating Liquid Glass chrome.
 * - Double tap: springs smoothly between 1x and 2.2x zoom around the tapped point.
 * - Long press: selects the word at the touch coordinates via `docengine`.
 */
@Composable
internal fun AndroidDocumentPageItem(
    entry: CachedDocumentEntry,
    pageInfo: PageInfo,
    zoomBucket: Int,
    readingTheme: ReadingTheme,
    rotationDegrees: Int,
    palette: DocumentCanvasPalette,
    pageHits: List<SearchHit>,
    activeSearchHit: SearchHit?,
    activeSelection: TextSelection?,
    onToggleChrome: () -> Unit,
    onDoubleTapZoom: (tapOffset: Offset, pageSize: IntSize) -> Unit,
    onLinkTap: (PageLink) -> Unit,
    onLongPressAt: (pageIndex: Int, docX: Float, docY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageIndex = pageInfo.index
    val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
    val isQuarterTurn = normalizedRotation == 90 || normalizedRotation == 270
    val rawAspect = (pageInfo.width / pageInfo.height.coerceAtLeast(1f)).coerceIn(0.42f, 2.4f)
    val effectiveAspect = if (isQuarterTurn) (1f / rawAspect).coerceIn(0.42f, 2.4f) else rawAspect

    val renderKey = remember(pageIndex, zoomBucket, readingTheme) {
        PageRenderKey(pageIndex = pageIndex, zoomBucket = zoomBucket, theme = readingTheme)
    }
    var bitmap by remember(entry, pageIndex, readingTheme) {
        mutableStateOf(entry.getBestAvailableBitmap(pageIndex, zoomBucket, readingTheme))
    }
    var links by remember(entry, pageIndex) { mutableStateOf<List<PageLink>>(emptyList()) }

    LaunchedEffect(entry, renderKey) {
        val exact = entry.getCachedBitmap(renderKey)
        if (exact != null) {
            bitmap = exact
        } else {
            val rendered = entry.getOrRenderPage(pageInfo, zoomBucket, readingTheme)
            if (rendered != null) {
                bitmap = rendered
            }
        }
    }

    LaunchedEffect(entry, pageIndex) {
        links = entry.getOrLoadLinks(pageIndex)
    }

    val latestLinks = rememberUpdatedState(links)
    val latestOnToggleChrome = rememberUpdatedState(onToggleChrome)
    val latestOnDoubleTapZoom = rememberUpdatedState(onDoubleTapZoom)
    val latestOnLinkTap = rememberUpdatedState(onLinkTap)
    val latestOnLongPress = rememberUpdatedState(onLongPressAt)

    val pageShape = remember { RoundedRectangle(8.dp) }
    val painter = remember(bitmap) {
        bitmap?.let { BitmapPainter(image = it, filterQuality = FilterQuality.Medium) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(effectiveAspect)
            .shadow(
                elevation = 1.5.dp,
                shape = pageShape,
                clip = false,
            )
            .clip(pageShape)
            .background(palette.pagePlaceholder)
            .border(0.5.dp, palette.pageBorder, pageShape)
            .pointerInput(pageIndex, normalizedRotation, pageInfo.width, pageInfo.height) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        val docPoint = viewOffsetToPagePoint(
                            offset = tapOffset,
                            viewSize = size,
                            pageWidth = pageInfo.width,
                            pageHeight = pageInfo.height,
                            rotationDegrees = normalizedRotation,
                        )
                        val hitLink = docPoint?.let { (dx, dy) ->
                            latestLinks.value.firstOrNull { link -> link.rect.contains(dx, dy) }
                        }
                        if (hitLink != null) {
                            latestOnLinkTap.value(hitLink)
                        } else {
                            latestOnToggleChrome.value()
                        }
                    },
                    onDoubleTap = { tapOffset ->
                        latestOnDoubleTapZoom.value(tapOffset, size)
                    },
                    onLongPress = { pressOffset ->
                        val docPoint = viewOffsetToPagePoint(
                            offset = pressOffset,
                            viewSize = size,
                            pageWidth = pageInfo.width,
                            pageHeight = pageInfo.height,
                            rotationDegrees = normalizedRotation,
                        )
                        if (docPoint != null) {
                            latestOnLongPress.value(pageIndex, docPoint.first, docPoint.second)
                        }
                    },
                )
            }
            .drawWithContent {
                drawContent()
                if (pageInfo.width <= 0f || pageInfo.height <= 0f) return@drawWithContent
                val hasHighlights = pageHits.isNotEmpty() || (activeSelection != null && activeSelection.page == pageIndex)
                if (!hasHighlights) return@drawWithContent

                val cornerPx = 3.dp.toPx()
                val strokePx = 1.5.dp.toPx()

                for (hit in pageHits) {
                    val isActiveHit = activeSearchHit === hit
                    val fillColor = if (isActiveHit) palette.activeSearchHighlight else palette.searchHighlight
                    for (rect in hit.rects) {
                        val (topLeft, rectSize) = pageRectToViewBounds(
                            rect = rect,
                            viewSize = size,
                            pageWidth = pageInfo.width,
                            pageHeight = pageInfo.height,
                            rotationDegrees = normalizedRotation,
                        )
                        drawRoundRect(
                            color = fillColor,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                        )
                        if (isActiveHit) {
                            drawRoundRect(
                                color = palette.selectionBorder,
                                topLeft = topLeft,
                                size = rectSize,
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                style = Stroke(width = strokePx),
                            )
                        }
                    }
                }

                if (activeSelection != null && activeSelection.page == pageIndex) {
                    for (rect in activeSelection.rects) {
                        val (topLeft, rectSize) = pageRectToViewBounds(
                            rect = rect,
                            viewSize = size,
                            pageWidth = pageInfo.width,
                            pageHeight = pageInfo.height,
                            rotationDegrees = normalizedRotation,
                        )
                        drawRoundRect(
                            color = palette.selectionHighlight,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = normalizedRotation.toFloat()
                    },
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidLoading(
                    style = LiquidLoadingStyle.Dots,
                    size = LiquidLoadingSize.Small,
                )
                Text(
                    text = "${pageIndex + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
    }
}

private fun PageRect.contains(x: Float, y: Float, slop: Float = 4f): Boolean =
    x >= (left - slop) && x <= (right + slop) && y >= (top - slop) && y <= (bottom + slop)

private fun viewOffsetToPagePoint(
    offset: Offset,
    viewSize: IntSize,
    pageWidth: Float,
    pageHeight: Float,
    rotationDegrees: Int,
): Pair<Float, Float>? {
    if (viewSize.width <= 0 || viewSize.height <= 0 || pageWidth <= 0f || pageHeight <= 0f) return null
    val nx = (offset.x / viewSize.width.toFloat()).coerceIn(0f, 1f)
    val ny = (offset.y / viewSize.height.toFloat()).coerceIn(0f, 1f)
    val (ux, uy) = when (rotationDegrees) {
        90 -> ny to (1f - nx)
        180 -> (1f - nx) to (1f - ny)
        270 -> (1f - ny) to nx
        else -> nx to ny
    }
    return (ux * pageWidth) to (uy * pageHeight)
}

private fun pageRectToViewBounds(
    rect: PageRect,
    viewSize: Size,
    pageWidth: Float,
    pageHeight: Float,
    rotationDegrees: Int,
): Pair<Offset, Size> {
    val l = (rect.left / pageWidth).coerceIn(0f, 1f)
    val t = (rect.top / pageHeight).coerceIn(0f, 1f)
    val r = (rect.right / pageWidth).coerceIn(0f, 1f)
    val b = (rect.bottom / pageHeight).coerceIn(0f, 1f)

    val (vl, vt, vr, vb) = when (rotationDegrees) {
        90 -> FloatArray(4).apply {
            this[0] = 1f - b
            this[1] = l
            this[2] = 1f - t
            this[3] = r
        }
        180 -> FloatArray(4).apply {
            this[0] = 1f - r
            this[1] = 1f - b
            this[2] = 1f - l
            this[3] = 1f - t
        }
        270 -> FloatArray(4).apply {
            this[0] = t
            this[1] = 1f - r
            this[2] = b
            this[3] = 1f - l
        }
        else -> floatArrayOf(l, t, r, b)
    }

    val leftPx = vl * viewSize.width
    val topPx = vt * viewSize.height
    val widthPx = ((vr - vl) * viewSize.width).coerceAtLeast(2f)
    val heightPx = ((vb - vt) * viewSize.height).coerceAtLeast(2f)
    return Offset(leftPx, topPx) to Size(widthPx, heightPx)
}
