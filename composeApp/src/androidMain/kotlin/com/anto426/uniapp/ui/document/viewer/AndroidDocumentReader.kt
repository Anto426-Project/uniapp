package com.anto426.uniapp.ui.document.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.anto426.docengine.PageInfo
import com.anto426.docengine.PageLink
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
    val state = rememberAndroidDocumentReaderState(entry)

    LaunchedEffect(entry) {
        if (metadata.annotationCount > 0) {
            state.annotations = entry.loadAllAnnotations()
        }
    }

    // Scroll & pager state
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = entry.lastScrollIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
        initialFirstVisibleItemScrollOffset = entry.lastScrollOffset.coerceAtLeast(0),
    )
    val pagerState = rememberPagerState(
        initialPage = entry.lastScrollIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0)),
        pageCount = { pages.size.coerceAtLeast(1) },
    )

    val currentPage by remember(state.viewMode, listState, pagerState) {
        derivedStateOf {
            when (state.viewMode) {
                ReaderViewMode.CONTINUOUS -> listState.firstVisibleItemIndex.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
                ReaderViewMode.SINGLE_PAGE -> pagerState.currentPage.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
            }
        }
    }

    val zoomSpring = remember(glassPerformance) { LiquidMotion.snappySpring<Float>(glassPerformance) }
    val animatedScale = animateLiquidFloatAsState(
        targetValue = state.targetScale,
        animationSpec = zoomSpring,
        label = "ReaderZoomScale",
    )
    val animatedPanX = animateLiquidFloatAsState(
        targetValue = state.targetPanX,
        animationSpec = zoomSpring,
        label = "ReaderPanX",
    )
    val animatedPanY = animateLiquidFloatAsState(
        targetValue = state.targetPanY,
        animationSpec = zoomSpring,
        label = "ReaderPanY",
    )

    // Persist reading preferences into RAM cache on dispose
    DisposableEffect(entry) {
        onDispose {
            state.persistTo(entry, currentPage, listState.firstVisibleItemScrollOffset)
        }
    }

    // Prefetch adjacent pages whenever page, theme, or zoom bucket changes
    LaunchedEffect(entry, currentPage, state.zoomBucket, state.readingTheme) {
        entry.prefetchAround(
            centerPageIndex = currentPage,
            pages = pages,
            zoomBucket = state.zoomBucket,
            theme = state.readingTheme,
        )
    }

    // Debounced off-main search with generation guard
    LaunchedEffect(entry, state.searchQuery, state.searchCaseSensitive, state.searchWholeWords) {
        val clean = state.searchQuery.trim()
        val generation = ++state.searchGeneration
        if (clean.length < 2) {
            state.isSearching = false
            state.searchHits = emptyList()
            state.activeHitIndex = 0
            return@LaunchedEffect
        }
        state.isSearching = true
        delay(220L)
        val results = try {
            withContext(Dispatchers.Default) {
                entry.session.search(
                    query = clean,
                    caseSensitive = state.searchCaseSensitive,
                    wholeWords = state.searchWholeWords,
                    maxResults = 120,
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            emptyList()
        }
        if (generation == state.searchGeneration) {
            state.searchHits = results
            state.activeHitIndex = 0
            state.isSearching = false
            results.firstOrNull()?.let { firstHit ->
                jumpToPage(
                    targetPage = firstHit.page,
                    pageCount = pages.size,
                    viewMode = state.viewMode,
                    listState = listState,
                    pagerState = pagerState,
                )
            }
        }
    }

    val hitsByPage = remember(state.searchHits) { state.searchHits.groupBy { it.page } }
    val activeHit = state.activeHit

    val palette = rememberDocumentCanvasPalette(state.readingTheme)
    val animatedCanvasBg = animateLiquidColorAsState(
        targetValue = palette.canvasBackground,
        animationSpec = LiquidMotion.snappySpring(glassPerformance),
        label = "ReaderCanvasBackground",
    )
    val isChromeShown = (state.chromeVisible || state.isSearchActive) && !state.sheetOpen
    val headerSubtitle = remember(currentPage, pages.size, metadata.sourceFormat, metadata.fileSizeBytes) {
        buildList {
            if (pages.size > 1) {
                add("${currentPage + 1} / ${pages.size}")
            }
            add(metadata.sourceFormat.name)
            if (pages.size <= 1 && metadata.fileSizeBytes > 0) {
                add(formatDocumentFileSize(metadata.fileSizeBytes))
            }
        }.joinToString(" · ")
    }

    BackHandler(enabled = state.sheetOpen || state.activeSelection != null || state.isSearchActive) {
        when {
            state.sheetOpen -> state.activeSheet = DocumentViewerSheet.NONE
            state.activeSelection != null -> state.activeSelection = null
            state.isSearchActive -> state.toggleSearch(false)
        }
    }

    fun navigateToPage(target: Int) {
        val safePage = target.coerceIn(0, pages.lastIndex.coerceAtLeast(0))
        scope.launch {
            jumpToPage(
                targetPage = safePage,
                pageCount = pages.size,
                viewMode = state.viewMode,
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
                state.activeSelection = selected
                state.lastSelectionPoint = Triple(pageIndex, docX, docY)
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
            .onSizeChanged { state.viewportSize = it },
    ) {
        // 1. Live-recorded document canvas + Pinch-to-Zoom & Pan viewport container
        //    Wrapped in layerBackdrop(readerBackdrop) so top bar, floating page pill,
        //    selection capsule, and modal sheets genuinely refract the live PDF pages underneath!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (supportsRenderEffect) Modifier.liquidGlassBackdropSource(readerBackdrop) else Modifier)
                .drawBehind { drawRect(animatedCanvasBg.value) }
                .pointerInput(state) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var didTransform = false
                        do {
                            val event = awaitPointerEvent()
                            val pointerCount = event.changes.count { it.pressed }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val currentScale = state.targetScale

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
                                    (state.targetPanX + panChange.x + centroidBiasX).coerceIn(-maxX, maxX)
                                }
                                val nextPanY = if (nextScale <= 1.02f) {
                                    0f
                                } else {
                                    (state.targetPanY + panChange.y + centroidBiasY).coerceIn(-maxY, maxY)
                                }

                                if (pointerCount >= 2 || nextScale > 1.02f) {
                                    didTransform = true
                                    state.isPinching = true
                                    state.targetScale = nextScale
                                    state.targetPanX = nextPanX
                                    state.targetPanY = nextPanY
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        if (didTransform) {
                            state.isPinching = false
                            val settled = state.targetScale
                            if (settled < DOCUMENT_ZOOM_SNAP_THRESHOLD) {
                                state.animateZoomTo(DOCUMENT_MIN_ZOOM)
                            } else {
                                state.committedZoomScale = settled
                            }
                        }
                    }
                }
                .graphicsLayer {
                    val s = if (state.isPinching) state.targetScale else animatedScale.value
                    scaleX = s
                    scaleY = s
                    translationX = if (state.isPinching) state.targetPanX else animatedPanX.value
                    translationY = if (state.isPinching) state.targetPanY else animatedPanY.value
                },
        ) {
            val isZoomLocked = state.isZoomLocked
            val doubleTapHandler: (Offset, IntSize) -> Unit = { tapOffset, pageSize ->
                val target = computeNextDoubleTapZoom(state.targetScale)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (target <= 1.02f) {
                    state.animateZoomTo(DOCUMENT_MIN_ZOOM)
                } else {
                    val biasX = (pageSize.width / 2f - tapOffset.x) * (target - 1f)
                    val biasY = (pageSize.height / 2f - tapOffset.y) * (target - 1f)
                    state.animateZoomTo(target, focusX = biasX, focusY = biasY)
                }
            }

            when (state.viewMode) {
                ReaderViewMode.CONTINUOUS -> {
                    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val isSinglePage = pages.size == 1
                    LazyColumn(
                        state = listState,
                        userScrollEnabled = !isZoomLocked,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = statusTop + 74.dp,
                            bottom = navBottom + if (isSinglePage) 28.dp else 80.dp,
                        ),
                        verticalArrangement = if (isSinglePage) Arrangement.Center else Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = pages,
                            key = { page -> page.index },
                            contentType = { "doc-page" },
                        ) { pageInfo ->
                            AndroidDocumentPageItem(
                                entry = entry,
                                pageInfo = pageInfo,
                                zoomBucket = state.zoomBucket,
                                readingTheme = state.readingTheme,
                                rotationDegrees = state.rotationDegrees,
                                palette = palette,
                                pageHits = hitsByPage[pageInfo.index].orEmpty(),
                                activeSearchHit = activeHit,
                                activeSelection = state.activeSelection,
                                onToggleChrome = state::toggleChromeOrClearSelection,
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 74.dp),
                        pageSpacing = 12.dp,
                    ) { pageIdx ->
                        val pageInfo = pages[pageIdx]
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AndroidDocumentPageItem(
                                entry = entry,
                                pageInfo = pageInfo,
                                zoomBucket = state.zoomBucket,
                                readingTheme = state.readingTheme,
                                rotationDegrees = state.rotationDegrees,
                                palette = palette,
                                pageHits = hitsByPage[pageInfo.index].orEmpty(),
                                activeSearchHit = activeHit,
                                activeSelection = state.activeSelection,
                                onToggleChrome = state::toggleChromeOrClearSelection,
                                onDoubleTapZoom = doubleTapHandler,
                                onLinkTap = ::handleLinkTap,
                                onLongPressAt = ::handleLongPress,
                            )
                        }
                    }
                }
            }
        }

        // 2. Unified Apple QuickLook Top Bar (Title + Metadata + Search + Share + Options)
        ReaderTopChrome(
            title = displayTitle,
            subtitle = headerSubtitle,
            visible = isChromeShown,
            backdropState = activeBackdrop,
            isSearchActive = state.isSearchActive,
            searchQuery = state.searchQuery,
            isSearching = state.isSearching,
            hitCount = state.searchHits.size,
            activeHitIndex = state.activeHitIndex,
            isSharingPdf = state.isSharingPdf,
            onBack = onBack,
            onToggleSearch = state::toggleSearch,
            onSearchQueryChange = { state.searchQuery = it },
            onNextHit = { state.stepHit(+1)?.let(::navigateToPage) },
            onPrevHit = { state.stepHit(-1)?.let(::navigateToPage) },
            onOpenSearchResults = { state.activeSheet = DocumentViewerSheet.SEARCH_RESULTS },
            onOpenSettings = { state.activeSheet = DocumentViewerSheet.SETTINGS },
            onSharePdf = {
                if (state.isSharingPdf) return@ReaderTopChrome
                scope.launch {
                    state.isSharingPdf = true
                    try {
                        onSharePdf()
                    } finally {
                        state.isSharingPdf = false
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 3. Minimal Bottom Pill (Page counter/scrubber + optional Zoom Reset) OR Selection Capsule
        val currentSelection = state.activeSelection
        if (currentSelection != null) {
            ReaderSelectionBar(
                backdropState = activeBackdrop,
                onCopy = {
                    copyToClipboard(currentSelection.text)
                    state.activeSelection = null
                },
                onExpandLine = {
                    val point = state.lastSelectionPoint ?: return@ReaderSelectionBar
                    scope.launch {
                        entry.selectLineAt(point.first, point.second, point.third)
                            ?.takeIf { it.text.isNotBlank() }
                            ?.let { state.activeSelection = it }
                    }
                },
                onSearchSelection = {
                    val word = currentSelection.text.trim()
                    state.activeSelection = null
                    if (word.isNotEmpty()) {
                        state.isSearchActive = true
                        state.chromeVisible = true
                        state.searchQuery = word
                    }
                },
                onShareSelection = {
                    shareText(currentSelection.text)
                    state.activeSelection = null
                },
                onDismiss = { state.activeSelection = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            ReaderQuickLookBottomPill(
                visible = isChromeShown,
                backdropState = activeBackdrop,
                currentPage = currentPage,
                pageCount = pages.size,
                zoomScale = state.committedZoomScale,
                onScrubPage = ::navigateToPage,
                onOpenNavigator = { state.activeSheet = DocumentViewerSheet.NAVIGATOR },
                onResetZoom = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.animateZoomTo(DOCUMENT_MIN_ZOOM)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // 4. Streamlined Modal Sheets
    when (state.activeSheet) {
        DocumentViewerSheet.NAVIGATOR -> {
            DocumentNavigatorSheet(
                entry = entry,
                pages = pages,
                outline = flatOutline,
                annotations = state.annotations,
                currentPage = currentPage,
                readingTheme = state.readingTheme,
                onSelectPage = ::navigateToPage,
                onDismiss = { state.activeSheet = DocumentViewerSheet.NONE },
            )
        }

        DocumentViewerSheet.SETTINGS -> {
            DocumentSettingsSheet(
                metadata = metadata,
                readingTheme = state.readingTheme,
                viewMode = state.viewMode,
                rotationDegrees = state.rotationDegrees,
                zoomScale = state.committedZoomScale,
                onSelectTheme = { state.readingTheme = it },
                onSelectViewMode = { nextMode ->
                    if (nextMode != state.viewMode) {
                        val anchorPage = currentPage
                        state.viewMode = nextMode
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
                onStepZoom = { delta ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.stepZoom(delta)
                },
                onResetZoom = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.animateZoomTo(DOCUMENT_MIN_ZOOM)
                },
                onRotate90 = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    state.rotate90()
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
                onDismiss = { state.activeSheet = DocumentViewerSheet.NONE },
            )
        }

        DocumentViewerSheet.SEARCH_RESULTS -> {
            DocumentSearchResultsSheet(
                query = state.searchQuery,
                hits = state.searchHits,
                activeHitIndex = state.activeHitIndex,
                caseSensitive = state.searchCaseSensitive,
                wholeWords = state.searchWholeWords,
                onToggleCaseSensitive = { state.searchCaseSensitive = !state.searchCaseSensitive },
                onToggleWholeWords = { state.searchWholeWords = !state.searchWholeWords },
                onSelectHit = { idx ->
                    state.activeHitIndex = idx
                    state.searchHits.getOrNull(idx)?.let { navigateToPage(it.page) }
                },
                onDismiss = { state.activeSheet = DocumentViewerSheet.NONE },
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
