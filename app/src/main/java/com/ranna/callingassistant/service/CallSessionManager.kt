package com.ranna.callingassistant.service

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.OutcomeReceiver
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallAudioState as TelecomAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.DisconnectCause
import android.telecom.VideoProfile
import androidx.annotation.RequiresApi
import com.ranna.callingassistant.domain.model.CallAudioState as CallAudioInfo
import com.ranna.callingassistant.domain.model.CallDirection
import com.ranna.callingassistant.domain.model.CallSnapshot
import com.ranna.callingassistant.domain.model.DisconnectKind
import com.ranna.callingassistant.domain.model.LiveCall
import com.ranna.callingassistant.domain.model.LiveCallState
import com.ranna.callingassistant.domain.model.SessionUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single in-process bridge between Telecom's InCallService, the foreground
 * calling engine, and the Compose UI. All mutation happens on the main thread.
 *
 * Speakerphone routing uses the real call-audio APIs:
 *  - Android 14+ (API 34): CallEndpoint + InCallService.requestCallEndpointChange.
 *  - Android 10–13 (API 29–33): InCallService.setAudioRoute on CallAudioState routes,
 *    the only public call-audio routing API on those releases.
 * Media volume is never touched.
 */
class CallSessionManager {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _snapshot = MutableStateFlow(CallSnapshot())
    val snapshot: StateFlow<CallSnapshot> = _snapshot.asStateFlow()

    private val _audioState = MutableStateFlow(CallAudioInfo())
    val audioState: StateFlow<CallAudioInfo> = _audioState.asStateFlow()

    private val _sessionState = MutableStateFlow(SessionUiState())
    val sessionState: StateFlow<SessionUiState> = _sessionState.asStateFlow()

    private var inCallService: RannaInCallService? = null
    private var availableEndpoints: List<CallEndpoint> = emptyList()
    private var currentEndpoint: CallEndpoint? = null
    private var lastNonSpeakerEndpoint: CallEndpoint? = null

    @Suppress("DEPRECATION")
    private var lastNonSpeakerLegacyRoute: Int = TelecomAudioState.ROUTE_EARPIECE

    // Automatic speakerphone state for the next/current outgoing call.
    private var autoSpeakerRequested = false
    private var autoSpeakerSequence: Long? = null
    private var autoSpeakerRoutedForSequence: Long? = null
    private var autoSpeakerFallbackUsed = false
    private var userOverrodeSpeaker = false

    private val tracked = LinkedHashMap<Call, TrackedCall>()
    private var primaryCall: Call? = null
    private var nextSequence = 0L
    private var lastEnded: LiveCall? = null

    private data class TrackedCall(
        val sequence: Long,
        val call: Call,
        val callback: Call.Callback,
        var live: LiveCall,
        val createdAtElapsed: Long,
    )

    fun updateSessionState(transform: (SessionUiState) -> SessionUiState) = onMain {
        _sessionState.value = transform(_sessionState.value)
    }

    fun resetSessionState(state: SessionUiState = SessionUiState()) = onMain {
        _sessionState.value = state
    }

    // ---------------------------------------------------------------------
    // InCallService lifecycle
    // ---------------------------------------------------------------------

