package com.anto426.uniapp.data

import com.anto426.uniapp.account.model.UniAccountSummary
import com.anto426.uniapp.data.contract.NewsFeed
import com.anto426.uniapp.data.contract.toNewsItems
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.SurveySaveRequest
import com.anto426.unisdk.model.TransportBookingRequest
import com.anto426.unisdk.model.UniversityNews
import com.anto426.unisdk.platform.currentEpochMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
// ============================================================================
// 5. UniCacheEngine: Single Reactive Cache, Policy & Invalidation Engine
// ============================================================================

/** One instance per authenticated account/profile generation. Only this class starts shared data loads. */
class UniCacheEngine(
    private val source: UniGateway,
    parentScope: CoroutineScope,
    val generation: Long = 0,
    concurrency: Int = 8,
    private val nowMillis: () -> Long = { currentEpochMillis() },
    private val backgroundConcurrency: Int = 2,
) : UniGateway by source {
    init {
        require(concurrency > 0) { "concurrency must be positive" }
        require(backgroundConcurrency > 0) { "backgroundConcurrency must be positive" }
    }
    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private data class PreparedNews(val source: List<UniversityNews>, val feed: NewsFeed)
    private val preparedNews = MutableStateFlow<PreparedNews?>(null)
    private val newsPreparation = Mutex()
    internal val newsFeed: NewsFeed? get() = preparedNews.value?.feed

    internal suspend fun prepareNews(news: List<UniversityNews>, dispatcher: CoroutineDispatcher): NewsFeed {
        preparedNews.value?.takeIf { it.source === news }?.let { return it.feed }
        return withContext(dispatcher) {
            newsPreparation.withLock {
                preparedNews.value?.takeIf { it.source == news }?.let { previous ->
                    preparedNews.value = PreparedNews(news, previous.feed)
                    previous.feed
                } ?: run {
                    val items = news.toNewsItems()
                    NewsFeed(items, items.groupBy { it.category.lowercase() }).also {
                        preparedNews.value = PreparedNews(news, it)
                    }
                }
            }
        }
    }

    private val guard = Mutex()
    private val network = Semaphore(concurrency)
    private val backgroundNetwork = Semaphore(backgroundConcurrency)
    private val entries = linkedMapOf<String, Entry<*>>()
    private var preloadJob: Job? = null
    private var closed = false
    private val scheduleRevision = MutableStateFlow(0L)

    private class Entry<T : Any>(val request: UniDatasetKey<T>) {
        val state = MutableStateFlow(UniDataValue<T>())
        var job: CompletableDeferred<T>? = null
        var leases = 0
        var visibleConsumers = 0
        var savedAt: Long? = null
        var retryAt: Long? = null
        var invalidated = false
        var forcePending = false
        var interactivePending = false
        var forcing = false
        fun clear() { state.value = UniDataValue(revision = state.value.revision + 1) }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> acquire(request: UniDatasetKey<T>): Entry<T> = guard.withLock {
        if (closed) throw CancellationException("Data owner closed")
        val entry = (entries[request.id] as? Entry<T>) ?: Entry(request).also { entries[request.id] = it }
        entry.leases += 1
        scheduleRevision.value += 1
        entry
    }

    private suspend fun release(entry: Entry<*>) = withContext(NonCancellable) {
        guard.withLock {
            entry.leases -= 1
            scheduleRevision.value += 1
            trimIdleEntries()
        }
    }

    private fun trimIdleEntries() {
        while (entries.size > 64) {
            val idle = entries.entries.firstOrNull { it.value.leases == 0 && it.value.job == null } ?: break
            entries.remove(idle.key)
        }
    }

    fun observe(
        requests: List<UniDatasetKey<*>>,
        visible: Flow<Boolean> = flowOf(true),
    ): Flow<UniDataSnapshot> = flow {
        val acquired = mutableListOf<Entry<*>>()
        var visibleNow = false
        try {
            for (request in requests.distinctBy { it.id }) {
                val entry = acquire(request)
                acquired += entry
                start(entry, force = false)
            }
            coroutineScope {
                val visibility = launch {
                    visible.distinctUntilChanged().collect { active ->
                        guard.withLock {
                            if (active != visibleNow) {
                                acquired.forEach { it.visibleConsumers += if (active) 1 else -1 }
                                visibleNow = active
                                scheduleRevision.value += 1
                            }
                        }
                        if (active) acquired.forEach { start(it, force = false) }
                    }
                }
                try {
                    if (acquired.isEmpty()) emit(UniDataSnapshot(emptyMap()))
                    else emitAll(
                        combine(acquired.map { it.state }) { values ->
                            UniDataSnapshot(acquired.mapIndexed { index, entry -> entry.request.id to values[index] }.toMap())
                        },
                    )
                } finally { visibility.cancel() }
            }
        } finally {
            withContext(NonCancellable) {
                guard.withLock { if (visibleNow) acquired.forEach { it.visibleConsumers -= 1 } }
                acquired.forEach { release(it) }
            }
        }
    }

    fun refresh(
        requests: List<UniDatasetKey<*>>,
        force: Boolean = false,
        priority: UniLoadPriority = UniLoadPriority.Interactive,
    ) {
        if (closed || !scope.isActive) {
            logCacheDiagnostic("refresh ignored (closed=$closed active=${scope.isActive} gen=$generation ids=${requests.map { it.id }})")
            return
        }
        scope.launch { refreshRequests(requests, force, invalidated = false, priority = priority) }
    }

    private suspend fun refreshRequests(
        requests: List<UniDatasetKey<*>>,
        force: Boolean,
        invalidated: Boolean,
        priority: UniLoadPriority = UniLoadPriority.Interactive,
    ): List<Deferred<*>> {
        val jobs = mutableListOf<Deferred<*>>()
        for (request in requests.distinctBy { it.id }) {
            val entry = acquire(request)
            try {
                start(entry, force, invalidated, priority = priority)?.let { jobs += it }
            } finally {
                release(entry)
            }
        }
        return jobs
    }

    internal suspend fun invalidate(requests: List<UniDatasetKey<*>>) {
        for (request in requests.distinctBy { it.id }) {
            val entry = acquire(request)
            try {
                val needed = guard.withLock {
                    entry.invalidated = true
                    entry.retryAt = null
                    entry.leases > 1 || entry.job != null
                }
                if (needed) start(entry, force = true, invalidated = true, priority = UniLoadPriority.Interactive)
            } finally { release(entry) }
        }
    }

    /**
     * Runs the 2-stage startup warm-up:
     * 1. Tier 1 ([UniPreloadPlan.immediate]) starts immediately in parallel on the primary
     *    [UniLoadPriority.Interactive] lane so Home renders as fast as possible.
     * 2. Once Tier 1 settles, Tier 2 ([UniPreloadPlan.background]) warms remaining portal datasets
     *    in bounded waves ([backgroundConcurrency] at a time) on the dedicated
     *    [UniLoadPriority.Background] lane, never blocking user navigation.
     */
    fun preload(isProfessor: Boolean) {
        if (closed || !scope.isActive) {
            logCacheDiagnostic("preload ignored (closed=$closed active=${scope.isActive} gen=$generation)")
            return
        }
        preload(
            immediate = UniPreloadPlan.immediate(isProfessor),
            background = UniPreloadPlan.background(isProfessor),
        )
    }

    internal fun preload(
        immediate: List<UniDatasetKey<*>>,
        background: List<UniDatasetKey<*>>,
    ) {
        if (closed || !scope.isActive) {
            logCacheDiagnostic("preload ignored (closed=$closed active=${scope.isActive} gen=$generation)")
            return
        }
        preloadJob?.cancel()
        preloadJob = scope.launch {
            // Tier 1: Critical Home & identity datasets on the primary Interactive lane.
            val immediateJobs = refreshRequests(
                requests = immediate,
                force = false,
                invalidated = false,
                priority = UniLoadPriority.Interactive,
            )
            immediateJobs.forEach { deferred ->
                try {
                    deferred.await()
                } catch (error: CancellationException) {
                    if (!currentCoroutineContext().isActive) throw error
                } catch (_: Throwable) {
                    // Individual dataset errors must never prevent Tier 2 warm-up.
                }
            }

            // Tier 2: Secondary portal datasets on the isolated low-concurrency Background lane.
            val pending = background.distinctBy { it.id }
            if (pending.isEmpty()) return@launch
            val queueLock = Mutex()
            var nextIndex = 0
            val workerCount = backgroundConcurrency.coerceAtMost(pending.size)
            coroutineScope {
                repeat(workerCount) {
                    launch {
                        while (true) {
                            ensureActive()
                            val request = queueLock.withLock {
                                if (nextIndex >= pending.size) null else pending[nextIndex++]
                            } ?: break
                            val entry = acquire(request)
                            val job = try {
                                start(
                                    entry = entry,
                                    force = false,
                                    invalidated = false,
                                    priority = UniLoadPriority.Background,
                                )
                            } finally {
                                release(entry)
                            }
                            if (job != null) {
                                try {
                                    job.await()
                                } catch (error: CancellationException) {
                                    if (!currentCoroutineContext().isActive) throw error
                                } catch (_: Throwable) {
                                    // Retried when the user opens that section or on next TTL cycle.
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private val mutablePortrait = MutableStateFlow<ByteArray?>(null)
    val portrait = mutablePortrait.asStateFlow()
    private val mutableIsOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = mutableIsOffline.asStateFlow()
    private var portraitStarted = false
    private var portraitSource: String? = null

    fun markOnline() {
        mutableIsOffline.value = false
    }

    fun startPortrait(account: UniAccountSummary?) {
        scope.launch {
            guard.withLock {
                if (portraitStarted) return@launch
                portraitStarted = true
            }
            val sources = if (account?.isProfessor == true) flowOf(account.photoUrl)
            else observe(listOf(UniDatasets.Student)).map { snapshot ->
                val student = snapshot.state(UniDatasets.Student)
                student.value?.photoUrl?.takeIf(String::isNotBlank) ?: account?.photoUrl
            }
            sources.distinctUntilChanged().collectLatest { source ->
                portraitSource = source
                if (source.isNullOrBlank()) {
                    mutablePortrait.value = null
                } else {
                    observe(listOf(UniDatasets.portrait(source))).collect { snapshot ->
                        snapshot.value(UniDatasets.portrait(source))?.let { bytes ->
                            val shared = (this@UniCacheEngine.source as? UniPortraitSharer)
                                ?.sharePortrait(source, bytes) ?: bytes
                            guard.withLock {
                                currentCoroutineContext().ensureActive()
                                if (!closed) mutablePortrait.value = shared
                            }
                        }
                    }
                }
            }
        }
    }

    fun refreshPortrait() {
        portraitSource?.takeIf(String::isNotBlank)?.let { refresh(listOf(UniDatasets.portrait(it)), force = true) }
    }

    private fun dueIn(entry: Entry<*>): Long {
        val now = nowMillis()
        entry.retryAt?.let { return (it - now).coerceAtLeast(0) }
        if (entry.invalidated || !entry.state.value.resolved) return 0
        val savedAt = entry.savedAt ?: return 0
        val age = now - savedAt
        if (age < 0) return 0
        val lifetime = entry.request.policy?.maxAgeMillis ?: Long.MAX_VALUE
        return (lifetime - age).coerceAtLeast(0)
    }

    /** One scheduler while the app is visible. It sleeps until observed data actually expires. */
    suspend fun maintainFreshData(): Nothing {
        scheduleRevision.collectLatest {
            while (true) {
                val wait = guard.withLock {
                    entries.values.filter { it.visibleConsumers > 0 && it.job == null && it.request.policy != null }
                        .minOfOrNull(::dueIn)
                } ?: awaitCancellation()
                delay(wait.coerceAtLeast(1))
                val due = guard.withLock {
                    entries.values.filter {
                        it.visibleConsumers > 0 && it.job == null && it.request.policy != null && dueIn(it) == 0L
                    }.map { it.request }
                }
                if (due.isEmpty()) continue
                // Starting requests changes scheduleRevision. Run that work in the owner's scope.
                refresh(due)
                awaitCancellation()
            }
        }
        awaitCancellation()
    }

    private suspend fun <T : Any> start(
        entry: Entry<T>,
        force: Boolean,
        invalidated: Boolean = false,
        priority: UniLoadPriority = UniLoadPriority.Interactive,
    ): Deferred<T>? = guard.withLock {
        if (closed) {
            logCacheDiagnostic("start rejected (closed) id=${entry.request.id} gen=$generation force=$force")
            throw CancellationException("Data owner closed")
        }
        entry.job?.let {
            if (invalidated || (force && !entry.forcing)) entry.forcePending = true
            if (priority == UniLoadPriority.Interactive) entry.interactivePending = true
            if (force) logCacheDiagnostic("start coalesced into in-flight job id=${entry.request.id} gen=$generation forcing=${entry.forcing} pending=${entry.forcePending}")
            return@withLock it
        }
        if (!force && !invalidated && dueIn(entry) > 0) return@withLock null
        val effectiveForce = force || entry.invalidated
        entry.forcing = effectiveForce
        entry.invalidated = false
        entry.forcePending = false
        entry.interactivePending = priority == UniLoadPriority.Interactive
        entry.state.value = entry.state.value.copy(refreshing = true, error = null)
        val completion = CompletableDeferred<T>(scope.coroutineContext[Job])
        entry.job = completion
        scope.launch {
            try {
                var hydratedFreshCache = false
                if (entry.state.value.value == null && source is PortalUniGateway) {
                    val initialCache = try {
                        source.readCached(entry.request)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
                    initialCache?.let { cached ->
                        guard.withLock {
                            currentCoroutineContext().ensureActive()
                            if (closed) throw CancellationException("Data owner closed")
                            entry.state.value = entry.state.value.copy(value = cached.value, revision = entry.state.value.revision + 1)
                            entry.savedAt = cached.savedAtMillis
                            if (!effectiveForce && !entry.forcePending && !entry.invalidated && dueIn(entry) > 0) {
                                entry.state.value = entry.state.value.copy(
                                    refreshing = false,
                                    error = null,
                                    revision = entry.state.value.revision + 1,
                                )
                                entry.job = null
                                entry.forcing = false
                                entry.retryAt = null
                                completion.complete(cached.value)
                                trimIdleEntries()
                                scheduleRevision.value += 1
                                hydratedFreshCache = true
                            }
                        }
                    }
                }
                if (hydratedFreshCache) return@launch
                var mustRefresh = effectiveForce
                var currentPriority = priority
                while (true) {
                    guard.withLock {
                        mustRefresh = mustRefresh || entry.forcePending
                        if (entry.interactivePending) currentPriority = UniLoadPriority.Interactive
                        entry.forcePending = false
                        entry.interactivePending = false
                        entry.forcing = mustRefresh
                    }
                    val lane = if (currentPriority == UniLoadPriority.Background) backgroundNetwork else network
                    val result = try {
                        Result.success(
                            lane.withPermit {
                                val timeoutMillis = if (entry.request.id.startsWith("library-")) 95_000L else 45_000L
                                withTimeout(timeoutMillis) {
                                    val streamLoader = entry.request.stream
                                    if (streamLoader != null) {
                                        var lastValue: T? = null
                                        streamLoader(source, mustRefresh).collect { emitted ->
                                            lastValue = emitted
                                            guard.withLock {
                                                currentCoroutineContext().ensureActive()
                                                if (closed) throw CancellationException("Data owner closed")
                                                if (!entry.forcePending && !entry.invalidated && entry.state.value.value != emitted) {
                                                    entry.state.value = entry.state.value.copy(
                                                        value = emitted,
                                                        error = null,
                                                        refreshing = true,
                                                        revision = entry.state.value.revision + 1,
                                                    )
                                                }
                                            }
                                        }
                                        lastValue ?: entry.request.load(source, mustRefresh)
                                    } else {
                                        entry.request.load(source, mustRefresh)
                                    }
                                }
                            },
                        )
                    } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
                        logCacheDiagnostic("load timeout id=${entry.request.id} gen=$generation force=$mustRefresh")
                        Result.failure(com.anto426.unisdk.errors.UniSdkException(com.anto426.unisdk.errors.UniSdkErrorCode.FEATURE_LOAD_TIMEOUT, error))
                    }
                    catch (error: CancellationException) {
                        logCacheDiagnostic("load cancelled id=${entry.request.id} gen=$generation active=${currentCoroutineContext().isActive} reason=${error.message}")
                        throw error
                    }
                    catch (error: Throwable) {
                        logCacheDiagnostic("load failed id=${entry.request.id} gen=$generation type=${error::class.simpleName} msg=${error.message}")
                        Result.failure(error)
                    }
                    val savedAt = if (result.isSuccess && source is PortalUniGateway) {
                        try { source.readCachedSavedAtMillis(entry.request) }
                        catch (error: CancellationException) { throw error }
                        catch (_: Exception) { null }
                    } else null
                    val again = guard.withLock {
                        currentCoroutineContext().ensureActive()
                        if (closed) throw CancellationException("Data owner closed")
                        if (entry.forcePending) {
                            mustRefresh = true
                            true
                        } else {
                            if (result.isSuccess) {
                                mutableIsOffline.value = false
                            } else if (result.exceptionOrNull()?.isOfflineNetworkFailure() == true) {
                                mutableIsOffline.value = true
                            }
                            entry.state.value = entry.state.value.copy(
                                value = result.getOrNull() ?: entry.state.value.value,
                                error = result.exceptionOrNull(),
                                refreshing = false,
                                revision = entry.state.value.revision + 1,
                            )
                            entry.job = null
                            entry.forcing = false
                            entry.invalidated = false
                            if (result.isSuccess) {
                                entry.savedAt = savedAt ?: nowMillis()
                                val age = nowMillis() - entry.savedAt!!
                                entry.retryAt = if (age >= (entry.request.policy?.maxAgeMillis ?: Long.MAX_VALUE)) {
                                    nowMillis() + (entry.request.policy?.retryDelayMillis ?: 60_000L)
                                } else null
                            } else entry.retryAt = nowMillis() + (entry.request.policy?.retryDelayMillis ?: 60_000L)
                            result.fold(completion::complete, completion::completeExceptionally)
                            trimIdleEntries()
                            scheduleRevision.value += 1
                            false
                        }
                    }
                    if (!again) {
                        break
                    }
                }
            } catch (error: CancellationException) {
                logCacheDiagnostic("entry cancelled id=${entry.request.id} gen=$generation active=${currentCoroutineContext().isActive} closed=$closed reason=${error.message}")
                if (currentCoroutineContext().isActive) {
                    reportLoadFailure(entry, completion, IllegalStateException(null, error))
                } else completion.cancel(error)
            } catch (error: Throwable) {
                reportLoadFailure(entry, completion, error)
            } finally {
                withContext(NonCancellable) {
                    guard.withLock {
                        if (entry.job === completion) {
                            entry.job = null
                            entry.forcing = false
                            entry.state.value = entry.state.value.copy(refreshing = false)
                            scheduleRevision.value += 1
                        }
                    }
                }
            }
        }
        completion
    }

    private suspend fun <T : Any> reportLoadFailure(
        entry: Entry<T>,
        completion: CompletableDeferred<T>,
        error: Throwable,
    ) {
        guard.withLock {
            if (!closed && entry.job === completion) {
                if (error.isOfflineNetworkFailure()) {
                    mutableIsOffline.value = true
                }
                entry.state.value = entry.state.value.copy(
                    error = error,
                    refreshing = false,
                    revision = entry.state.value.revision + 1,
                )
                entry.retryAt = nowMillis() + (entry.request.policy?.retryDelayMillis ?: 60_000L)
            }
        }
        completion.completeExceptionally(error)
    }

    private fun Throwable.isOfflineNetworkFailure(): Boolean {
        val sdkError = this as? com.anto426.unisdk.errors.UniSdkException
        if (sdkError != null) {
            return when (sdkError.errorCode) {
                com.anto426.unisdk.errors.UniSdkErrorCode.NETWORK_REQUEST_FAILED,
                com.anto426.unisdk.errors.UniSdkErrorCode.NETWORK_TIMEOUT,
                com.anto426.unisdk.errors.UniSdkErrorCode.FEATURE_LOAD_TIMEOUT,
                com.anto426.unisdk.errors.UniSdkErrorCode.SERVICE_UNAVAILABLE,
                com.anto426.unisdk.errors.UniSdkErrorCode.APP_BACKEND_UNAVAILABLE,
                com.anto426.unisdk.errors.UniSdkErrorCode.CINECA_UNAVAILABLE,
                com.anto426.unisdk.errors.UniSdkErrorCode.REMOTE_REQUEST_FAILED,
                com.anto426.unisdk.errors.UniSdkErrorCode.SESSION_NOT_AVAILABLE,
                -> true
                else -> false
            }
        }
        val name = this::class.simpleName.orEmpty()
        return name.contains("IOException", ignoreCase = true) ||
            name.contains("ConnectException", ignoreCase = true) ||
            name.contains("UnknownHost", ignoreCase = true) ||
            name.contains("UnresolvedAddress", ignoreCase = true) ||
            name.contains("Timeout", ignoreCase = true) ||
            (cause != null && cause !== this && cause!!.isOfflineNetworkFailure())
    }

    internal suspend fun <T : Any> get(request: UniDatasetKey<T>, force: Boolean): T {
        val entry = acquire(request)
        return try {
            val job = start(entry, force)
            if (job != null) {
                try {
                    job.await()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    if (!force) entry.state.value.value ?: throw error else throw error
                }
            } else {
                entry.state.value.let { it.value ?: throw checkNotNull(it.error) }
            }
        } finally { release(entry) }
    }

    suspend fun close() {
        guard.withLock {
            closed = true
            preloadJob?.cancel()
            scope.cancel()
            entries.values.forEach { it.clear() }
            entries.clear()
            preparedNews.value = null
            mutablePortrait.value = null
        }
    }

    override suspend fun loadCareer(forceRefresh: Boolean) = get(UniDatasets.Career, forceRefresh)
    override suspend fun loadProfessorDashboard(forceRefresh: Boolean) = get(UniDatasets.Professor, forceRefresh)
    override suspend fun loadStudyPlan(forceRefresh: Boolean) = get(UniDatasets.StudyPlan, forceRefresh)
    override suspend fun loadExamStatistics(forceRefresh: Boolean) = get(UniDatasets.ExamStatistics, forceRefresh)
    override suspend fun loadExamRounds(forceRefresh: Boolean) = get(UniDatasets.Exams, forceRefresh)
    override suspend fun loadTaxes(forceRefresh: Boolean) = get(UniDatasets.Taxes, forceRefresh)
    override suspend fun loadStudentDetails(forceRefresh: Boolean) = get(UniDatasets.Student, forceRefresh)
    override suspend fun loadConnectedDevices(forceRefresh: Boolean) = get(UniDatasets.Devices, forceRefresh)
    override suspend fun loadAttendanceHistory(forceRefresh: Boolean) = get(UniDatasets.Attendance, forceRefresh)
    override suspend fun loadUniversityNews(forceRefresh: Boolean) = get(UniDatasets.News, forceRefresh)
    override suspend fun loadUniversityContacts(forceRefresh: Boolean) = get(UniDatasets.Contacts, forceRefresh)
    override suspend fun loadSurveyCourses(forceRefresh: Boolean) = get(UniDatasets.Surveys, forceRefresh)

    override suspend fun loadTransportData(forceRefresh: Boolean) = get(UniDatasets.Transport, forceRefresh)
    override suspend fun loadCourseSyllabus(adsceId: String, forceRefresh: Boolean) = get(UniDatasets.syllabus(adsceId), forceRefresh)
    override suspend fun loadProfileImage(source: String, forceRefresh: Boolean) = get(UniDatasets.portrait(source), forceRefresh)
    override suspend fun loadSurveyFirstPage(courseId: String, tagList: String) = source.loadSurveyFirstPage(courseId, tagList)

    override suspend fun searchLibraryBooks(query: String, page: Int) = get(UniDatasets.libraryCatalog(query, page), false)
    override suspend fun loadLibraryBook(id: String) = get(UniDatasets.libraryBook(id), false)
    override suspend fun loadLibraryMovements(forceRefresh: Boolean) = get(UniDatasets.LibraryMovements, forceRefresh)
    override suspend fun loadLibraryBookingOverview() = get(UniDatasets.LibrarySpaces, false)

    override suspend fun bookExamRound(round: ExamRound) = source.bookExamRound(round).also { invalidate(listOf(UniDatasets.Exams)) }
    override suspend fun cancelExamRound(round: ExamRound) = source.cancelExamRound(round).also { invalidate(listOf(UniDatasets.Exams)) }
    override suspend fun disconnectDevice(targetToken: String) = source.disconnectDevice(targetToken).also { invalidate(listOf(UniDatasets.Devices)) }
    override suspend fun disconnectAllOtherDevices() = source.disconnectAllOtherDevices().also { invalidate(listOf(UniDatasets.Devices)) }
    override suspend fun registerAttendance(qrCode: String, deviceLatitude: Double?, deviceLongitude: Double?, deviceAccuracyMeters: Double?) =
        source.registerAttendance(qrCode, deviceLatitude, deviceLongitude, deviceAccuracyMeters).also { invalidate(listOf(UniDatasets.Attendance)) }
    override suspend fun saveSurvey(courseId: String, request: SurveySaveRequest) = source.saveSurvey(courseId, request).also {
        invalidate(listOf(UniDatasets.Surveys, UniDatasets.Exams))
    }
    override suspend fun bookTransport(request: TransportBookingRequest) = source.bookTransport(request).also { invalidate(listOf(UniDatasets.Transport)) }
    override suspend fun deleteTransportBooking(bookingId: String) = source.deleteTransportBooking(bookingId).also {
        val ticketEntries = guard.withLock {
            entries.values.map { it.request }.filter { it.id == "ticket-image/$bookingId" }
        }
        invalidate(listOf(UniDatasets.Transport) + ticketEntries)
    }

    override suspend fun confirmLibraryBookRequest(draftId: String) = source.confirmLibraryBookRequest(draftId).also {
        val bookEntries = guard.withLock {
            entries.values.map { it.request }.filter { it.id.startsWith("library-book/") }
        }
        invalidate(listOf(UniDatasets.LibraryMovements) + bookEntries)
    }
    override suspend fun cancelLibraryMovement(movementToken: String) = source.cancelLibraryMovement(movementToken).also {
        invalidate(listOf(UniDatasets.LibraryMovements))
    }
    override suspend fun renewLibraryMovement(movementToken: String) = source.renewLibraryMovement(movementToken).also {
        invalidate(listOf(UniDatasets.LibraryMovements))
    }
    override suspend fun bookLibrarySpace(
        calendarId: String,
        slotIds: List<String>,
        note: String,
        deviceAddresses: Map<String, String>,
    ) = source.bookLibrarySpace(calendarId, slotIds, note, deviceAddresses).also { outcome ->
        if (outcome.confirmed) invalidate(listOf(UniDatasets.LibrarySpaces))
    }
    override suspend fun cancelLibrarySpaceBooking(bookingToken: String) = source.cancelLibrarySpaceBooking(bookingToken).also {
        invalidate(listOf(UniDatasets.LibrarySpaces))
    }
}

/** ViewModels share the active owner; isolated source fakes use the same observable contract. */
fun UniGateway.sharedEngine(scope: CoroutineScope): UniCacheEngine =
    when (this) {
        is UniCacheEngine -> this
        is UniRepository -> this.engine
        else -> UniCacheEngine(this, scope)
    }

fun UniCacheEngine.observeIn(
    scope: CoroutineScope,
    requests: List<UniDatasetKey<*>>,
    partial: Boolean = false,
    subscriptions: StateFlow<Int>? = null,
    render: suspend (UniDataSnapshot) -> Unit,
) = scope.launch {
    observe(requests, subscriptions?.map { it > 0 } ?: flowOf(true))
        .filter { partial || it.resolved }
        .distinctUntilChangedBy { it.version }
        .collect { render(it) }
}
