package com.anto426.uniapp.ui.document.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.anto426.docengine.PageAnnotation
import com.anto426.docengine.PageInfo
import com.anto426.docengine.PageLink
import com.anto426.docengine.ReadingTheme
import com.anto426.docengine.SearchHit
import com.anto426.docengine.TextSelection
import com.anto426.liquidmonet.glass.liquidGlassBackdropSource
import com.anto426.liquidmonet.glass.rememberLiquidGlassBackdrop
import com.anto426.liquidmonet.glass.runtime.LocalLiquidGlassPerformance
import com.anto426.liquidmonet.motion.LiquidMotion
import com.anto426.liquidmonet.motion.animateLiquidColorAsState
import com.anto426.liquidmonet.motion.animateLiquidFloatAsState
import com.anto426.uniapp.feedback.runtime.LocalAppToastSink
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.ui.document.CachedDocumentEntry
import com.anto426.uniapp.ui.share.rememberTextSharer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniapp.composeapp.generated.resources.*

/**
 * Clean, immersive Liquid Monet Document Reader for Android backed by `docengine`.
 *
 * Design & performance guarantees:
 * - Animated chrome visibility, canvas background, zoom scale, and pan offsets are read exclusively
 *   in Draw/GraphicsLayer lambdas so pinch-zoom and chrome transitions trigger zero recompositions.
 * - Search runs off-main with a monotonic generation counter so stale responses never overwrite state.
 * - Single tap toggles floating chrome; double tap springs zoom 1x ↔ 2.2x; long-press selects text.
 */
