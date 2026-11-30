package com.anto426.uniapp.data

import com.anto426.uniapp.data.contract.LibraryBookDetail
import com.anto426.uniapp.data.contract.LibraryBookingOverview
import com.anto426.uniapp.data.contract.LibraryCatalogPage
import com.anto426.uniapp.data.contract.LibraryMovementItem
import com.anto426.unisdk.model.AttendanceRecord
import com.anto426.unisdk.model.ConnectedDevice
import com.anto426.unisdk.model.CourseSyllabus
import com.anto426.unisdk.model.ExamRound
import com.anto426.unisdk.model.ExamStatisticRecord
import com.anto426.unisdk.model.ProfessorDashboard
import com.anto426.unisdk.model.StudentDetails
import com.anto426.unisdk.model.SurveyCourse
import com.anto426.unisdk.model.TaxDetail
import com.anto426.unisdk.model.TransportData
import com.anto426.unisdk.model.UniversityContact
import com.anto426.unisdk.model.UniversityNews
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
// ============================================================================
// 1. Cryptographic Cache Identity & Owner Verification
// ============================================================================

/** Versioned, domain-separated cache addresses; previous hashCode keys are intentionally ignored. */
internal fun profileCacheKey(profileId: String?, key: String): String {
    val owner = profileId?.let { "value:${it.length}:$it" } ?: "absent"
    return "profile-v2-${cacheIdentityDigest(owner)}-${cacheIdentityDigest(key)}"
}

internal fun datasetCacheKey(kind: String, id: String): String =
    "$kind-v2-${cacheIdentityDigest(id)}"

internal expect fun cacheIdentityDigest(value: String): String

internal expect fun logCacheDiagnostic(message: String)

/** Fixed sources belong to exactly one career, including an explicitly absent profile id. */
internal fun requireDataRequestOwner(
    activeAccountId: String,
    activeProfileId: String?,
    fixedAccountId: String?,
    fixedProfileId: String?,
) {
    if (fixedAccountId != null &&
        (fixedAccountId != activeAccountId || fixedProfileId != activeProfileId)
    ) {
        throw CancellationException("The data source belongs to a previous account or profile")
    }
}

// ============================================================================
// 2. Unified Cache Policies
// ============================================================================

/** One freshness policy per dataset, shared by memory and encrypted disk storage. */
data class UniCachePolicy(
    val maxAgeMillis: Long,
    val retryDelayMillis: Long = 60_000L,
) {
    init {
        require(maxAgeMillis >= 0L)
        require(retryDelayMillis > 0L)
    }
}

object UniCachePolicies {
    val Transport = UniCachePolicy(minutes(2))
    val ConnectedDevices = UniCachePolicy(0L, retryDelayMillis = 30_000L)
    val LibraryMovements = UniCachePolicy(minutes(5))
    val LibrarySpaces = UniCachePolicy(minutes(5))
    val LibraryBookDetail = UniCachePolicy(minutes(10))
    val LibraryCatalog = UniCachePolicy(minutes(5))
    val ExamRounds = UniCachePolicy(minutes(15))
    val ProfessorDashboard = UniCachePolicy(minutes(15))
    val AppUpdate = UniCachePolicy(minutes(15))
    val SurveyCourses = UniCachePolicy(minutes(30))
    val Attendance = UniCachePolicy(minutes(30))
    val News = UniCachePolicy(minutes(2), retryDelayMillis = 30_000L)
    val Taxes = UniCachePolicy(hours(2))
    val TaxDetail = UniCachePolicy(minutes(30))
    val StudyPlan = UniCachePolicy(hours(6))
    val Career = UniCachePolicy(hours(6))
    val ExamStatistics = UniCachePolicy(hours(6))
    val StudentDetails = UniCachePolicy(hours(6))
    val GitHubProject = UniCachePolicy(hours(6))
    val Contacts = UniCachePolicy(hours(24))
    val ProfileImage = UniCachePolicy(hours(24 * 7))
    val CourseSyllabus = UniCachePolicy(hours(24 * 7))

    private fun minutes(value: Long): Long = value * 60_000L
    private fun hours(value: Long): Long = value * 60L * 60_000L
}

// ============================================================================
// 3. Reactive Dataset State & Snapshot
// ============================================================================

/** Values remain visible during refresh; errors belong to their own dataset. */
data class UniDataValue<T : Any>(
    val value: T? = null,
    val refreshing: Boolean = false,
    val error: Throwable? = null,
    val revision: Long = 0,
) {
    val resolved: Boolean get() = value != null || error != null
}

class UniDataSnapshot internal constructor(private val values: Map<String, UniDataValue<*>>) {
    val resolved: Boolean get() = values.values.all { it.resolved }
    val refreshing: Boolean get() = values.values.any { it.refreshing }
    val firstError: Throwable? get() = values.values.firstNotNullOfOrNull { it.error }
    fun throwIfFailed() { firstError?.let { throw it } }
    internal val version get() = values.mapValues { (_, state) -> Triple(state.revision, state.value != null, state.error != null) }
    fun <T : Any> value(request: UniDatasetKey<T>): T? = state(request).value
    fun <T : Any> require(request: UniDatasetKey<T>): T =
        state(request).let { it.value ?: throw (it.error ?: IllegalStateException("Dataset ${request.id} is not ready")) }
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> state(request: UniDatasetKey<T>): UniDataValue<T> =
        values[request.id] as? UniDataValue<T> ?: UniDataValue()
}

