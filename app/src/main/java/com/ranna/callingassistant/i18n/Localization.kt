package com.ranna.callingassistant.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.ContactAttemptStatus
import com.ranna.callingassistant.domain.model.DisconnectKind
import com.ranna.callingassistant.domain.model.FinishKind
import com.ranna.callingassistant.domain.model.HistoryCodes
import com.ranna.callingassistant.domain.model.PauseReason
import com.ranna.callingassistant.domain.model.SessionError
import com.ranna.callingassistant.domain.model.SessionStatus
import com.ranna.callingassistant.domain.model.SessionUiState
import com.ranna.callingassistant.system.DeviceStatus

val LocalStrings = staticCompositionLocalOf<AppStrings> { appStrings(AppLanguage.ENGLISH) }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

/**
 * Process-wide language mirror so non-Compose code (services, notifications,
 * ViewModel messages) can render text in the currently selected language.
 * Updated by RannaApplication, SettingsRepositoryImpl.setLanguage and the UI.
 */
object AppLocale {
    @Volatile
    var language: AppLanguage = AppLanguage.systemDefault()
        private set

    fun set(language: AppLanguage) {
        this.language = language
    }

    fun strings(): AppStrings = appStrings(language)
}

// ---------------------------------------------------------------------------
// Session status / errors
// ---------------------------------------------------------------------------

fun SessionStatus.localized(s: AppStrings): String = when (this) {
    SessionStatus.Idle -> ""
    SessionStatus.Preparing -> s.session.preparing
    SessionStatus.PlacingCall -> s.session.placingCall
    SessionStatus.Dialing -> s.session.dialing
    is SessionStatus.Ringing -> when {
        mode == CallingMode.FULL -> fmt(s.session.ringingFullElapsed, elapsedSeconds)
        estimated -> s.session.ringingEstimated
        else -> s.session.ringing
    }
    SessionStatus.EndingUnanswered -> s.session.endingUnanswered
    is SessionStatus.CallActive -> if (paused) s.session.callInProgressPaused else s.session.callInProgress
    SessionStatus.Pausing -> s.session.pausing
    SessionStatus.Resuming -> s.session.resuming
    SessionStatus.Stopping -> s.session.stopping
    is SessionStatus.NextCallIn -> fmt(s.session.nextCallIn, seconds)
    is SessionStatus.Paused -> when (reason) {
        PauseReason.USER -> s.session.pausedUser
        PauseReason.ANSWERED -> fmt(s.session.pausedAnswered, subjectName ?: s.common.genericContact)
        PauseReason.UNANSWERED -> fmt(s.session.pausedUnanswered, subjectName ?: s.common.genericContact)
        PauseReason.FAILED -> fmt(s.session.pausedFailed, subjectName ?: s.common.genericContact)
        PauseReason.INCOMING_CALL -> s.session.pausedIncoming
        PauseReason.OTHER_CALL -> s.session.pausedOtherCall
    }
    is SessionStatus.Finished -> finishedText(s)
    is SessionStatus.Failure -> failureText(s)
}

private fun SessionStatus.Finished.finishedText(s: AppStrings): String {
    if (kind == FinishKind.INTERRUPTED) return s.session.finishedInterrupted
    val counts = buildString {
        append(fmt(s.session.countAnswered, answered))
        append(" · ").append(fmt(s.session.countNoAnswer, noAnswer))
        if (failed > 0) append(" · ").append(fmt(s.session.countFailed, failed))
        if (cancelled > 0) append(" · ").append(fmt(s.session.countCancelled, cancelled))
    }
    if (completed == 0) {
        return if (answered + noAnswer + failed + cancelled == 0) {
            s.session.finishedBeforeAny
        } else {
            s.session.finishedBeforeAny + " · " + counts
        }
    }
    val head = when (kind) {
        FinishKind.COMPLETED -> fmt(s.session.finishedCompleted, completed, total)
        FinishKind.STOPPED -> fmt(s.session.finishedStopped, completed, total)
        FinishKind.INTERRUPTED -> s.session.finishedInterrupted
    }
    return "$head · $counts"
}

