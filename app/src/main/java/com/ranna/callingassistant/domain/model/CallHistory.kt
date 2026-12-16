package com.ranna.callingassistant.domain.model

enum class CallOutcome {
    ANSWERED,
    NO_ANSWER,
    FAILED,
    CANCELLED,
}

/**
 * Stable, language-neutral codes stored in the history table.
 * The UI translates them through the current [AppStrings], so history written in
 * English can be shown in Arabic and vice versa.
 */
object HistoryCodes {
    // Notes
    const val ENDED_BY_STOP = "ended_by_stop"
    const val WILL_RETRY = "will_retry"

    // Cancelled reasons
    const val STOPPED_BEFORE_ANSWER = "stopped_before_answer"
    const val PAUSED_BEFORE_ANSWER = "paused_before_answer"
    const val ENDED_FROM_CALL_SCREEN = "ended_from_call_screen"

    // No-answer reasons
    const val NO_ANSWER_SHORT_PREFIX = "no_answer_short" // "no_answer_short:{rings}:{estimated 0|1}"
    const val NO_ANSWER_FULL = "no_answer_full"
    const val FULL_SAFETY_TIMEOUT = "full_safety_timeout"

    // Disconnect-derived reasons
    const val BUSY = "busy"
    const val DECLINED = "declined"
    const val MISSED = "missed"
    const val RESTRICTED = "restricted"
    const val ANSWERED_ELSEWHERE = "answered_elsewhere"
    const val CALL_PULLED = "call_pulled"
    const val CALL_CANCELED = "call_canceled"
    const val ENDED_LOCALLY = "ended_locally"
    const val ENDED_REMOTELY = "ended_remotely"
    const val CALL_ERROR = "call_error"
    const val CALL_NOT_SUPPORTED = "call_not_supported"
    const val CALL_UNKNOWN = "call_unknown"
    const val CALL_OTHER = "call_other"

    // Pre-call failures
    const val FAILED_PERMISSION = "failed_permission"
    const val FAILED_TELECOM_UNAVAILABLE = "failed_telecom_unavailable"
    const val FAILED_PLACE_CALL = "failed_place_call"
    const val FAILED_CALL_DID_NOT_START = "failed_call_did_not_start"
    const val FAILED_HANGUP = "failed_hangup" // "failed_hangup:{rings}"
    const val FAILED_HANGUP_FULL = "failed_hangup_full"
}

data class CallHistoryEntry(
    val id: Long,
    val sessionId: String,
    val contactName: String,
    val phoneNumber: String,
    val startedAt: Long,
    val endedAt: Long,
    val outcome: CallOutcome,
    val talkDurationSeconds: Int,
    val ringDurationSeconds: Int,
    val reason: String?,
    val note: String?,
    val mode: CallingMode = CallingMode.SHORT,
)
