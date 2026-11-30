package com.anto426.uniapp.ui.document.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize
import com.anto426.docengine.PageAnnotation
import com.anto426.docengine.ReadingTheme
import com.anto426.docengine.SearchHit
import com.anto426.docengine.TextSelection
import com.anto426.uniapp.ui.document.CachedDocumentEntry

internal const val DOCUMENT_ZOOM_SNAP_THRESHOLD = 1.12f

/**
 * State holder for [AndroidDocumentReader], grouping reading preferences, chrome visibility,
 * search generation/results, active text selection, and pinch-zoom/pan state.
 */
@Stable
internal class AndroidDocumentReaderState(
    initialReadingTheme: ReadingTheme,
    initialViewMode: ReaderViewMode,
    initialRotationDegrees: Int,
) {
    var readingTheme by mutableStateOf(initialReadingTheme)
    var viewMode by mutableStateOf(initialViewMode)
    var rotationDegrees by mutableIntStateOf(initialRotationDegrees)
    var chromeVisible by mutableStateOf(true)
    var activeSheet by mutableStateOf(DocumentViewerSheet.NONE)
    var isSharingPdf by mutableStateOf(false)

    // Search state with generation guard to drop stale background matches
    var isSearchActive by mutableStateOf(false)
    var searchQuery by mutableStateOf("")
    var searchCaseSensitive by mutableStateOf(false)
    var searchWholeWords by mutableStateOf(false)
    var isSearching by mutableStateOf(false)
    var searchHits by mutableStateOf<List<SearchHit>>(emptyList())
    var activeHitIndex by mutableIntStateOf(0)
    var searchGeneration by mutableIntStateOf(0)

    // Lazy-loaded annotations for Navigator
    var annotations by mutableStateOf<List<PageAnnotation>>(emptyList())

    // Active word/line text selection
    var activeSelection by mutableStateOf<TextSelection?>(null)
    var lastSelectionPoint by mutableStateOf<Triple<Int, Float, Float>?>(null)

    // Zoom & pan state (read inside graphicsLayer to keep pinch/pan smooth)
    var targetScale by mutableFloatStateOf(DOCUMENT_MIN_ZOOM)
    var targetPanX by mutableFloatStateOf(0f)
    var targetPanY by mutableFloatStateOf(0f)
    var isPinching by mutableStateOf(false)
    var viewportSize by mutableStateOf(IntSize.Zero)
    var committedZoomScale by mutableFloatStateOf(DOCUMENT_MIN_ZOOM)

    val zoomBucket: Int
        get() = resolveZoomBucket(committedZoomScale)

    val activeHit: SearchHit?
        get() = searchHits.getOrNull(activeHitIndex)

    val sheetOpen: Boolean
        get() = activeSheet != DocumentViewerSheet.NONE

    val isZoomLocked: Boolean
        get() = committedZoomScale >= DOCUMENT_ZOOM_SNAP_THRESHOLD

    fun animateZoomTo(targetScaleValue: Float, focusX: Float = 0f, focusY: Float = 0f) {
        val rawClamped = targetScaleValue.coerceIn(DOCUMENT_MIN_ZOOM, DOCUMENT_MAX_ZOOM)
        val clamped = if (rawClamped < DOCUMENT_ZOOM_SNAP_THRESHOLD) DOCUMENT_MIN_ZOOM else rawClamped
        isPinching = false
        committedZoomScale = clamped
        targetScale = clamped
        if (clamped <= DOCUMENT_MIN_ZOOM + 0.01f) {
            targetPanX = 0f
            targetPanY = 0f
        } else if (viewportSize.width > 0 && viewportSize.height > 0) {
            val maxX = ((viewportSize.width * (clamped - 1f)) / 2f).coerceAtLeast(0f)
            val maxY = ((viewportSize.height * (clamped - 1f)) / 2f).coerceAtLeast(0f)
            targetPanX = focusX.coerceIn(-maxX, maxX)
            targetPanY = focusY.coerceIn(-maxY, maxY)
        }
    }

    fun stepZoom(delta: Float) {
        val current = committedZoomScale
        val next = (current + delta).coerceIn(DOCUMENT_MIN_ZOOM, DOCUMENT_MAX_ZOOM)
        animateZoomTo(next)
    }

    fun toggleSearch(enabled: Boolean) {
        isSearchActive = enabled
        if (!enabled) {
            searchQuery = ""
            searchHits = emptyList()
            activeHitIndex = 0
        }
    }

    fun stepHit(delta: Int): Int? {
        if (searchHits.isEmpty()) return null
        activeHitIndex = (activeHitIndex + delta + searchHits.size) % searchHits.size
        return searchHits[activeHitIndex].page
    }

    fun toggleChromeOrClearSelection() {
        if (activeSelection != null) {
            activeSelection = null
        } else {
            chromeVisible = !chromeVisible
        }
    }

    fun rotate90() {
        rotationDegrees = (rotationDegrees + 90) % 360
        if (committedZoomScale > DOCUMENT_MIN_ZOOM) {
            animateZoomTo(DOCUMENT_MIN_ZOOM)
        }
    }

    fun persistTo(entry: CachedDocumentEntry, currentPage: Int, firstVisibleItemScrollOffset: Int) {
        entry.lastReadingTheme = readingTheme
        entry.lastViewMode = viewMode
        entry.lastRotationDegrees = rotationDegrees
        entry.lastScrollIndex = currentPage
        entry.lastScrollOffset = if (viewMode == ReaderViewMode.CONTINUOUS) {
            firstVisibleItemScrollOffset
        } else {
            0
        }
    }
}

@Composable
internal fun rememberAndroidDocumentReaderState(entry: CachedDocumentEntry): AndroidDocumentReaderState =
    remember(entry) {
        AndroidDocumentReaderState(
            initialReadingTheme = entry.lastReadingTheme,
            initialViewMode = entry.lastViewMode,
            initialRotationDegrees = entry.lastRotationDegrees,
        )
    }