@Composable
internal fun AndroidDocumentReader(
    entry: CachedDocumentEntry,
    displayTitle: String,
    onBack: () -> Unit,
    onSharePdf: suspend () -> Unit,
    onOpenExternally: () -> Unit,
    onOpenLinkUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val toastSink = LocalAppToastSink.current
    val glassPerformance = LocalLiquidGlassPerformance.current
    val supportsRenderEffect = glassPerformance.device.supportsRenderEffect
    val readerBackdrop = rememberLiquidGlassBackdrop()
    val activeBackdrop = if (supportsRenderEffect) readerBackdrop else null
    val shareText = rememberTextSharer()
    val scope = rememberCoroutineScope()

    val metadata = entry.session.metadata
    val pages = remember(metadata) {
        if (metadata.pages.isNotEmpty()) {
            metadata.pages
        } else {
            List(metadata.pageCount.coerceAtLeast(1)) { idx ->
                PageInfo(index = idx, width = 595f, height = 842f)
            }
        }
    }
    val flatOutline = remember(metadata.outline) { flattenOutline(metadata.outline) }

    var readingTheme by remember(entry) { mutableStateOf(entry.lastReadingTheme) }
    var viewMode by remember(entry) { mutableStateOf(entry.lastViewMode) }
    var rotationDegrees by remember(entry) { mutableIntStateOf(entry.lastRotationDegrees) }
    var chromeVisible by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(DocumentViewerSheet.NONE) }
    var isSharingPdf by remember { mutableStateOf(false) }

    // Search state with generation guard to drop stale background matches
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchCaseSensitive by remember { mutableStateOf(false) }
    var searchWholeWords by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var activeHitIndex by remember { mutableIntStateOf(0) }
    var searchGeneration by remember { mutableIntStateOf(0) }

    // Lazy-loaded annotations for Navigator
    var annotations by remember(entry) { mutableStateOf<List<PageAnnotation>>(emptyList()) }
    LaunchedEffect(entry) {
        if (metadata.annotationCount > 0) {
            annotations = entry.loadAllAnnotations()
        }
    }

    // Active word/line text selection
    var activeSelection by remember { mutableStateOf<TextSelection?>(null) }
    var lastSelectionPoint by remember { mutableStateOf<Triple<Int, Float, Float>?>(null) }

    // Scroll & pager state
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = entry.lastScrollIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
        initialFirstVisibleItemScrollOffset = entry.lastScrollOffset.coerceAtLeast(0),
    )
    val pagerState = rememberPagerState(
        initialPage = entry.lastScrollIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
        pageCount = { pages.size.coerceAtLeast(1) },
    )

    val currentPage by remember(viewMode, listState, pagerState) {
        derivedStateOf {
            when (viewMode) {
                ReaderViewMode.CONTINUOUS -> listState.firstVisibleItemIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
                ReaderViewMode.SINGLE_PAGE -> pagerState.currentPage.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
            }
        }
    }

    // Zoom & pan state (read inside graphicsLayer to keep pinch/pan smooth)
    var targetScale by remember { mutableFloatStateOf(DOCUMENT_MIN_ZOOM) }
    var targetPanX by remember { mutableFloatStateOf(0f) }
    var targetPanY by remember { mutableFloatStateOf(0f) }
    var isPinching by remember { mutableStateOf(false) }
    val zoomSpring = remember(glassPerformance) { LiquidMotion.snappySpring<Float>(glassPerformance) }
    val animatedScale = animateLiquidFloatAsState(
        targetValue = targetScale,
        animationSpec = zoomSpring,
        label = "ReaderZoomScale",
    )
    val animatedPanX = animateLiquidFloatAsState(
        targetValue = targetPanX,
        animationSpec = zoomSpring,
        label = "ReaderPanX",
    )
    val animatedPanY = animateLiquidFloatAsState(
        targetValue = targetPanY,
        animationSpec = zoomSpring,
        label = "ReaderPanY",
    )
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var committedZoomScale by remember { mutableFloatStateOf(DOCUMENT_MIN_ZOOM) }
    val zoomBucket = resolveZoomBucket(committedZoomScale)

    // Persist reading preferences into RAM cache on dispose
    DisposableEffect(entry) {
        onDispose {
            entry.lastReadingTheme = readingTheme
            entry.lastViewMode = viewMode
            entry.lastRotationDegrees = rotationDegrees
            entry.lastScrollIndex = currentPage
            entry.lastScrollOffset = if (viewMode == ReaderViewMode.CONTINUOUS) {
                listState.firstVisibleItemScrollOffset
            } else {
                0
            }
        }
    }

    // Prefetch adjacent pages whenever page, theme, or zoom bucket changes
    LaunchedEffect(entry, currentPage, zoomBucket, readingTheme) {
        entry.prefetchAround(
            centerPageIndex = currentPage,
            pages = pages,
            zoomBucket = zoomBucket,
            theme = readingTheme,
        )
    }

    // Debounced off-main search with generation guard
    LaunchedEffect(entry, searchQuery, searchCaseSensitive, searchWholeWords) {
        val clean = searchQuery.trim()
        val generation = ++searchGeneration
        if (clean.length < 2) {
            isSearching = false
            searchHits = emptyList()
            activeHitIndex = 0
            return@LaunchedEffect
        }
        isSearching = true
        delay(220L)
        val results = try {
            withContext(Dispatchers.Default) {
                entry.session.search(
                    query = clean,
                    caseSensitive = searchCaseSensitive,
                    wholeWords = searchWholeWords,
                    maxResults = 120,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            emptyList()
        }
        if (generation == searchGeneration) {
            searchHits = results
            activeHitIndex = 0
            isSearching = false
            results.firstOrNull()?.let { firstHit ->
                jumpToPage(
                    targetPage = firstHit.page,
                    pageCount = pages.size,
                    viewMode = viewMode,
                    listState = listState,
                    pagerState = pagerState,
                )
            }
        }
    }

    val hitsByPage = remember(searchHits) { searchHits.groupBy { it.page } }
    val activeHit = searchHits.getOrNull(activeHitIndex)

    val palette = rememberDocumentCanvasPalette(readingTheme)
    val animatedCanvasBg = animateLiquidColorAsState(
        targetValue = palette.canvasBackground,
        animationSpec = LiquidMotion.snappySpring(glassPerformance),
        label = "ReaderCanvasBackground",
    )
    val sheetOpen = activeSheet != DocumentViewerSheet.NONE
    val chromeVisibility = animateLiquidFloatAsState(
        targetValue = if ((chromeVisible || isSearchActive) && !sheetOpen) 1f else 0f,
        animationSpec = LiquidMotion.snappySpring(glassPerformance),
        label = "ReaderChromeVisibility",
    )

    fun animateZoomTo(targetScaleValue: Float, focusX: Float = 0f, focusY: Float = 0f) {
        val clamped = targetScaleValue.coerceIn(DOCUMENT_MIN_ZOOM, DOCUMENT_MAX_ZOOM)
        isPinching = false
        committedZoomScale = clamped
        targetScale = clamped
        if (clamped <= 1.02f) {
            targetPanX = 0f
            targetPanY = 0f
        } else if (viewportSize.width > 0 && viewportSize.height > 0) {
            val maxX = ((viewportSize.width * (clamped - 1f)) / 2f).coerceAtLeast(0f)
            val maxY = ((viewportSize.height * (clamped - 1f)) / 2f).coerceAtLeast(0f)
            targetPanX = focusX.coerceIn(-maxX, maxX)
            targetPanY = focusY.coerceIn(-maxY, maxY)
        }
    }

    fun navigateToPage(target: Int) {
        val safePage = target.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
        scope.launch {
            jumpToPage(
                targetPage = safePage,
                pageCount = pages.size,
                viewMode = viewMode,
                listState = listState,
                pagerState = pagerState,
            )
        }
    }

    fun handleLinkTap(link: PageLink) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val targetPage = link.targetPage
        if (targetPage != null && targetPage in pages.indices) {
            navigateToPage(targetPage)
            return
        }
        val uri = link.uri?.trim()?.takeIf(String::isNotBlank) ?: return
        onOpenLinkUrl(uri)
    }

    fun handleLongPress(pageIndex: Int, docX: Float, docY: Float) {
        scope.launch {
            val selected = entry.selectWordAt(pageIndex, docX, docY)
            if (selected != null && selected.text.isNotBlank()) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                activeSelection = selected
                lastSelectionPoint = Triple(pageIndex, docX, docY)
            }
        }
    }

    fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("UniApp Document", text))
        toastSink.success(Res.string.ui_document_viewer_copied)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportSize = it },
    ) {
        // 1. Live-recorded document canvas + Pinch-to-Zoom & Pan viewport container
        //    Wrapped in layerBackdrop(readerBackdrop) so top bar, floating page pill,
        //    selection capsule, and modal sheets genuinely refract the live PDF pages underneath!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (supportsRenderEffect) Modifier.liquidGlassBackdropSource(readerBackdrop) else Modifier)
                .drawBehind { drawRect(animatedCanvasBg.value) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var didTransform = false
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val currentScale = targetScale

                            if (pointerCount >= 2 || (currentScale > 1.02f && panChange != Offset.Zero)) {
                                val nextScale = (currentScale * zoomChange).coerceIn(
                                    DOCUMENT_MIN_ZOOM,
                                    DOCUMENT_MAX_ZOOM,
                                )
                                val maxX = ((size.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                val maxY = ((size.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val centroidBiasX = if (zoomChange != 1f && centroid != Offset.Unspecified) {
                                    (size.width / 2f - centroid.x) * (nextScale / currentScale - 1f)
                                } else {
                                    0f
                                }
                                val centroidBiasY = if (zoomChange != 1f && centroid != Offset.Unspecified) {
                                    (size.height / 2f - centroid.y) * (nextScale / currentScale - 1f)
                                } else {
                                    0f
                                }

                                val nextPanX = if (nextScale <= 1.02f) {
                                    0f
                                } else {
                                    (targetPanX + panChange.x + centroidBiasX).coerceIn(-maxX, maxX)
                                }
                                val nextPanY = if (nextScale <= 1.02f) {
                                    0f
                                } else {
                                    (targetPanY + panChange.y + centroidBiasY).coerceIn(-maxY, maxY)
                                }

                                if (pointerCount >= 2 || nextScale > 1.02f) {
                                    didTransform = true
                                    isPinching = true
                                    targetScale = nextScale
                                    targetPanX = nextPanX
                                    targetPanY = nextPanY
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (didTransform) {
                            isPinching = false
                            val settled = targetScale
                            if (settled < 1.05f) {
                                animateZoomTo(DOCUMENT_MIN_ZOOM)
                            } else {
                                committedZoomScale = settled
                            }
                        }
                    }
                }
                .graphicsLayer {
                    val s = if (isPinching) targetScale else animatedScale.value
                    scaleX = s
                    scaleY = s
                    translationX = if (isPinching) targetPanX else animatedPanX.value
                    translationY = if (isPinching) targetPanY else animatedPanY.value
                },
        ) {
            val isZoomLocked = committedZoomScale > 1.05f
            val doubleTapHandler: (Offset, IntSize) -> Unit = { tapOffset, pageSize ->
                val target = computeNextDoubleTapZoom(targetScale)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (target <= 1.02f) {
                    animateZoomTo(DOCUMENT_MIN_ZOOM)
                } else {
                    val biasX = (pageSize.width / 2f - tapOffset.x) * (target - 1f)
                    val biasY = (pageSize.height / 2f - tapOffset.y) * (target - 1f)
                    animateZoomTo(target, focusX = biasX, focusY = biasY)
                }
            }

            when (viewMode) {
                ReaderViewMode.CONTINUOUS -> {
                    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isZoomLocked,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 8.dp,
                            end = 8.dp,
                            top = statusTop + 72.dp,
                            bottom = navBottom + 76.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = pages,
                            key = { page -> page.index },
                            contentType = { "doc-page" },
                        ) { pageInfo ->
                            AndroidDocumentPageItem(
                                entry = entry,
                                pageInfo = pageInfo,
                                zoomBucket = zoomBucket,
                                readingTheme = readingTheme,
                                rotationDegrees = rotationDegrees,
                                palette = palette,
                                pageHits = hitsByPage[pageInfo.index].orEmpty(),
                                activeSearchHit = activeHit,
                                activeSelection = activeSelection,
                                onToggleChrome = {
                                    if (activeSelection != null) {
                                        activeSelection = null
                                    } else {
                                        chromeVisible = !chromeVisible
                                    }
                                },
                                onDoubleTapZoom = doubleTapHandler,
                                onLinkTap = ::handleLinkTap,
                                onLongPressAt = ::handleLongPress,
                            )
                        }
                    }
                }

                ReaderViewMode.SINGLE_PAGE -> {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isZoomLocked,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 72.dp),
                        pageSpacing = 10.dp,
                    ) { pageIdx ->
                        val pageInfo = pages[pageIdx]
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AndroidDocumentPageItem(
                                entry = entry,
                                pageInfo = pageInfo,
                                zoomBucket = zoomBucket,
                                readingTheme = readingTheme,
                                rotationDegrees = rotationDegrees,
                                palette = palette,
                                pageHits = hitsByPage[pageInfo.index].orEmpty(),
                                activeSearchHit = activeHit,
                                activeSelection = activeSelection,
                                onToggleChrome = {
                                    if (activeSelection != null) {
                                        activeSelection = null
                                    } else {
                                        chromeVisible = !chromeVisible
                                    }
                                },
                                onDoubleTapZoom = doubleTapHandler,
                                onLinkTap = ::handleLinkTap,
                                onLongPressAt = ::handleLongPress,
                            )
                        }
                    }
                }
            }
        }

        // 2. Unified Apple QuickLook Top Bar (Title + Search + Appearance + Share, or Inline Search)
        ReaderTopChrome(
            title = displayTitle,
            backdropState = activeBackdrop,
            isSearchActive = isSearchActive,
            searchQuery = searchQuery,
            isSearching = isSearching,
            hitCount = searchHits.size,
            activeHitIndex = activeHitIndex,
            isSharingPdf = isSharingPdf,
            chromeVisibility = chromeVisibility,
            onBack = onBack,
            onToggleSearch = { enabled ->
                isSearchActive = enabled
                if (!enabled) {
                    searchQuery = ""
                    searchHits = emptyList()
                    activeHitIndex = 0
                }
            },
            onSearchQueryChange = { searchQuery = it },
            onNextHit = {
                if (searchHits.isNotEmpty()) {
                    activeHitIndex = (activeHitIndex + 1) % searchHits.size
                    navigateToPage(searchHits[activeHitIndex].page)
                }
            },
            onPrevHit = {
                if (searchHits.isNotEmpty()) {
                    activeHitIndex = (activeHitIndex - 1 + searchHits.size) % searchHits.size
                    navigateToPage(searchHits[activeHitIndex].page)
                }
            },
            onOpenSearchResults = { activeSheet = DocumentViewerSheet.SEARCH_RESULTS },
            onOpenSettings = { activeSheet = DocumentViewerSheet.SETTINGS },
            onSharePdf = {
                if (isSharingPdf) return@ReaderTopChrome
                scope.launch {
                    isSharingPdf = true
                    try {
                        onSharePdf()
                    } finally {
                        isSharingPdf = false
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 3. Minimal Bottom Pill (Page counter/scrubber + optional Zoom Reset) OR Selection Capsule
        val currentSelection = activeSelection
        if (currentSelection != null) {
            ReaderSelectionBar(
                backdropState = activeBackdrop,
                onCopy = {
                    copyToClipboard(currentSelection.text)
                    activeSelection = null
                },
                onExpandLine = {
                    val point = lastSelectionPoint ?: return@ReaderSelectionBar
                    scope.launch {
                        entry.selectLineAt(point.first, point.second, point.third)
                            ?.takeIf { it.text.isNotBlank() }
                            ?.let { activeSelection = it }
                    }
                },
                onSearchSelection = {
                    val word = currentSelection.text.trim()
                    activeSelection = null
                    if (word.isNotEmpty()) {
                        isSearchActive = true
                        chromeVisible = true
                        searchQuery = word
                    }
                },
                onShareSelection = {
                    shareText(currentSelection.text)
                    activeSelection = null
                },
                onDismiss = { activeSelection = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            ReaderQuickLookBottomPill(
                backdropState = activeBackdrop,
                currentPage = currentPage,
                pageCount = pages.size,
                zoomScale = committedZoomScale,
                chromeVisibility = chromeVisibility,
                onScrubPage = ::navigateToPage,
                onOpenNavigator = { activeSheet = DocumentViewerSheet.NAVIGATOR },
                onResetZoom = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    animateZoomTo(DOCUMENT_MIN_ZOOM)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // 4. Streamlined Modal Sheets
    when (activeSheet) {
        DocumentViewerSheet.NAVIGATOR -> {
            DocumentNavigatorSheet(
                backdropState = activeBackdrop,
                entry = entry,
                pages = pages,
                outline = flatOutline,
                annotations = annotations,
                currentPage = currentPage,
                readingTheme = readingTheme,
                onSelectPage = ::navigateToPage,
                onDismiss = { activeSheet = DocumentViewerSheet.NONE },
            )
        }

        DocumentViewerSheet.SETTINGS -> {
            DocumentSettingsSheet(
                backdropState = activeBackdrop,
                metadata = metadata,
                readingTheme = readingTheme,
                viewMode = viewMode,
                rotationDegrees = rotationDegrees,
                onSelectTheme = { readingTheme = it },
                onSelectViewMode = { nextMode ->
                    if (nextMode != viewMode) {
                        val anchorPage = currentPage
                        viewMode = nextMode
                        scope.launch {
                            jumpToPage(
                                targetPage = anchorPage,
                                pageCount = pages.size,
                                viewMode = nextMode,
                                listState = listState,
                                pagerState = pagerState,
                            )
                        }
                    }
                },
                onRotate90 = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    rotationDegrees = (rotationDegrees + 90) % 360
                },
                onCopyPageText = {
                    val targetPage = currentPage
                    scope.launch {
                        val extracted = entry.extractPageText(targetPage)
                        if (extracted.isNotBlank()) {
                            copyToClipboard(extracted)
                        }
                    }
                },
                onOpenExternally = onOpenExternally,
                onDismiss = { activeSheet = DocumentViewerSheet.NONE },
            )
        }

        DocumentViewerSheet.SEARCH_RESULTS -> {
            DocumentSearchResultsSheet(
                backdropState = activeBackdrop,
                query = searchQuery,
                hits = searchHits,
                activeHitIndex = activeHitIndex,
                caseSensitive = searchCaseSensitive,
                wholeWords = searchWholeWords,
                onToggleCaseSensitive = { searchCaseSensitive = !searchCaseSensitive },
                onToggleWholeWords = { searchWholeWords = !searchWholeWords },
                onSelectHit = { idx ->
                    activeHitIndex = idx
                    searchHits.getOrNull(idx)?.let { navigateToPage(it.page) }
                },
                onDismiss = { activeSheet = DocumentViewerSheet.NONE },
            )
        }

        DocumentViewerSheet.NONE -> Unit
    }
}

private suspend fun jumpToPage(
    targetPage: Int,
    pageCount: Int,
    viewMode: ReaderViewMode,
    listState: androidx.compose.foundation.lazy.LazyListState,
    pagerState: androidx.compose.foundation.pager.PagerState,
) {
    val safePage = targetPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    when (viewMode) {
        ReaderViewMode.CONTINUOUS -> listState.scrollToItem(safePage)
        ReaderViewMode.SINGLE_PAGE -> pagerState.scrollToPage(safePage)
    }
}
