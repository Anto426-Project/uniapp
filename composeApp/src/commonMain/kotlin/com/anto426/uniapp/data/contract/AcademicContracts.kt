package com.anto426.uniapp.data.contract

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.anto426.liquidmonet.components.cards.statuscard.LiquidStatusType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
// ============================================================================
// 1. Identity & Badge Sub-Contract
// ============================================================================

@Immutable
data class UniIdentityContract(
    val isProfessor: Boolean = false,
    val fullName: String = "",
    val initials: String = "",
    val username: String = "",
    val matricola: String = "",
    val email: String = "",
    val degreeName: String = "",
    val departmentName: String = "",
    val departmentId: String = "",
    val teacherId: String = "",
    val degreeSummary: String = "",
    val primaryStudentId: String? = null,
    val badgeCode: String = "",
    val badgeQrValue: String = "",
    val badgeBarcodeValue: String = "",
    val photoUrl: String? = null,
    val photoData: ByteArray? = null,
) {
    val badgeDisplayValue: String get() = badgeCode.ifBlank { matricola }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UniIdentityContract) return false
        return isProfessor == other.isProfessor &&
            fullName == other.fullName &&
            initials == other.initials &&
            username == other.username &&
            matricola == other.matricola &&
            email == other.email &&
            degreeName == other.degreeName &&
            departmentName == other.departmentName &&
            departmentId == other.departmentId &&
            teacherId == other.teacherId &&
            degreeSummary == other.degreeSummary &&
            primaryStudentId == other.primaryStudentId &&
            badgeCode == other.badgeCode &&
            badgeQrValue == other.badgeQrValue &&
            badgeBarcodeValue == other.badgeBarcodeValue &&
            photoUrl == other.photoUrl &&
            photoData.contentEquals(other.photoData)
    }

    override fun hashCode(): Int {
        var result = isProfessor.hashCode()
        result = 31 * result + fullName.hashCode()
        result = 31 * result + initials.hashCode()
        result = 31 * result + username.hashCode()
        result = 31 * result + matricola.hashCode()
        result = 31 * result + email.hashCode()
        result = 31 * result + degreeName.hashCode()
        result = 31 * result + departmentName.hashCode()
        result = 31 * result + departmentId.hashCode()
        result = 31 * result + teacherId.hashCode()
        result = 31 * result + degreeSummary.hashCode()
        result = 31 * result + (primaryStudentId?.hashCode() ?: 0)
        result = 31 * result + badgeCode.hashCode()
        result = 31 * result + badgeQrValue.hashCode()
        result = 31 * result + badgeBarcodeValue.hashCode()
        result = 31 * result + (photoUrl?.hashCode() ?: 0)
        result = 31 * result + (photoData?.contentHashCode() ?: 0)
        return result
    }
}

// ============================================================================
// 3. Academic (Career + Study Plan + Grades) Sub-Contract
// ============================================================================

@Immutable
data class UniAcademicContract(
    val averageLabel: String = "â€”",
    val averageValue: Double? = null,
    val degreeBaseLabel: String = "â€”",
    val degreeBaseValue: Double? = null,
    val acquiredCfu: Int = 0,
    val gradedCfu: Int = 0,
    val targetCfu: Int = 180,
    val remainingCfu: Int = 180,
    val progress: Float = 0f,
    val currentYear: Int = 1,
    val totalYears: Int = 1,
    val academicYearLabel: String = "",
    val statusLabel: String = "",
    val completedExamsCount: Int = 0,
    val completedStudyCoursesCount: Int = 0,
    val totalStudyCoursesCount: Int = 0,
    val plannedActivitiesCount: Int = 0,
    val lodeCount: Int = 0,
    val studyPlanYears: List<Int> = emptyList(),
    val availableYears: List<Int> = emptyList(),
    val transcriptExams: List<ExamRecord> = emptyList(),
    val examsByYear: Map<Int, List<ExamRecord>> = emptyMap(),
    val studyYears: List<StudyYear> = emptyList(),
    val gradedExams: List<GradeExam> = emptyList(),
    val simulatableCourses: List<SimulationItem> = emptyList(),
)

data class ExamRecord(
    val name: String,
    val grade: String,
    val cfu: String,
    val date: String,
    val year: Int = 1,
    val code: String = "",
    val lode: Boolean = false,
)

enum class CourseStatus { COMPLETED, ACTIVE, PLANNED }

data class StudyCourse(
    val id: String = "",
    val name: String,
    val cfu: String,
    val status: CourseStatus,
    val professor: String = "",
    val description: String = "",
    val semester: String = "",
    val grade: String? = null,
    val examDate: String? = null,
    val year: Int = 0,
    val ssd: String = "",
    val taf: String = "",
    val lingua: String = "",
    val obiettivi: String = "",
    val contenuti: String = "",
    val testiRiferimento: String = "",
    val metodiDidattici: String = "",
    val modalitaVerifica: String = "",
    val prerequisiti: String = "",
    val courseUrl: String? = null,
    val adId: String = "",
    val code: String = "",
)

