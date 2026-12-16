package com.ranna.callingassistant.domain.model

enum class CallDirection {
    OUTGOING,
    INCOMING,
    UNKNOWN,
}

enum class LiveCallState {
    NEW,
    CONNECTING,
    DIALING,
    RINGING,
    ACTIVE,
    HOLDING,
    DISCONNECTING,
    DISCONNECTED,
    OTHER,
}

/** Localized-friendly classification of Telecom's DisconnectCause codes. */
enum class DisconnectKind {
    BUSY,
    REJECTED,
    MISSED,
    RESTRICTED,
    ANSWERED_ELSEWHERE,
    PULLED,
    CANCELED,
    LOCAL,
    REMOTE,
    ERROR,
    NOT_SUPPORTED,
    UNKNOWN,
    OTHER,
}

/** A snapshot of a call as reported by Telecom through Ranna's InCallService. */
data class LiveCall(
    val sequence: Long,
    val phoneNumber: String,
    val direction: CallDirection,
    val state: LiveCallState,
    val disconnectCause: String? = null,
    val disconnectCode: Int? = null,
    val disconnectKind: DisconnectKind? = null,
    val connectTimeMillis: Long = 0L,
)

data class CallSnapshot(
    val sequence: Long = 0L,
    /** Primary call shown on the call screen. */
    val call: LiveCall? = null,
    /** Every call currently tracked by Telecom (outgoing, incoming, held). */
    val calls: List<LiveCall> = emptyList(),
    val lastEnded: LiveCall? = null,
)

/** Actual call audio state reported by Telecom (not media volume). */
data class CallAudioState(
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
)
