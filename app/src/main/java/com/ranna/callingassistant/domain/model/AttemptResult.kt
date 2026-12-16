package com.ranna.callingassistant.domain.model

/** Result of a single call attempt, consumed by the session engine. */
sealed interface AttemptResult {
    val endedAt: Long

    data class Answered(
        val talkSeconds: Int,
        val ringSeconds: Int,
        val endedByStop: Boolean = false,
        override val endedAt: Long,
    ) : AttemptResult

    data class NoAnswer(
        /** One of [HistoryCodes]; localized at display time. */
        val reasonCode: String,
        val ringSeconds: Int,
        override val endedAt: Long,
    ) : AttemptResult

    data class Failed(
        /** One of [HistoryCodes]; localized at display time. */
        val reasonCode: String,
        val detail: String? = null,
        override val endedAt: Long = System.currentTimeMillis(),
        val fatal: Boolean = false,
    ) : AttemptResult

    data class Cancelled(
        /** One of [HistoryCodes]; localized at display time. */
        val reasonCode: String,
        val dueToPause: Boolean,
        val dueToStop: Boolean,
        val ringSeconds: Int,
        override val endedAt: Long,
    ) : AttemptResult
}