// ============================================================================
// 4. Declarative Dataset Keys
// ============================================================================

/** A dataset has one identity, cache policy and loader, independently of its consumers. */
class UniDatasetKey<T : Any> internal constructor(
    val id: String,
    internal val cacheKey: String? = null,
    internal val serializer: KSerializer<T>? = null,
    internal val policy: UniCachePolicy? = null,
    internal val stream: (UniGateway.(Boolean) -> Flow<T>)? = null,
    internal val load: suspend UniGateway.(Boolean) -> T,
)

internal object UniDiskCacheKeys {
    const val CAREER = "career-v2"
    const val PROFESSOR_DASHBOARD = "professor-dashboard"
    const val STUDY_PLAN = "study-plan-v2"
    const val EXAM_STATISTICS = "exam-statistics-v1"
    const val EXAM_ROUNDS = "exam-rounds"
    const val TAXES = "taxes"
    const val STUDENT_DETAILS = "student-details-v2"
    const val CONNECTED_DEVICES = "connected-devices"
    const val ATTENDANCE = "attendance"
    const val UNIVERSITY_NEWS = "university-news-v3"
    const val UNIVERSITY_CONTACTS = "university-contacts-v2"
    const val SURVEY_COURSES = "survey-courses"
    const val TRANSPORT_DATA = "transport-data"
    const val COURSE_SYLLABUS = "course-syllabus-v2"
    const val TAX_DETAIL = "tax-detail"
}

object UniDatasets {
    val Career: UniDatasetKey<com.anto426.unisdk.model.Career> =
        UniDatasetKey("career", UniDiskCacheKeys.CAREER, com.anto426.unisdk.model.Career.serializer(), UniCachePolicies.Career, UniGateway::streamCareer, UniGateway::loadCareer)
    val Professor: UniDatasetKey<ProfessorDashboard> =
        UniDatasetKey("professor", UniDiskCacheKeys.PROFESSOR_DASHBOARD, ProfessorDashboard.serializer(), UniCachePolicies.ProfessorDashboard, UniGateway::streamProfessorDashboard, UniGateway::loadProfessorDashboard)
    val StudyPlan: UniDatasetKey<com.anto426.unisdk.model.StudyPlan> =
        UniDatasetKey("study-plan", UniDiskCacheKeys.STUDY_PLAN, com.anto426.unisdk.model.StudyPlan.serializer(), UniCachePolicies.StudyPlan, load = UniGateway::loadStudyPlan)
    val ExamStatistics: UniDatasetKey<List<ExamStatisticRecord>> =
        UniDatasetKey("exam-statistics", UniDiskCacheKeys.EXAM_STATISTICS, ListSerializer(ExamStatisticRecord.serializer()), UniCachePolicies.ExamStatistics, load = UniGateway::loadExamStatistics)
    val Exams: UniDatasetKey<List<ExamRound>> =
        UniDatasetKey("exam-rounds", UniDiskCacheKeys.EXAM_ROUNDS, ListSerializer(ExamRound.serializer()), UniCachePolicies.ExamRounds, UniGateway::streamExamRounds, UniGateway::loadExamRounds)
    val Taxes: UniDatasetKey<com.anto426.unisdk.model.Taxes> =
        UniDatasetKey("taxes", UniDiskCacheKeys.TAXES, com.anto426.unisdk.model.Taxes.serializer(), UniCachePolicies.Taxes, load = UniGateway::loadTaxes)
    val Student: UniDatasetKey<StudentDetails> =
        UniDatasetKey("student", UniDiskCacheKeys.STUDENT_DETAILS, StudentDetails.serializer(), UniCachePolicies.StudentDetails, load = UniGateway::loadStudentDetails)
    val Devices: UniDatasetKey<List<ConnectedDevice>> =
        UniDatasetKey("devices", UniDiskCacheKeys.CONNECTED_DEVICES, ListSerializer(ConnectedDevice.serializer()), UniCachePolicies.ConnectedDevices, load = UniGateway::loadConnectedDevices)
    val Attendance: UniDatasetKey<List<AttendanceRecord>> =
        UniDatasetKey("attendance", UniDiskCacheKeys.ATTENDANCE, ListSerializer(AttendanceRecord.serializer()), UniCachePolicies.Attendance, load = UniGateway::loadAttendanceHistory)
    val News: UniDatasetKey<List<UniversityNews>> =
        UniDatasetKey("news", UniDiskCacheKeys.UNIVERSITY_NEWS, ListSerializer(UniversityNews.serializer()), UniCachePolicies.News, UniGateway::streamUniversityNews, UniGateway::loadUniversityNews)
    val Contacts: UniDatasetKey<List<UniversityContact>> =
        UniDatasetKey("contacts", UniDiskCacheKeys.UNIVERSITY_CONTACTS, ListSerializer(UniversityContact.serializer()), UniCachePolicies.Contacts, load = UniGateway::loadUniversityContacts)
    val Surveys: UniDatasetKey<List<SurveyCourse>> =
        UniDatasetKey("surveys", UniDiskCacheKeys.SURVEY_COURSES, ListSerializer(SurveyCourse.serializer()), UniCachePolicies.SurveyCourses, load = UniGateway::loadSurveyCourses)
    val Transport: UniDatasetKey<TransportData> =
        UniDatasetKey("transport", UniDiskCacheKeys.TRANSPORT_DATA, TransportData.serializer(), UniCachePolicies.Transport, UniGateway::streamTransportData, UniGateway::loadTransportData)
    val LibraryMovements: UniDatasetKey<List<LibraryMovementItem>> =
        UniDatasetKey("library-movements", policy = UniCachePolicies.LibraryMovements) { force -> loadLibraryMovements(force) }
    val LibrarySpaces: UniDatasetKey<LibraryBookingOverview> =
        UniDatasetKey("library-spaces", policy = UniCachePolicies.LibrarySpaces) { loadLibraryBookingOverview() }

