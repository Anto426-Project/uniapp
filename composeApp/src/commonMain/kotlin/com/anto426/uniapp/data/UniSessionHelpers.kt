package com.anto426.uniapp.data

import com.anto426.uniapp.account.model.UniAccountSummary
import com.anto426.unisdk.errors.UniSdkErrorCode
import com.anto426.unisdk.errors.UniSdkException
import com.anto426.unisdk.errors.uniSdkErrorCode
import com.anto426.unisdk.model.LoginCareerOption
import com.anto426.unisdk.session.LibrarySession
import com.anto426.unisdk.session.UniCareerProfile
import com.anto426.unisdk.session.UniSession
import com.anto426.unisdk.session.UniUserProfile
import kotlinx.io.IOException

internal data class ActiveSessionContext(
    val account: UniAccountSummary,
    val profile: UniUserProfile,
    val session: UniSession?,
    val offlineFailureAtMillis: Long? = null,
    val lastOfflineError: UniSdkException? = null,
)

internal data class LibrarySessionContext(
    val accountId: String,
    val profileId: String?,
    val session: LibrarySession,
)

internal fun UniSdkException.rejectsPrimarySession(): Boolean =
    when (errorCode) {
        UniSdkErrorCode.SESSION_INVALID,
        UniSdkErrorCode.SESSION_EXPIRED_LOGIN_AGAIN,
        UniSdkErrorCode.PASSWORD_INVALID,
        UniSdkErrorCode.AUTH_INVALID_CREDENTIALS,
        UniSdkErrorCode.ACCOUNT_INVALID,
        -> true
        else -> false
    }

internal fun Throwable.isRecoverableOfflineResumeError(): Boolean {
    if (this is IOException) return true
    val code = uniSdkErrorCode() ?: return false
    return when (code) {
        UniSdkErrorCode.NETWORK_REQUEST_FAILED,
        UniSdkErrorCode.NETWORK_TIMEOUT,
        UniSdkErrorCode.NETWORK_HTTP_ERROR,
        UniSdkErrorCode.REMOTE_REQUEST_FAILED,
        UniSdkErrorCode.APP_BACKEND_UNAVAILABLE,
        UniSdkErrorCode.CINECA_UNAVAILABLE,
        UniSdkErrorCode.CINECA_REQUEST_FAILED,
        UniSdkErrorCode.SERVICE_UNAVAILABLE,
        UniSdkErrorCode.SESSION_NOT_AVAILABLE,
        UniSdkErrorCode.SYNC_ERROR,
        UniSdkErrorCode.FEATURE_LOAD_TIMEOUT,
        -> true
        else -> false
    }
}

internal fun Throwable.asOfflineSdkException(): UniSdkException =
    (this as? UniSdkException)
        ?: UniSdkException(uniSdkErrorCode() ?: UniSdkErrorCode.NETWORK_REQUEST_FAILED, this)

internal fun UniAccountSummary.toSdkUserProfile(): UniUserProfile =
    UniUserProfile(
        id = serverUserId,
        displayName = displayName,
        degreeName = degreeName,
        matricola = matricola,
        email = email,
        photoUrl = photoUrl,
        isGuest = isGuest,
        activeProfileId = activeProfileId,
        profiles = profiles.map { profile ->
            UniCareerProfile(
                profileId = profile.profileId,
                displayName = profile.displayName,
                degreeName = profile.degreeName,
                matricola = profile.matricola,
                matId = profile.matId,
                stuId = profile.stuId,
                anaId = profile.anaId,
                cdsId = profile.cdsId,
                dipId = profile.dipId,
                departmentName = profile.departmentName,
                teacherId = profile.teacherId,
                type = profile.type.toSdkCareerType(),
            )
        },
        activeProfileType = activeProfileType.toSdkCareerType(),
    )

internal fun UniUserProfile.matchesSelectedCareer(selected: LoginCareerOption?): Boolean =
    selected == null || activeProfileId == selected.profileId

internal fun UniUserProfile.withProfileCatalog(
    catalog: List<LoginCareerOption>,
    selected: LoginCareerOption?,
): UniUserProfile {
    if (catalog.isEmpty()) return this
    val profiles = catalog.map { option ->
        UniCareerProfile(
            profileId = option.profileId,
            displayName = option.displayName,
            degreeName = option.degreeName,
            matricola = option.matricola,
            matId = option.matId,
            stuId = option.stuId,
            anaId = option.anaId,
            cdsId = option.cdsId,
            dipId = option.dipId,
            departmentName = option.departmentName,
            teacherId = option.teacherId,
            type = option.type,
        )
    }
    val activeId = selected?.profileId ?: activeProfileId
    return copy(
        activeProfileId = activeId,
        profiles = profiles,
        activeProfileType = profiles.firstOrNull { it.profileId == activeId }?.type ?: activeProfileType,
    )
}
