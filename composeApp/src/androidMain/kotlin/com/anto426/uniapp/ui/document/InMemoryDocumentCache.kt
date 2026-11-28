package com.anto426.uniapp.ui.document

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.anto426.docengine.DocumentSession
import com.anto426.docengine.PageAnnotation
import com.anto426.docengine.PageInfo
import com.anto426.docengine.PageLink
import com.anto426.docengine.ReadingTheme
import com.anto426.docengine.TextSelection
import com.anto426.docengine.toHardwareAndroidBitmap
import com.anto426.uniapp.ui.document.viewer.ReaderViewMode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_CACHED_DOCUMENTS = 4
private const val THUMBNAIL_MAX_SIDE_PX = 240

internal data class PageRenderKey(
    val pageIndex: Int,
    val zoomBucket: Int,
    val theme: ReadingTheme,
)

internal data class ThumbnailKey(
    val pageIndex: Int,
    val theme: ReadingTheme,
)

/**
 * Keeps an open [DocumentSession], GPU hardware page bitmaps, thumbnails, links, annotations,
 * and reading state warm in RAM so scrolling, zooming, rotating, text selection, and reopening
 * avoid re-downloading, re-parsing, and re-rendering pages.
 */
internal class CachedDocumentEntry(
    val cacheKey: String,
    val session: DocumentSession,
    val resolvedUrl: String,
    val suggestedName: String,
    maxBitmapCacheKb: Int,
) {
    @Volatile
    var lastReadingTheme: ReadingTheme = ReadingTheme.ORIGINAL

    @Volatile
    var lastViewMode: ReaderViewMode = ReaderViewMode.CONTINUOUS

    @Volatile
    var lastRotationDegrees: Int = 0

    @Volatile
    var lastScrollIndex: Int = 0

    @Volatile
    var lastScrollOffset: Int = 0

    private val closed = AtomicBoolean(false)
    private val renderScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val bitmapCache = object : LruCache<PageRenderKey, ImageBitmap>(maxBitmapCacheKb.coerceAtLeast(8 * 1024)) {
        override fun sizeOf(key: PageRenderKey, value: ImageBitmap): Int {
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private val thumbnailCache = LruCache<ThumbnailKey, ImageBitmap>(64)
    private val linksCache = ConcurrentHashMap<Int, List<PageLink>>()
    private val annotationsCache = ConcurrentHashMap<Int, List<PageAnnotation>>()
    private val inFlightRenders = ConcurrentHashMap<PageRenderKey, Deferred<ImageBitmap?>>()
    private val inFlightThumbnails = ConcurrentHashMap<ThumbnailKey, Deferred<ImageBitmap?>>()

    fun getCachedBitmap(key: PageRenderKey): ImageBitmap? = bitmapCache.get(key)

    fun getBestAvailableBitmap(pageIndex: Int, zoomBucket: Int, theme: ReadingTheme): ImageBitmap? {
        bitmapCache.get(PageRenderKey(pageIndex, zoomBucket, theme))?.let { return it }
        for (bucket in intArrayOf(100, 150, 200, 250)) {
            if (bucket != zoomBucket) {
                bitmapCache.get(PageRenderKey(pageIndex, bucket, theme))?.let { return it }
            }
        }
        return null
    }

    suspend fun getOrRenderPage(
        pageInfo: PageInfo,
        zoomBucket: Int,
        theme: ReadingTheme,
    ): ImageBitmap? {
        if (closed.get()) return null
        val key = PageRenderKey(pageInfo.index, zoomBucket, theme)
        bitmapCache.get(key)?.let { return it }

        val deferred = inFlightRenders.computeIfAbsent(key) {
            renderScope.async {
                try {
                    if (closed.get()) return@async null
                    val baseScale = (1280f / pageInfo.width.coerceAtLeast(1f)).coerceIn(0.75f, 2.4f)
                    val multiplier = zoomBucket / 100f
                    val effectiveScale = (baseScale * multiplier).coerceIn(0.75f, 4.0f)
                    val raw = session.renderPage(pageInfo.index, scale = effectiveScale, theme = theme)
                    val image = raw.toHardwareAndroidBitmap().asImageBitmap()
                    if (!closed.get()) {
                        bitmapCache.put(key, image)
                    }
                    image
                } catch (_: Throwable) {
                    null
                } finally {
                    inFlightRenders.remove(key)
                }
            }
        }
        return deferred.await()
    }

    fun getCachedThumbnail(pageIndex: Int, theme: ReadingTheme): ImageBitmap? =
        thumbnailCache.get(ThumbnailKey(pageIndex, theme))

    suspend fun getOrRenderThumbnail(pageIndex: Int, theme: ReadingTheme): ImageBitmap? {
        if (closed.get()) return null
        val key = ThumbnailKey(pageIndex, theme)
        thumbnailCache.get(key)?.let { return it }

        val deferred = inFlightThumbnails.computeIfAbsent(key) {
            renderScope.async {
                try {
                    if (closed.get()) return@async null
                    val raw = session.renderThumbnail(
                        pageIndex = pageIndex,
                        maxSidePx = THUMBNAIL_MAX_SIDE_PX,
                        theme = theme,
                    )
                    val image = raw.toHardwareAndroidBitmap().asImageBitmap()
                    if (!closed.get()) {
                        thumbnailCache.put(key, image)
                    }
                    image
                } catch (_: Throwable) {
                    null
                } finally {
                    inFlightThumbnails.remove(key)
                }
            }
        }
        return deferred.await()
    }

    fun prefetchAround(
        centerPageIndex: Int,
        pages: List<PageInfo>,
        zoomBucket: Int,
        theme: ReadingTheme,
    ) {
        if (closed.get() || pages.isEmpty()) return
        val targets = listOf(centerPageIndex + 1, centerPageIndex + 2, centerPageIndex - 1)
            .filter { it in pages.indices }
        for (targetIndex in targets) {
            val key = PageRenderKey(targetIndex, zoomBucket, theme)
            if (bitmapCache.get(key) != null || inFlightRenders.containsKey(key)) continue
            val pageInfo = pages[targetIndex]
            renderScope.launch {
                getOrRenderPage(pageInfo, zoomBucket, theme)
            }
        }
    }

    suspend fun getOrLoadLinks(pageIndex: Int): List<PageLink> {
        if (closed.get()) return emptyList()
        linksCache[pageIndex]?.let { return it }
        return withContext(Dispatchers.Default) {
            val loaded = runCatching {
                if (closed.get()) emptyList() else session.pageLinks(pageIndex)
            }.getOrDefault(emptyList())
            if (!closed.get()) {
                linksCache[pageIndex] = loaded
            }
            loaded
        }
    }

    suspend fun loadAllAnnotations(): List<PageAnnotation> {
        if (closed.get()) return emptyList()
        return withContext(Dispatchers.Default) {
            val out = mutableListOf<PageAnnotation>()
            for (i in 0 until session.pageCount) {
                if (closed.get()) break
                val cached = annotationsCache[i]
                if (cached != null) {
                    out += cached
                } else {
                    val loaded = runCatching { session.pageAnnotations(i) }.getOrDefault(emptyList())
                    if (!closed.get()) {
                        annotationsCache[i] = loaded
                    }
                    out += loaded
                }
            }
            out
        }
    }

    suspend fun selectWordAt(pageIndex: Int, x: Float, y: Float): TextSelection? = withContext(Dispatchers.Default) {
        if (closed.get()) return@withContext null
        runCatching { session.selectWordAt(pageIndex, x, y) }.getOrNull()
    }

    suspend fun selectLineAt(pageIndex: Int, x: Float, y: Float): TextSelection? = withContext(Dispatchers.Default) {
        if (closed.get()) return@withContext null
        runCatching { session.selectLineAt(pageIndex, x, y) }.getOrNull()
    }

    suspend fun selectRange(
        pageIndex: Int,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
    ): TextSelection? = withContext(Dispatchers.Default) {
        if (closed.get()) return@withContext null
        runCatching { session.selectRange(pageIndex, startX, startY, endX, endY) }.getOrNull()
    }

    suspend fun extractPageText(pageIndex: Int): String = withContext(Dispatchers.Default) {
        if (closed.get()) return@withContext ""
        runCatching { session.extractPageText(pageIndex) }.getOrDefault("")
    }

    fun trimBitmaps(keepFraction: Float) {
        val targetKb = (bitmapCache.maxSize() * keepFraction.coerceIn(0f, 1f)).toInt()
        bitmapCache.trimToSize(targetKb)
        if (keepFraction < 0.5f) {
            thumbnailCache.evictAll()
        }
    }

    fun close() {
        if (closed.compareAndSet(false, true)) {
            bitmapCache.evictAll()
            thumbnailCache.evictAll()
            linksCache.clear()
            annotationsCache.clear()
            inFlightRenders.values.forEach { it.cancel() }
            inFlightRenders.clear()
            inFlightThumbnails.values.forEach { it.cancel() }
            inFlightThumbnails.clear()
            runCatching { session.close() }
        }
    }
}

/**
 * Process-wide LRU RAM cache of opened [CachedDocumentEntry] instances.
 */
internal object InMemoryDocumentCache {
    private val lock = Any()
    private val entries = LinkedHashMap<String, CachedDocumentEntry>(MAX_CACHED_DOCUMENTS + 1, 0.75f, true)
    private val callbacksRegistered = AtomicBoolean(false)

    @Volatile
    private var activeCacheKey: String? = null

    fun ensureRegistered(context: Context) {
        if (!callbacksRegistered.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        appContext.registerComponentCallbacks(
            object : ComponentCallbacks2 {
                override fun onConfigurationChanged(newConfig: Configuration) = Unit

                @Deprecated("Deprecated in Java")
                override fun onLowMemory() {
                    trimMemory(evictInactiveSessions = true)
                }

                override fun onTrimMemory(level: Int) {
                    @Suppress("DEPRECATION")
                    when {
                        level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                            trimMemory(evictInactiveSessions = true)
                        }
                        level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                            trimMemory(evictInactiveSessions = false)
                        }
                    }
                }
            },
        )
    }

    fun markActive(cacheKey: String?) {
        activeCacheKey = cacheKey
    }

    fun get(cacheKey: String): CachedDocumentEntry? = synchronized(lock) {
        entries[cacheKey]
    }

    fun put(
        cacheKey: String,
        session: DocumentSession,
        resolvedUrl: String,
        suggestedName: String,
    ): CachedDocumentEntry {
        val perDocBudgetKb = computePerDocumentBitmapBudgetKb()
        val created = CachedDocumentEntry(
            cacheKey = cacheKey,
            session = session,
            resolvedUrl = resolvedUrl,
            suggestedName = suggestedName,
            maxBitmapCacheKb = perDocBudgetKb,
        )
        val evicted = mutableListOf<CachedDocumentEntry>()
        synchronized(lock) {
            entries.put(cacheKey, created)?.let { old ->
                if (old !== created) evicted += old
            }
            while (entries.size > MAX_CACHED_DOCUMENTS) {
                val candidateKey = entries.keys.firstOrNull { it != activeCacheKey && it != cacheKey }
                    ?: break
                entries.remove(candidateKey)?.let { evicted += it }
            }
        }
        evicted.forEach { it.close() }
        return created
    }

    fun remove(cacheKey: String) {
        val removed = synchronized(lock) { entries.remove(cacheKey) }
        removed?.close()
    }

    private fun trimMemory(evictInactiveSessions: Boolean) {
        val toClose = mutableListOf<CachedDocumentEntry>()
        synchronized(lock) {
            val currentActive = activeCacheKey
            if (evictInactiveSessions) {
                val iterator = entries.entries.iterator()
                while (iterator.hasNext()) {
                    val (key, entry) = iterator.next()
                    if (key != currentActive) {
                        toClose += entry
                        iterator.remove()
                    } else {
                        entry.trimBitmaps(keepFraction = 0.5f)
                    }
                }
            } else {
                entries.forEach { (key, entry) ->
                    entry.trimBitmaps(keepFraction = if (key == currentActive) 0.75f else 0.25f)
                }
            }
        }
        toClose.forEach { it.close() }
    }

    private fun computePerDocumentBitmapBudgetKb(): Int {
        val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        return (maxHeapKb / 6).coerceIn(24 * 1024, 96 * 1024)
    }
}