    fun syllabus(id: String): UniDatasetKey<CourseSyllabus> =
        UniDatasetKey("syllabus/$id", datasetCacheKey(UniDiskCacheKeys.COURSE_SYLLABUS, id), CourseSyllabus.serializer(), UniCachePolicies.CourseSyllabus) { force ->
            loadCourseSyllabus(id, force)
        }

    fun taxDetail(invoiceId: String): UniDatasetKey<TaxDetail> =
        UniDatasetKey("tax-detail/$invoiceId", datasetCacheKey(UniDiskCacheKeys.TAX_DETAIL, invoiceId), TaxDetail.serializer(), UniCachePolicies.TaxDetail) { force ->
            loadTaxDetail(invoiceId, force)
        }

    fun portrait(source: String): UniDatasetKey<ByteArray> =
        UniDatasetKey("portrait/$source", policy = UniCachePolicies.ProfileImage) { force ->
            loadProfileImage(source, force)
        }

    fun libraryBook(bookId: String): UniDatasetKey<LibraryBookDetail> =
        UniDatasetKey("library-book/$bookId", policy = UniCachePolicies.LibraryBookDetail) {
            loadLibraryBook(bookId)
        }

    fun libraryCatalog(query: String, page: Int): UniDatasetKey<LibraryCatalogPage> =
        UniDatasetKey("library-search/$page:${query.trim().lowercase()}", policy = UniCachePolicies.LibraryCatalog) {
            searchLibraryBooks(query, page)
        }
}

// ============================================================================
// 4b. Tiered Preload Strategy & Priority Lanes
// ============================================================================

/** Network execution lane for shared dataset loads. */
enum class UniLoadPriority {
    /** User-visible screens, critical Home datasets, and manual refreshes. Uses the primary lane. */
    Interactive,
    /** Silent startup warm-up after Home settles. Uses the dedicated low-concurrency lane. */
    Background,
    /** Heavy/external-auth or parameterized datasets loaded strictly on-demand. */
    OnDemand,
}

/**
 * Declarative 3-tier loading plan for startup warm-up:
 * - Tier 1 (Immediate / Interactive): Home & profile datasets loaded first on the primary lane.
 * - Tier 2 (Background): Remaining portal datasets warmed silently (max 2 concurrent) after Tier 1
 *   settles, without competing with active user navigation.
 * - Tier 3 (OnDemand): External-auth library datasets and parameterized detail queries.
 */
object UniPreloadPlan {
    val studentImmediate: List<UniDatasetKey<*>> = listOf(
        UniDatasets.Student,
        UniDatasets.Career,
        UniDatasets.StudyPlan,
        UniDatasets.Exams,
        UniDatasets.Taxes,
    )

    val studentBackground: List<UniDatasetKey<*>> = listOf(
        UniDatasets.News,
        UniDatasets.Transport,
        UniDatasets.Attendance,
        UniDatasets.Surveys,
        UniDatasets.Devices,
        UniDatasets.Contacts,
    )

    val professorImmediate: List<UniDatasetKey<*>> = listOf(
        UniDatasets.Professor,
    )

    val professorBackground: List<UniDatasetKey<*>> = listOf(
        UniDatasets.News,
        UniDatasets.Devices,
        UniDatasets.Contacts,
    )

    val onDemand: List<UniDatasetKey<*>> = listOf(
        UniDatasets.LibraryMovements,
        UniDatasets.LibrarySpaces,
    )

    fun immediate(isProfessor: Boolean): List<UniDatasetKey<*>> =
        if (isProfessor) professorImmediate else studentImmediate

    fun background(isProfessor: Boolean): List<UniDatasetKey<*>> =
        if (isProfessor) professorBackground else studentBackground
}