data class StudyYear(
    val yearNumber: Int = 1,
    val yearName: String,
    val courses: List<StudyCourse>,
    val icon: ImageVector? = null,
)

data class GradeExam(
    val name: String,
    val grade: Int,
    val cfu: Int,
)

@Serializable
data class SimulationItem(
    val id: String,
    val name: String,
    val cfu: Int,
    val grade: Int,
    val isEnabled: Boolean = false,
    val isCustom: Boolean = false,
)

@Immutable
data class CourseExamYearStats(
    val academicYear: Int,
    val passedCount: Int,
    val averageGrade: Double?,
    val gradeCounts: List<Int>,
    val punctualityCounts: List<Int>,
) {
    val academicYearLabel: String
        get() = "$academicYear/${(academicYear + 1).toString().takeLast(2)}"
}

@Immutable
data class CourseExamStatistics(
    val courseCode: String,
    val isJudgementOnly: Boolean,
    val totalPassedCount: Int,
    val overallAverageGrade: Double?,
    val years: List<CourseExamYearStats>,
    val totalGradeCounts: List<Int>,
    val totalPunctualityCounts: List<Int>,
)

data class ResolvedCourseDetail(
    val course: StudyCourse,
    val professorContact: ContactData? = null,
    val examRounds: List<ExamSession> = emptyList(),
    val statistics: CourseExamStatistics? = null,
)

// ============================================================================
// 4. Exam Rounds & Exam History Sub-Contract
// ============================================================================

@Immutable
data class UniExamsContract(
    val upcomingRounds: List<ExamSession> = emptyList(),
    val bookableRounds: List<ExamSession> = emptyList(),
    val bookedRounds: List<ExamSession> = emptyList(),
    val openBookableCount: Int = 0,
    val bookedCount: Int = 0,
    val nextOpenExamLabel: String = "",
    val history: List<PastExam> = emptyList(),
)

enum class PastExamStatus { VERBALIZED, BOOKED_PAST }

data class PastExam(
    val name: String,
    val date: String,
    val grade: String = "",
    val status: PastExamStatus = PastExamStatus.VERBALIZED,
    val id: String = "",
    val time: String = "",
    val cfu: Int? = null,
    val code: String? = null,
    val room: String? = null,
    val type: String? = null,
    val professor: String? = null,
    val bookingOpenDate: String? = null,
    val bookingCloseDate: String? = null,
    val bookedUsersCount: Int? = null,
    val availableSlots: Int? = null,
    val notes: String? = null,
)

data class ExamSession(
    val name: String,
    val date: String,
    val time: String = "",
    val room: String = "",
    val bookingOpenDate: String = "",
    val bookingCloseDate: String = "",
    val type: String = "",
    val professor: String = "",
    val bookedUsersCount: Int = 0,
    val availableSlots: Int = 0,
    val notes: String = "",
    val canBook: Boolean = true,
    val isBooked: Boolean = false,
    val id: String = "",
    val isBookingFuture: Boolean = false,
    val isBookingClosed: Boolean = false,
    val isSurveyPending: Boolean = false,
    val pendingSurveyCourseId: String? = null,
    val pendingSurveyTagList: String? = null,
    val pendingSurveyTitle: String? = null,
    val calendarUrl: String? = null,
)

// ============================================================================
// 5. Professor Didactics Sub-Contract
// ============================================================================

@Immutable
data class UniProfessorContract(
    val teachings: List<AcademicContentItem> = emptyList(),
    val examRounds: List<AcademicContentItem> = emptyList(),
    val theses: List<AcademicContentItem> = emptyList(),
    val reports: List<AcademicContentItem> = emptyList(),
    val unavailableSections: List<String> = emptyList(),
    val teachingCount: Int = 0,
    val openExamRoundsCount: Int = 0,
    val thesisCount: Int = 0,
    val reportCount: Int = 0,
    val nextExamLabel: String = "",
)

data class AcademicDetailField(
    val label: String,
    val value: String,
)

data class AcademicExamBookingEntry(
    val studentName: String,
    val matricola: String? = null,
    val grade: String? = null,
)

data class AcademicCommissionMember(
    val displayName: String,
    val role: String? = null,
)

data class AcademicContentItem(
    val id: String? = null,
    val title: String,
    val subtitle: String? = null,
    val detail: String? = null,
    val code: String? = null,
    val date: String? = null,
    val fields: List<AcademicDetailField> = emptyList(),
    val bookings: List<AcademicExamBookingEntry> = emptyList(),
    val commission: List<AcademicCommissionMember> = emptyList(),
) {
    fun itemKey(): String =
        listOf(id, code, date, title, subtitle, detail)
            .joinToString("|") { it.orEmpty() }
            .hashCode()
            .toString()
}

data class ThesisData(
    val candidateName: String,
    val thesisTitle: String? = null,
    val relatore: String? = null,
    val correlatore: String? = null,
    val matricola: String? = null,
    val cds: String? = null,
    val date: String? = null,
    val sede: String? = null,
    val voto: String? = null,
    val sessione: String? = null,
    val extraFields: List<Pair<String, String>> = emptyList(),
)

