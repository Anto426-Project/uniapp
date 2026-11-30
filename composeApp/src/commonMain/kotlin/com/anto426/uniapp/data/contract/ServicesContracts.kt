package com.anto426.uniapp.data.contract

import androidx.compose.runtime.Immutable
import com.anto426.liquidmonet.components.cards.statuscard.LiquidStatusType
// ============================================================================
// 6. Taxes Sub-Contract
// ============================================================================

@Immutable
data class UniTaxesContract(
    val dueAmountLabel: String = "â‚¬ 0.00",
    val rawDueAmount: String = "0",
    val paidTotalLabel: String = "â‚¬ 0.00",
    val paidProgress: Float = 0f,
    val nextDueDate: String? = null,
    val nextUnpaidInstallmentLabel: String = "",
    val allPayments: List<TaxPaymentData> = emptyList(),
    val pendingPayments: List<TaxPaymentData> = emptyList(),
    val paidPayments: List<TaxPaymentData> = emptyList(),
)

data class TaxPaymentData(
    val title: String,
    val date: String,
    val amount: String,
    val isPaid: Boolean,
    val iuv: String,
    val invoiceId: String = "",
    val academicYear: Int? = null,
    val debitDate: String? = null,
    val paymentDate: String? = null,
)

// ============================================================================
// 7. Surveys & Attendance Sub-Contracts
// ============================================================================

@Immutable
data class UniSurveysContract(
    val all: List<QuestionnaireData> = emptyList(),
    val pending: List<QuestionnaireData> = emptyList(),
    val completed: List<QuestionnaireData> = emptyList(),
    val unavailable: List<QuestionnaireData> = emptyList(),
    val pendingCount: Int = 0,
    val totalCount: Int = 0,
    val completedProgress: Float = 0f,
)

enum class QuestionnaireStatus { PENDING, COMPLETED, UNAVAILABLE }

data class QuestionnaireData(
    val course: String,
    val prof: String,
    val code: String,
    val status: QuestionnaireStatus,
    val courseId: String = "",
    val tagList: String = "",
)

data class QuestionnaireAnswerOption(
    val answerId: String,
    val answerText: String,
    val freeText: Boolean = false,
)

data class QuestionnaireQuestion(
    val questionId: String,
    val questionText: String,
    val answers: List<QuestionnaireAnswerOption> = emptyList(),
    val required: Boolean = true,
    val multipleChoice: Boolean = false,
    val freeTextEnabled: Boolean = false,
    val pageId: String = "",
)

data class QuestionnairePage(
    val pageId: String,
    val questions: List<QuestionnaireQuestion> = emptyList(),
)

data class QuestionnaireForm(
    val userCompId: String? = null,
    val questCompId: String? = null,
    val pages: List<QuestionnairePage> = emptyList(),
)

@Immutable
data class UniAttendanceContract(
    val courses: List<AttendanceData> = emptyList(),
    val totalCoursesCount: Int = 0,
    val totalAttendedLectures: Int = 0,
    val averageAttendancePercent: Int = 0,
)

data class SingleAttendanceEntry(
    val id: String = "",
    val date: String = "",
    val time: String = "",
    val room: String = "",
    val teacher: String = "",
    val hours: Double? = null,
    val status: String = "",
)

data class AttendanceData(
    val course: String,
    val percentage: String,
    val count: String,
    val attendedHours: Double = 0.0,
    val totalHours: Double? = null,
    val records: List<SingleAttendanceEntry> = emptyList(),
)


// ============================================================================
// 10. Connected Devices Sub-Contract
// ============================================================================

enum class DeviceType { PHONE, PC, TABLET }

data class DeviceInfo(
    val name: String,
    val location: String,
    val lastSeen: String,
    val appVersion: String? = null,
    val type: DeviceType,
    val isCurrent: Boolean,
    val id: String = "",
    val revocationToken: String? = null,
)

// ============================================================================
// 11. Campus (News & Contacts) Sub-Contract
// ============================================================================

@Immutable
data class NewsItem(
    val title: String,
    val description: String,
    val fullContent: String,
    val type: LiquidStatusType = LiquidStatusType.Info,
    val category: String = "",
    val publishedAt: String = "",
    val key: String = "",
    val sourceUrl: String? = null,
)

data class NewsFeed(
    val items: List<NewsItem> = emptyList(),
    val byCategory: Map<String, List<NewsItem>> = emptyMap(),
)

enum class ContactCategory {
    TEACHERS,
    SECRETARIAT,
    SERVICES,
}

data class ContactData(
    val name: String,
    val role: String,
    val initials: String,
    val email: String = "",
    val phone: String = "",
    val category: ContactCategory = ContactCategory.TEACHERS,
    val department: String = "",
    val office: String = "",
    val officeHours: String = "",
    val city: String = "",
    val id: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val phones: List<String> = emptyList(),
    val address: String = "",
    val building: String = "",
) {
    val phoneNumbers: List<String>
        get() = (phones + phone).map(String::trim).filter(String::isNotBlank).distinct()

    val hasData: Boolean
        get() = email.isNotBlank() || phoneNumbers.isNotEmpty()

    val detailKey: String
        get() = listOf(id, name, email, department, address, building, city, office, *phoneNumbers.toTypedArray())
            .joinToString(separator = "|", prefix = "contact:") { "${it.length}:$it" }
}

/** Only complete, unambiguous numbers can become a call action. */
internal fun String.contactDialUri(): String? {
    val value = trim()
    if (value.count(Char::isDigit) < 7 || " / " in value) return null
    if (!Regex("^\\+?[0-9() ./-]+$").matches(value)) return null
    val normalized = value.filter(Char::isDigit)
    return "tel:${if (value.startsWith('+')) "+" else ""}$normalized"
}