private fun SessionStatus.Failure.failureText(s: AppStrings): String {
    val base = when (val e = error) {
        SessionError.NoContacts -> s.session.errorNoContacts
        is SessionError.SetupIncomplete -> when {
            e.missingPhonePermissions && e.missingDialerRole -> s.session.errorSetupPhoneAndDialer
            e.missingPhonePermissions -> s.session.errorSetupPhone
            else -> s.session.errorSetupDialer
        }
        SessionError.PhoneStateMissing -> s.session.errorPhoneStateMissing
        SessionError.CallInProgress -> s.session.errorCallInProgress
        is SessionError.ServiceStart -> s.session.errorServiceStart
        SessionError.TelecomUnavailable -> s.session.errorTelecomUnavailable
        SessionError.PermissionOrRoleMissing -> s.session.errorPermissionOrRole
        is SessionError.PlaceCallFailed -> s.session.errorPlaceCall
        SessionError.CallDidNotStart -> s.session.errorCallDidNotStart
        is SessionError.HangupFailed -> fmt(s.session.errorHangup, e.rings)
        SessionError.HangupFailedFull -> s.session.errorHangupFull
        is SessionError.Unexpected -> s.session.errorUnexpected
    }
    val extra = detail?.takeIf { it.isNotBlank() }
    return if (extra != null) base + fmt(s.session.detailSuffix, extra) else base
}

fun SessionUiState.localizedStatus(s: AppStrings): String = status.localized(s)

// ---------------------------------------------------------------------------
// Domain labels
// ---------------------------------------------------------------------------

fun CallOutcome.localized(s: AppStrings): String = when (this) {
    CallOutcome.ANSWERED -> s.history.outcomeAnswered
    CallOutcome.NO_ANSWER -> s.history.outcomeNoAnswer
    CallOutcome.FAILED -> s.history.outcomeFailed
    CallOutcome.CANCELLED -> s.history.outcomeCancelled
}

fun CallingMode.localized(s: AppStrings): String = when (this) {
    CallingMode.SHORT -> s.history.modeShort
    CallingMode.FULL -> s.history.modeFull
}

fun ContactAttemptStatus.localized(s: AppStrings): String = when (this) {
    ContactAttemptStatus.QUEUED -> s.contacts.statusQueued
    ContactAttemptStatus.IN_PROGRESS -> s.contacts.statusInProgress
    ContactAttemptStatus.ANSWERED -> s.contacts.statusAnswered
    ContactAttemptStatus.NO_ANSWER -> s.contacts.statusNoAnswer
    ContactAttemptStatus.FAILED -> s.contacts.statusFailed
    ContactAttemptStatus.CANCELLED -> s.contacts.statusCancelled
}

fun DisconnectKind.localized(s: AppStrings): String = when (this) {
    DisconnectKind.BUSY -> s.history.rBusy
    DisconnectKind.REJECTED -> s.history.rDeclined
    DisconnectKind.MISSED -> s.history.rMissed
    DisconnectKind.RESTRICTED -> s.history.rRestricted
    DisconnectKind.ANSWERED_ELSEWHERE -> s.history.rAnsweredElsewhere
    DisconnectKind.PULLED -> s.history.rPulled
    DisconnectKind.CANCELED -> s.history.rCanceled
    DisconnectKind.LOCAL -> s.history.rLocalEnded
    DisconnectKind.REMOTE -> s.history.rRemoteEnded
    DisconnectKind.ERROR -> s.history.rError
    DisconnectKind.NOT_SUPPORTED -> s.history.rNotSupported
    DisconnectKind.UNKNOWN -> s.history.rUnknown
    DisconnectKind.OTHER -> s.history.rOther
}

// ---------------------------------------------------------------------------
// Device status labels
// ---------------------------------------------------------------------------

fun DeviceStatus.missingCoreLabels(s: AppStrings): List<String> = buildList {
    if (!hasPhonePermissions) add(s.setup.missingPhonePermissions)
    if (!isDefaultDialer) add(s.setup.missingDialer)
}

fun DeviceStatus.missingRecommendedLabels(s: AppStrings): List<String> = buildList {
    if (!hasNotifications) add(s.setup.missingNotifications)
    if (!isIgnoringBatteryOptimizations) add(s.setup.missingBattery)
}

// ---------------------------------------------------------------------------
// History text: stable codes + legacy v1 English strings
// ---------------------------------------------------------------------------

private val legacyEstimatedRings = Regex("^No answer after (\\d+) estimated rings$")
private val legacyRings = Regex("^No answer after (\\d+) rings$")

