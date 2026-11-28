package com.anto426.uniapp.navigation.model

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
enum class GradesDetailSection {
    EVOLUTION,
    DISTRIBUTION,
    CREDITS,
}

/**
 * Complete set of navigation keys owned by UniApp.
 *
 * Detail routes carry stable identifiers plus only the display labels needed by navigation chrome.
 * Screen models and authenticated data are resolved by the destination from the appropriate data
 * source instead of being serialized in navigation.
 */
@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Bootstrap : AppRoute

    @Serializable
    data object Login : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Services : AppRoute

    @Serializable
    data object Didactics : AppRoute

    @Serializable
    data object Teachings : AppRoute

    @Serializable
    data object Theses : AppRoute

    @Serializable
    data object Reports : AppRoute

    @Serializable
    data class TeachingDetail(val itemKey: String, val title: String) : AppRoute

    @Serializable
    data class ProfessorExamDetail(val itemKey: String, val title: String) : AppRoute

    @Serializable
    data class ThesisDetail(val itemKey: String, val title: String) : AppRoute

    @Serializable
    data class ReportDetail(val itemKey: String, val title: String) : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object PushNotifications : AppRoute

    @Serializable
    data object BiometricPinSetup : AppRoute

    @Serializable
    data object Info : AppRoute

    @Serializable
    data object Theme : AppRoute

    @Serializable
    data object Colors : AppRoute

    @Serializable
    data object Taxes : AppRoute

    @Serializable
    data class TaxDetail(
        val invoiceId: String,
        val title: String = "",
    ) : AppRoute

    @Serializable
    data object Documents : AppRoute

    @Serializable
    data class DocumentViewer(
        val url: String,
        val title: String = "",
    ) : AppRoute

    @Serializable
    data object Grades : AppRoute

    @Serializable
    data class GradesDetail(
        val section: GradesDetailSection,
        val projected: Boolean = false,
    ) : AppRoute

    @Serializable
    data object Contacts : AppRoute

    @Serializable
    data class ContactDetail(val contactId: String) : AppRoute

    @Serializable
    data object Transport : AppRoute

    @Serializable
    data object TransportSubscriptions : AppRoute

    @Serializable
    data object TransportNotices : AppRoute

    @Serializable
    data object TransportBooking : AppRoute

    @Serializable
    data class ReservationDetail(
        val reservationId: String,
        val title: String = "",
    ) : AppRoute

    @Serializable
    data class Library(val initialTab: Int = 0) : AppRoute

    @Serializable
    data class LibraryBookDetail(
        val bookId: String,
        val title: String = "",
    ) : AppRoute

    @Serializable
    data object LibraryBooking : AppRoute

    @Serializable
    data class Transcripts(val initialTab: Int = 0) : AppRoute

    @Serializable
    data class Exams(val initialTab: Int = 0) : AppRoute

    @Serializable
    data class CourseDetail(val courseId: String) : AppRoute

    @Serializable
    data object Questionnaires : AppRoute

    @Serializable
    data class Questionnaire(
        val courseId: String,
        val tagList: String,
        val title: String,
    ) : AppRoute

    @Serializable
    data object Badge : AppRoute

    @Serializable
    data object Attendance : AppRoute

    @Serializable
    data object AboutUniApp : AppRoute

    @Serializable
    data object Privacy : AppRoute

    @Serializable
    data object Terms : AppRoute

    @Serializable
    data object Cookies : AppRoute

    @Serializable
    data object Updates : AppRoute

    @Serializable
    data object Changelog : AppRoute

    @Serializable
    data object News : AppRoute

    @Serializable
    data class NewsDetail(
        val newsKey: String,
        val accountId: String,
        val profileId: String?,
    ) : AppRoute

    @Serializable
    data object Devices : AppRoute

    @Serializable
    data object Language : AppRoute

    @Serializable
    data object Author : AppRoute
}
