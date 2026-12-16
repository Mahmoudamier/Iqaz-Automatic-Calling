package com.ranna.callingassistant.domain.model

enum class SessionPhase {
    IDLE,
    STARTING,
    DIALING,
    RINGING,
    WAITING,
    CALL_ACTIVE,
    PAUSED,
    COMPLETED,
    STOPPED,
    ERROR,
}

enum class PauseReason {
    USER,
    ANSWERED,
    UNANSWERED,
    FAILED,
    INCOMING_CALL,
    OTHER_CALL,
}

/** Per-contact calling status shown on the contact rows during and after a session. */
enum class ContactAttemptStatus {
    QUEUED,
    IN_PROGRESS,
    ANSWERED,
    NO_ANSWER,
    FAILED,
    CANCELLED,
}

enum class FinishKind {
    COMPLETED,
    STOPPED,
    INTERRUPTED,
}

/** Typed session errors so every message can be localized at display time. */
sealed interface SessionError {
    data object NoContacts : SessionError
    data class SetupIncomplete(
        val missingPhonePermissions: Boolean,
        val missingDialerRole: Boolean,
    ) : SessionError

    data object PhoneStateMissing : SessionError
    data object CallInProgress : SessionError
    data class ServiceStart(val detail: String?) : SessionError
    data object TelecomUnavailable : SessionError
    data object PermissionOrRoleMissing : SessionError
    data class PlaceCallFailed(val detail: String?) : SessionError
    data object CallDidNotStart : SessionError
    data class HangupFailed(val rings: Int) : SessionError
    data object HangupFailedFull : SessionError
    data class Unexpected(val detail: String?) : SessionError
}

/**
 * Typed session status. The engine emits language-neutral values and the UI,
 * notifications, and history render them in the currently selected language.
 */
sealed interface SessionStatus {
    data object Idle : SessionStatus
    data object Preparing : SessionStatus
    data object PlacingCall : SessionStatus
    data object Dialing : SessionStatus
    data class Ringing(
        val mode: CallingMode,
        val estimated: Boolean,
        val ringsDone: Int,
        val ringsTarget: Int,
        val elapsedSeconds: Int,
    ) : SessionStatus

    data object EndingUnanswered : SessionStatus
    data class CallActive(val paused: Boolean) : SessionStatus
    data object Pausing : SessionStatus
    data object Resuming : SessionStatus
    data object Stopping : SessionStatus
    data class NextCallIn(val seconds: Int) : SessionStatus
    data class Paused(val reason: PauseReason, val subjectName: String? = null) : SessionStatus
    data class Finished(
        val kind: FinishKind,
        val completed: Int,
        val total: Int,
        val answered: Int,
        val noAnswer: Int,
        val failed: Int,
        val cancelled: Int,
    ) : SessionStatus

    data class Failure(val error: SessionError, val detail: String? = null) : SessionStatus
}

data class SessionUiState(
    val phase: SessionPhase = SessionPhase.IDLE,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val pauseReason: PauseReason? = null,
    /** 1-based index of the contact currently being called (or next up while waiting). */
    val currentIndex: Int = 0,
    val total: Int = 0,
    val completedCount: Int = 0,
    val currentName: String? = null,
    val currentNumber: String? = null,
    val currentMode: CallingMode? = null,
    val status: SessionStatus = SessionStatus.Idle,
    val ringsDone: Int = 0,
    val ringsTarget: Int = 0,
    val waitSecondsRemaining: Int = 0,
    val answeredCount: Int = 0,
    val noAnswerCount: Int = 0,
    val failedCount: Int = 0,
    val cancelledCount: Int = 0,
    val isCallActive: Boolean = false,
    val callDurationSeconds: Int = 0,
    val sessionId: String? = null,
    /** Calling status of each queued contact, keyed by contact id. */
    val contactStatuses: Map<Long, ContactAttemptStatus> = emptyMap(),
) {
    val hasSummary: Boolean
        get() = total > 0 && phase in setOf(
            SessionPhase.COMPLETED,
            SessionPhase.STOPPED,
            SessionPhase.ERROR,
        )
}

/** One contact waiting in the calling queue, serialized into the service intent. */
data class QueueContact(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val mode: CallingMode = CallingMode.SHORT,
)
