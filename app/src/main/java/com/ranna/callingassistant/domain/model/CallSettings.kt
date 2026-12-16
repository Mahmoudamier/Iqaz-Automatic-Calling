package com.ranna.callingassistant.domain.model

/**
 * User-configurable calling rhythm and automation.
 *
 * [rings] applies only to contacts in the Short Ringing group (3 or 4 rings) and
 * is multiplied by [ringCycleSeconds] to estimate how long the phone should ring.
 * Android does not expose a remote ring counter, so the estimate is anchored to
 * Telecom's RINGING state (or a dialing grace period fallback).
 *
 * Contacts in the Full Ringing group ignore [rings]: their calls ring until the
 * contact answers, declines, or the network ends the call.
 */
data class CallSettings(
    val rings: Int = DEFAULT_RINGS,
    val delaySeconds: Int = DEFAULT_DELAY_SECONDS,
    val ringCycleSeconds: Int = DEFAULT_RING_CYCLE_SECONDS,
    val skipUnansweredOrFailed: Boolean = true,
    val autoContinueAfterAnswer: Boolean = false,
    val autoSpeakerphone: Boolean = true,
) {
    val estimatedRingSeconds: Int
        get() = rings * ringCycleSeconds

    companion object {
        const val DEFAULT_RINGS = 3
        const val DEFAULT_DELAY_SECONDS = 5
        const val DEFAULT_RING_CYCLE_SECONDS = 4

        /** Short Ringing mode supports 3 or 4 rings. */
        const val MIN_RINGS = 3
        const val MAX_RINGS = 4
        val SHORT_RING_OPTIONS = listOf(3, 4)

        const val MIN_DELAY_SECONDS = 1
        const val MAX_DELAY_SECONDS = 60
        const val MIN_RING_CYCLE_SECONDS = 2
        const val MAX_RING_CYCLE_SECONDS = 8

        fun sanitize(
            rings: Int = DEFAULT_RINGS,
            delaySeconds: Int = DEFAULT_DELAY_SECONDS,
            ringCycleSeconds: Int = DEFAULT_RING_CYCLE_SECONDS,
            skipUnansweredOrFailed: Boolean = true,
            autoContinueAfterAnswer: Boolean = false,
            autoSpeakerphone: Boolean = true,
        ): CallSettings = CallSettings(
            rings = rings.coerceIn(MIN_RINGS, MAX_RINGS),
            delaySeconds = delaySeconds.coerceIn(MIN_DELAY_SECONDS, MAX_DELAY_SECONDS),
            ringCycleSeconds = ringCycleSeconds.coerceIn(
                MIN_RING_CYCLE_SECONDS,
                MAX_RING_CYCLE_SECONDS,
            ),
            skipUnansweredOrFailed = skipUnansweredOrFailed,
            autoContinueAfterAnswer = autoContinueAfterAnswer,
            autoSpeakerphone = autoSpeakerphone,
        )
    }
}