fun localizeHistoryText(raw: String?, s: AppStrings): String? {
    if (raw.isNullOrBlank()) return null
    val code = raw.trim()
    if (code == HistoryCodes.NO_ANSWER_SHORT_PREFIX || code.startsWith("${HistoryCodes.NO_ANSWER_SHORT_PREFIX}:")) {
        val parts = code.split(":")
        val rings = parts.getOrNull(1)?.toIntOrNull() ?: 3
        val estimated = parts.getOrNull(2) == "1"
        return if (estimated) {
            fmt(s.history.rNoAnswerShort, rings)
        } else {
            fmt(s.history.rNoAnswerShortActual, rings)
        }
    }
    if (code == HistoryCodes.FAILED_HANGUP || code.startsWith("${HistoryCodes.FAILED_HANGUP}:")) {
        val rings = code.substringAfter(":", "").toIntOrNull() ?: 3
        return fmt(s.history.rFailedHangup, rings)
    }
    return when (code) {
        HistoryCodes.ENDED_BY_STOP -> s.history.rEndedByStopNote
        HistoryCodes.WILL_RETRY -> s.history.rWillRetryNote
        HistoryCodes.STOPPED_BEFORE_ANSWER -> s.history.rStoppedBeforeAnswer
        HistoryCodes.PAUSED_BEFORE_ANSWER -> s.history.rPausedBeforeAnswer
        HistoryCodes.ENDED_FROM_CALL_SCREEN -> s.history.rEndedFromCallScreen
        HistoryCodes.NO_ANSWER_FULL -> s.history.rNoAnswerFull
        HistoryCodes.FULL_SAFETY_TIMEOUT -> s.history.rFullSafety
        HistoryCodes.BUSY -> s.history.rBusy
        HistoryCodes.DECLINED -> s.history.rDeclined
        HistoryCodes.MISSED -> s.history.rMissed
        HistoryCodes.RESTRICTED -> s.history.rRestricted
        HistoryCodes.ANSWERED_ELSEWHERE -> s.history.rAnsweredElsewhere
        HistoryCodes.CALL_PULLED -> s.history.rPulled
        HistoryCodes.CALL_CANCELED -> s.history.rCanceled
        HistoryCodes.ENDED_LOCALLY -> s.history.rLocalEnded
        HistoryCodes.ENDED_REMOTELY -> s.history.rRemoteEnded
        HistoryCodes.CALL_ERROR -> s.history.rError
        HistoryCodes.CALL_NOT_SUPPORTED -> s.history.rNotSupported
        HistoryCodes.CALL_UNKNOWN -> s.history.rUnknown
        HistoryCodes.CALL_OTHER -> s.history.rOther
        HistoryCodes.FAILED_PERMISSION -> s.history.rFailedPermission
        HistoryCodes.FAILED_TELECOM_UNAVAILABLE -> s.history.rFailedTelecomUnavailable
        HistoryCodes.FAILED_PLACE_CALL -> s.history.rFailedPlaceCall
        HistoryCodes.FAILED_CALL_DID_NOT_START -> s.history.rFailedCallDidNotStart
        HistoryCodes.FAILED_HANGUP_FULL -> s.history.rFailedHangupFull
        else -> legacyEnglishReason(code, s) ?: code
    }
}

private fun legacyEnglishReason(code: String, s: AppStrings): String? {
    legacyEstimatedRings.matchEntire(code)?.let { match ->
        val rings = match.groupValues[1].toIntOrNull() ?: return null
        return fmt(s.history.rNoAnswerShort, rings)
    }
    legacyRings.matchEntire(code)?.let { match ->
        val rings = match.groupValues[1].toIntOrNull() ?: return null
        return fmt(s.history.rNoAnswerShortActual, rings)
    }
    return when (code) {
        "Call answered" -> s.history.rCallAnsweredLegacy
        "Call ended before answer" -> s.history.rCallEndedLegacy
        "Line busy" -> s.history.rBusy
        "Call declined" -> s.history.rDeclined
        "Missed call" -> s.history.rMissed
        "Call restricted" -> s.history.rRestricted
        "Call error" -> s.history.rError
        "Calling not supported" -> s.history.rNotSupported
        "Answered elsewhere" -> s.history.rAnsweredElsewhere
        "Call moved to another device" -> s.history.rPulled
        "Call cancelled" -> s.history.rCanceled
        "Ended on this phone" -> s.history.rLocalEnded
        "Ended by the other side" -> s.history.rRemoteEnded
        "Call ended" -> s.history.rUnknown
        "Stopped by user before answer" -> s.history.rStoppedBeforeAnswer
        "Paused by user before answer" -> s.history.rPausedBeforeAnswer
        "Ended from the call screen" -> s.history.rEndedFromCallScreen
        "Ended by pressing Stop" -> s.history.rEndedByStopNote
        "Will retry when resumed" -> s.history.rWillRetryNote
        else -> null
    }
}