    @Suppress("DEPRECATION")
    fun attachInCallService(service: RannaInCallService) = onMain {
        inCallService = service
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { service.currentCallEndpoint }.getOrNull()?.let { onEndpointChanged(it) }
        } else {
            updateAudioStateLegacy(service.callAudioState)
        }
        service.calls.orEmpty().forEach { handleCallAdded(it) }
    }

    fun detachInCallService(service: RannaInCallService) = onMain {
        if (inCallService !== service) return@onMain
        inCallService = null
        val remaining = tracked.values.toList()
        remaining.forEach { trackedCall ->
            finalizeRemoved(
                trackedCall,
                trackedCall.live.copy(
                    state = LiveCallState.DISCONNECTED,
                    disconnectCause = trackedCall.live.disconnectCause ?: "Call service disconnected",
                    disconnectKind = trackedCall.live.disconnectKind ?: DisconnectKind.UNKNOWN,
                    disconnectCode = trackedCall.live.disconnectCode ?: DisconnectCause.UNKNOWN,
                ),
            )
        }
    }

    fun onInCallAdded(call: Call) = handleCallAdded(call)

    fun onInCallRemoved(call: Call) = handleCallRemoved(call)

    // ---------------------------------------------------------------------
    // Call tracking
    // ---------------------------------------------------------------------

    private fun handleCallAdded(call: Call) = onMain {
        if (tracked.containsKey(call)) return@onMain
        val sequence = ++nextSequence
        val live = buildLiveCall(sequence, call)
        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                handleCallChanged(call, state)
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                handleCallChanged(call, null)
            }

            override fun onCallDestroyed(call: Call) {
                handleCallRemoved(call)
            }
        }
        call.registerCallback(callback, mainHandler)
        val trackedCall = TrackedCall(
            sequence = sequence,
            call = call,
            callback = callback,
            live = live,
            createdAtElapsed = SystemClock.elapsedRealtime(),
        )
        tracked[call] = trackedCall

        val currentPrimary = primaryCall?.let { tracked[it] }
        primaryCall = when {
            currentPrimary == null -> call
            currentPrimary.live.state == LiveCallState.DISCONNECTED -> call
            // A new incoming call takes over the call screen so it can be answered or declined.
            live.direction == CallDirection.INCOMING && live.state == LiveCallState.RINGING -> call
            live.direction == CallDirection.OUTGOING &&
                currentPrimary.live.state != LiveCallState.ACTIVE -> call
            else -> primaryCall
        }

        // Bind the automatic speakerphone request to the outgoing call we just placed.
        if (live.direction == CallDirection.OUTGOING && autoSpeakerRequested && autoSpeakerSequence == null) {
            autoSpeakerSequence = sequence
            autoSpeakerRoutedForSequence = null
            autoSpeakerFallbackUsed = false
            userOverrodeSpeaker = false
            autoSpeakerRequested = false
        }

        publishSnapshot()
        applyAutoSpeakerIfNeeded()
    }

    private fun handleCallChanged(call: Call, stateOverride: Int? = null) = onMain {
        val trackedCall = tracked[call] ?: return@onMain
        val updated = buildLiveCall(trackedCall.sequence, call, stateOverride)
        if (updated == trackedCall.live) return@onMain
        trackedCall.live = updated
        if (updated.state == LiveCallState.DISCONNECTED) {
            finalizeRemoved(trackedCall, updated)
        } else {
            publishSnapshot()
            applyAutoSpeakerIfNeeded()
        }
    }

    private fun handleCallRemoved(call: Call) = onMain {
        val trackedCall = tracked[call] ?: return@onMain
        val finalState = trackedCall.live.copy(
            state = LiveCallState.DISCONNECTED,
            disconnectCause = trackedCall.live.disconnectCause ?: "Call ended",
            disconnectKind = trackedCall.live.disconnectKind ?: DisconnectKind.UNKNOWN,
            disconnectCode = trackedCall.live.disconnectCode ?: DisconnectCause.UNKNOWN,
        )
        finalizeRemoved(trackedCall, finalState)
    }

    private fun finalizeRemoved(trackedCall: TrackedCall, finalState: LiveCall) {
        tracked.remove(trackedCall.call)
        runCatching { trackedCall.call.unregisterCallback(trackedCall.callback) }
        lastEnded = finalState
        if (primaryCall == trackedCall.call) {
            primaryCall = tracked.values.firstOrNull()?.call
        }
        if (trackedCall.sequence == autoSpeakerSequence) {
            autoSpeakerSequence = null
            autoSpeakerRoutedForSequence = null
            autoSpeakerFallbackUsed = false
            userOverrodeSpeaker = false
        }
        if (tracked.isEmpty()) {
            availableEndpoints = emptyList()
            currentEndpoint = null
            lastNonSpeakerEndpoint = null
            _audioState.value = CallAudioInfo()
        }
        publishSnapshot()
    }

    private fun publishSnapshot() {
        val activePrimary = primaryCall?.let { tracked[it] }?.live
        if (activePrimary == null) primaryCall = tracked.values.firstOrNull()?.call
        _snapshot.value = CallSnapshot(
            sequence = nextSequence,
            call = primaryCall?.let { tracked[it]?.live },
            calls = tracked.values.map { it.live },
            lastEnded = lastEnded,
        )
    }

    private fun buildLiveCall(sequence: Long, call: Call, stateOverride: Int? = null): LiveCall {
        val details = runCatching { call.details }.getOrNull()
        val rawState = stateOverride ?: run {
            val detected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Call.Details#getState is available from API 31.
                runCatching { details?.state }.getOrNull()
            } else {
                // Call#getState is deprecated from API 31, but is the only public
                // state accessor on Android 10-11 (API 29-30).
                @Suppress("DEPRECATION")
                val legacy = runCatching { call.state }.getOrNull()
                legacy
            }
            detected ?: Call.STATE_DISCONNECTED
        }
        val cause = runCatching { details?.disconnectCause }.getOrNull()
        val direction = when (runCatching { details?.callDirection }.getOrNull()) {
            Call.Details.DIRECTION_OUTGOING -> CallDirection.OUTGOING
            Call.Details.DIRECTION_INCOMING -> CallDirection.INCOMING
            else -> CallDirection.UNKNOWN
        }
        return LiveCall(
            sequence = sequence,
            phoneNumber = runCatching { details?.handle?.schemeSpecificPart }.getOrNull().orEmpty(),
            direction = direction,
            state = mapState(rawState),
            disconnectCause = describeDisconnect(cause),
            disconnectCode = cause?.code,
            disconnectKind = classifyDisconnect(cause?.code),
            connectTimeMillis = runCatching { details?.connectTimeMillis }.getOrNull() ?: 0L,
        )
    }

    private fun mapState(state: Int): LiveCallState = when (state) {
        Call.STATE_NEW -> LiveCallState.NEW
        Call.STATE_CONNECTING -> LiveCallState.CONNECTING
        Call.STATE_DIALING -> LiveCallState.DIALING
        Call.STATE_RINGING -> LiveCallState.RINGING
        Call.STATE_SIMULATED_RINGING -> LiveCallState.RINGING
        Call.STATE_ACTIVE -> LiveCallState.ACTIVE
        Call.STATE_HOLDING -> LiveCallState.HOLDING
        Call.STATE_DISCONNECTING -> LiveCallState.DISCONNECTING
        Call.STATE_DISCONNECTED -> LiveCallState.DISCONNECTED
        else -> LiveCallState.OTHER
    }

    private fun classifyDisconnect(code: Int?): DisconnectKind? = when (code) {
        null -> null
        DisconnectCause.BUSY -> DisconnectKind.BUSY
        DisconnectCause.REJECTED -> DisconnectKind.REJECTED
        DisconnectCause.MISSED -> DisconnectKind.MISSED
        DisconnectCause.RESTRICTED -> DisconnectKind.RESTRICTED
        DisconnectCause.ANSWERED_ELSEWHERE -> DisconnectKind.ANSWERED_ELSEWHERE
        DisconnectCause.CALL_PULLED -> DisconnectKind.PULLED
        DisconnectCause.CANCELED -> DisconnectKind.CANCELED
        DisconnectCause.LOCAL -> DisconnectKind.LOCAL
        DisconnectCause.REMOTE -> DisconnectKind.REMOTE
        DisconnectCause.ERROR -> DisconnectKind.ERROR
        DisconnectCause.CONNECTION_MANAGER_NOT_SUPPORTED -> DisconnectKind.NOT_SUPPORTED
        DisconnectCause.UNKNOWN -> DisconnectKind.UNKNOWN
        else -> DisconnectKind.OTHER
    }

    private fun describeDisconnect(cause: DisconnectCause?): String? {
        if (cause == null) return null
        val description = cause.description?.toString()?.trim().orEmpty()
        if (description.isNotEmpty()) return description
        val label = cause.label?.toString()?.trim().orEmpty()
        if (label.isNotEmpty()) return label
        return when (cause.code) {
            DisconnectCause.BUSY -> "Line busy"
            DisconnectCause.REJECTED -> "Call declined"
            DisconnectCause.MISSED -> "Missed call"
            DisconnectCause.RESTRICTED -> "Call restricted"
            DisconnectCause.ERROR -> "Call error"
            DisconnectCause.CONNECTION_MANAGER_NOT_SUPPORTED -> "Calling not supported"
            DisconnectCause.ANSWERED_ELSEWHERE -> "Answered elsewhere"
            DisconnectCause.CALL_PULLED -> "Call moved to another device"
            DisconnectCause.CANCELED -> "Call cancelled"
            DisconnectCause.LOCAL -> "Ended on this phone"
            DisconnectCause.REMOTE -> "Ended by the other side"
            else -> "Call ended"
        }
    }

    // ---------------------------------------------------------------------
    // Call controls (main thread)
    // ---------------------------------------------------------------------

    fun endActiveCall(sequence: Long? = null) = onMain {
        val target = if (sequence != null) {
            tracked.values.firstOrNull { it.sequence == sequence }?.call
        } else {
            primaryCall
        } ?: return@onMain
        if (tracked[target]?.live?.state == LiveCallState.DISCONNECTED) return@onMain
        runCatching { target.disconnect() }
    }

    fun answerActiveCall() = onMain {
        val target = primaryCall ?: return@onMain
        runCatching { target.answer(VideoProfile.STATE_AUDIO_ONLY) }
    }

    fun rejectActiveCall() = onMain {
        val target = primaryCall ?: return@onMain
        runCatching { target.reject(false, null) }
    }

    fun setMuted(muted: Boolean) = onMain {
        val service = inCallService ?: return@onMain
        runCatching { service.setMuted(muted) }
        _audioState.value = _audioState.value.copy(isMuted = muted)
    }

    // ---------------------------------------------------------------------
    // Speakerphone / call audio routing
    // ---------------------------------------------------------------------

    /**
     * Marks that the next outgoing call should start on the loudspeaker when the
     * Automatic Speakerphone setting is enabled. Must be called right before
     * TelecomManager.placeCall. A manual toggle during the call always wins.
     */
    fun prepareOutgoingCall(autoSpeaker: Boolean) = onMain {
        autoSpeakerRequested = autoSpeaker
        autoSpeakerSequence = null
        autoSpeakerRoutedForSequence = null
        autoSpeakerFallbackUsed = false
        userOverrodeSpeaker = false
    }

    /**
     * Manual speakerphone toggle. Works for ringing outgoing calls and active calls.
     * Turning the speaker off restores the previous non-speaker endpoint (Bluetooth
     * headset, wired headset, or earpiece) when it is still available.
     */
    fun setSpeakerOn(speakerOn: Boolean) = onMain {
        val service = inCallService ?: return@onMain
        // A manual change always wins over the automatic speakerphone for this call.
        userOverrodeSpeaker = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val target = if (speakerOn) {
                availableEndpoints.firstOrNull { it.endpointType == CallEndpoint.TYPE_SPEAKER }
            } else {
                pickNonSpeakerEndpoint()
            }
            if (target != null) {
                requestEndpointChange(service, target, optimisticSpeaker = speakerOn)
                return@onMain
            }
        }
        // Android 10–13: setAudioRoute on CallAudioState routes is the only public
        // call-audio routing API. On Android 14+ this is reached only if Telecom has
        // not reported its endpoint list yet.
        val route = if (speakerOn) {
            TelecomAudioState.ROUTE_SPEAKER
        } else {
            preferredNonSpeakerLegacyRoute()
        }
        setLegacyRoute(service, route)
        _audioState.value = _audioState.value.copy(isSpeakerOn = speakerOn)
    }

    @Suppress("DEPRECATION")
    private fun applyAutoSpeakerIfNeeded() {
        val seq = autoSpeakerSequence ?: return
        if (userOverrodeSpeaker) return
        val service = inCallService ?: return
        val trackedCall = tracked.values.firstOrNull { it.sequence == seq } ?: return
        val live = trackedCall.live
        if (live.direction != CallDirection.OUTGOING) return
        if (live.state == LiveCallState.DISCONNECTED || live.state == LiveCallState.DISCONNECTING) return
        if (_audioState.value.isSpeakerOn) return
        if (autoSpeakerRoutedForSequence == seq) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val speaker = availableEndpoints.firstOrNull { it.endpointType == CallEndpoint.TYPE_SPEAKER }
            if (speaker != null) {
                autoSpeakerRoutedForSequence = seq
                requestEndpointChange(service, speaker, optimisticSpeaker = true)
                return
            }
            // Endpoints have not been reported yet. TelecomManager's
            // EXTRA_START_CALL_WITH_SPEAKERPHONE already asked for the speaker; if the
            // device ignored it and no endpoint list arrives, fall back once (guarded)
            // to the legacy route call so Samsung Android 14+ devices still switch.
            val age = SystemClock.elapsedRealtime() - trackedCall.createdAtElapsed
            if (!autoSpeakerFallbackUsed && age >= AUTO_SPEAKER_FALLBACK_DELAY_MS) {
                autoSpeakerFallbackUsed = true
                autoSpeakerRoutedForSequence = seq
                setLegacyRoute(service, TelecomAudioState.ROUTE_SPEAKER)
            }
        } else {
            autoSpeakerRoutedForSequence = seq
            setLegacyRoute(service, TelecomAudioState.ROUTE_SPEAKER)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun requestEndpointChange(
        service: RannaInCallService,
        target: CallEndpoint,
        optimisticSpeaker: Boolean,
    ) {
        val receiver = object : OutcomeReceiver<Void, CallEndpointException> {
            override fun onResult(result: Void?) = Unit

            override fun onError(error: CallEndpointException) {
                onMain {
                    // Let the next callback retry and re-sync with Telecom's real endpoint.
                    if (autoSpeakerRoutedForSequence != null) autoSpeakerRoutedForSequence = null
                    syncSpeakerFromEndpoint()
                }
            }
        }
        runCatching {
            service.requestCallEndpointChange(target, service.getMainExecutor(), receiver)
        }.onFailure {
            autoSpeakerRoutedForSequence = null
            syncSpeakerFromEndpoint()
        }
        _audioState.value = _audioState.value.copy(isSpeakerOn = optimisticSpeaker)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun syncSpeakerFromEndpoint() {
        _audioState.value = _audioState.value.copy(
            isSpeakerOn = currentEndpoint?.endpointType == CallEndpoint.TYPE_SPEAKER,
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun pickNonSpeakerEndpoint(): CallEndpoint? {
        val lastId = lastNonSpeakerEndpoint?.identifier
        return availableEndpoints.firstOrNull {
            it.identifier == lastId && it.endpointType != CallEndpoint.TYPE_SPEAKER
        }
            ?: availableEndpoints.firstOrNull { it.endpointType == CallEndpoint.TYPE_BLUETOOTH }
            ?: availableEndpoints.firstOrNull { it.endpointType == CallEndpoint.TYPE_WIRED_HEADSET }
            ?: availableEndpoints.firstOrNull { it.endpointType == CallEndpoint.TYPE_EARPIECE }
            ?: availableEndpoints.firstOrNull { it.endpointType != CallEndpoint.TYPE_SPEAKER }
    }

    @Suppress("DEPRECATION")
    private fun preferredNonSpeakerLegacyRoute(): Int {
        val last = lastNonSpeakerLegacyRoute
        return if (last == TelecomAudioState.ROUTE_BLUETOOTH ||
            last == TelecomAudioState.ROUTE_WIRED_HEADSET
        ) {
            last
        } else {
            TelecomAudioState.ROUTE_EARPIECE
        }
    }

    @Suppress("DEPRECATION")
    private fun setLegacyRoute(service: RannaInCallService, route: Int) {
        runCatching { service.setAudioRoute(route) }
    }

    /** API 34+ CallEndpoint callbacks. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onEndpointChanged(endpoint: CallEndpoint) = onMain {
        currentEndpoint = endpoint
        if (availableEndpoints.none { it.identifier == endpoint.identifier }) {
            availableEndpoints = availableEndpoints + endpoint
        }
        if (endpoint.endpointType != CallEndpoint.TYPE_SPEAKER) {
            lastNonSpeakerEndpoint = endpoint
        }
        _audioState.value = _audioState.value.copy(
            isSpeakerOn = endpoint.endpointType == CallEndpoint.TYPE_SPEAKER,
        )
        applyAutoSpeakerIfNeeded()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onAvailableEndpointsChanged(endpoints: List<CallEndpoint>) = onMain {
        availableEndpoints = endpoints.toList()
        val current = currentEndpoint
        if (current != null) {
            endpoints.firstOrNull { it.identifier == current.identifier }?.let { fresh ->
                currentEndpoint = fresh
                if (fresh.endpointType != CallEndpoint.TYPE_SPEAKER) {
                    lastNonSpeakerEndpoint = fresh
                }
                _audioState.value = _audioState.value.copy(
                    isSpeakerOn = fresh.endpointType == CallEndpoint.TYPE_SPEAKER,
                )
            }
        }
        applyAutoSpeakerIfNeeded()
    }

    fun updateMuteState(muted: Boolean) = onMain {
        _audioState.value = _audioState.value.copy(isMuted = muted)
    }

    /** Legacy audio-state callback used on API 29–33. */
    @Suppress("DEPRECATION")
    fun updateAudioStateLegacy(state: TelecomAudioState?) = onMain {
        if (state == null) return@onMain
        if (state.route != TelecomAudioState.ROUTE_SPEAKER) {
            lastNonSpeakerLegacyRoute = state.route
        }
        _audioState.value = CallAudioInfo(
            isMuted = state.isMuted,
            isSpeakerOn = state.route == TelecomAudioState.ROUTE_SPEAKER,
        )
        applyAutoSpeakerIfNeeded()
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val AUTO_SPEAKER_FALLBACK_DELAY_MS = 1_500L
    }
}
