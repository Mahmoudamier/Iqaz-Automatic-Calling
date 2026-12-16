package com.ranna.callingassistant.service

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import android.telecom.TelecomManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ranna.callingassistant.RannaApplication
import com.ranna.callingassistant.domain.model.AttemptResult
import com.ranna.callingassistant.domain.model.CallDirection
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.ContactAttemptStatus
import com.ranna.callingassistant.domain.model.DisconnectKind
import com.ranna.callingassistant.domain.model.FinishKind
import com.ranna.callingassistant.domain.model.HistoryCodes
import com.ranna.callingassistant.domain.model.LiveCall
import com.ranna.callingassistant.domain.model.LiveCallState
import com.ranna.callingassistant.domain.model.PauseReason
import com.ranna.callingassistant.domain.model.QueueContact
import com.ranna.callingassistant.domain.model.SessionError
import com.ranna.callingassistant.domain.model.SessionPhase
import com.ranna.callingassistant.domain.model.SessionStatus
import com.ranna.callingassistant.domain.model.SessionUiState
import java.util.UUID
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Foreground service that owns the automatic calling queue.
 *
 * Two calling modes per contact:
 *  - SHORT: place call -> wait for RINGING (or 8s dialing grace) -> estimate
 *    rings × seconds-per-ring -> disconnect while still unanswered.
 *  - FULL: place call -> let it ring until the contact answers, declines, or the
 *    network ends the call. No ring timer ever ends the call. A 15-minute safety
 *    guard only ends a call when the network never reports any termination, so
 *    the queue cannot get stuck.
 *
 * Answered calls are never hung up automatically. While an answered call is in
 * progress the queue is paused; after the call ends the queue asks for Resume
 * unless the user enabled automatic continuation. Stop is an explicit user
 * request and may end Ranna's active call.
 */
class RannaCallService : Service() {

    private val manager by lazy {
        (application as RannaApplication).container.callSessionManager
    }
    private val settingsRepository by lazy {
        (application as RannaApplication).container.settingsRepository
    }
    private val historyRepository by lazy {
        (application as RannaApplication).container.historyRepository
    }
    private val statusChecker by lazy {
        (application as RannaApplication).container.deviceStatusChecker
    }
    private val telecom by lazy { getSystemService(TelecomManager::class.java) }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notificationJob: Job? = null
    private var engineJob: Job? = null

    private var sessionActive = false
    private var sessionId = ""
    private var paused = false
    private var stopRequested = false
    private var pauseReason: PauseReason? = null

    private var completedCount = 0
    private var answeredCount = 0
    private var noAnswerCount = 0
    private var failedCount = 0
    private var cancelledCount = 0

    private var pauseEndedCurrentAttempt = false
    private var stopEndedCurrentAttempt = false

    override fun onCreate() {
        super.onCreate()
        notificationJob = serviceScope.launch {
            // Re-render the ongoing notification when the session state or language changes.
            combine(manager.sessionState, settingsRepository.language) { state, _ -> state }
                .collect { state ->
                    if (sessionActive && state.isRunning) {
                        CallNotificationHelper.notifySession(this@RannaCallService, state)
                    }
                }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (sessionActive) return START_NOT_STICKY
                if (!startForegroundSafely()) return START_NOT_STICKY
                handleStart(intent)
            }
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_STOP -> handleStop()
            else -> if (!sessionActive) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafely(): Boolean {
        val initial = SessionUiState(
            phase = SessionPhase.STARTING,
            isRunning = true,
            currentIndex = 1,
            total = 1,
            status = SessionStatus.Preparing,
            ringsTarget = CallSettings.DEFAULT_RINGS,
        )
        val notification = CallNotificationHelper.buildSessionNotification(this, initial)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(
                this,
                CallNotificationHelper.SESSION_NOTIFICATION_ID,
                notification,
                type,
            )
            true
        } catch (error: Exception) {
            sessionActive = false
            manager.resetSessionState(
                SessionUiState(
                    phase = SessionPhase.ERROR,
                    isRunning = false,
                    status = SessionStatus.Failure(SessionError.ServiceStart(error.message)),
                ),
            )
            stopSelf()
            false
        }
    }

    private fun handleStart(intent: Intent) {
        if (sessionActive) return

        val queue = decodeQueue(intent.getStringExtra(EXTRA_QUEUE_JSON))
        if (queue.isEmpty()) {
            finalizeSession(SessionPhase.ERROR, SessionStatus.Failure(SessionError.NoContacts))
            return
        }

        sessionActive = true
        sessionId = UUID.randomUUID().toString()
        paused = false
        stopRequested = false
        pauseReason = null
        completedCount = 0
        answeredCount = 0
        noAnswerCount = 0
        failedCount = 0
        cancelledCount = 0
        pauseEndedCurrentAttempt = false
        stopEndedCurrentAttempt = false

        val first = queue.first()
        manager.resetSessionState(
            SessionUiState(
                phase = SessionPhase.STARTING,
                isRunning = true,
                currentIndex = 1,
                total = queue.size,
                currentName = first.name,
                currentNumber = first.phoneNumber,
                currentMode = first.mode,
                status = SessionStatus.Preparing,
                ringsTarget = if (first.mode == CallingMode.SHORT) CallSettings.DEFAULT_RINGS else 0,
                sessionId = sessionId,
                contactStatuses = queue.associate { it.id to ContactAttemptStatus.QUEUED },
            ),
        )

        engineJob = serviceScope.launch {
            val settings = runCatching { settingsRepository.settings.first() }
                .getOrDefault(CallSettings())
            val status = statusChecker.current()
            if (!status.canAutoCall) {
                finalizeSession(
                    SessionPhase.ERROR,
                    SessionStatus.Failure(
                        SessionError.SetupIncomplete(
                            missingPhonePermissions = !status.hasCallPhone || !status.hasReadPhoneState,
                            missingDialerRole = !status.isDefaultDialer,
                        ),
                    ),
                )
                return@launch
            }
            if (ContextCompat.checkSelfPermission(this@RannaCallService, Manifest.permission.READ_PHONE_STATE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                finalizeSession(SessionPhase.ERROR, SessionStatus.Failure(SessionError.PhoneStateMissing))
                return@launch
            }
            if (manager.snapshot.value.call != null || telecom?.isInCall == true) {
                finalizeSession(SessionPhase.ERROR, SessionStatus.Failure(SessionError.CallInProgress))
                return@launch
            }
            runSession(queue, settings)
        }
    }

    private suspend fun runSession(queue: List<QueueContact>, settings: CallSettings) {
        val incomingWatcher = serviceScope.launch {
            manager.snapshot
                .map { it.call }
                .distinctUntilChanged()
                .collect { call ->
                    if (call != null && call.direction == CallDirection.INCOMING && sessionActive && !stopRequested) {
                        if (!paused) {
                            paused = true
                            pauseReason = PauseReason.INCOMING_CALL
                        }
                        manager.updateSessionState { state ->
                            if (state.phase == SessionPhase.PAUSED) {
                                state.copy(
                                    isPaused = true,
                                    pauseReason = pauseReason,
                                    status = SessionStatus.Paused(PauseReason.INCOMING_CALL),
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
        }

        try {
            var index = 0
            var fatalFailure: SessionStatus.Failure? = null

            while (index < queue.size) {
                if (stopRequested) break

                val existingCall = manager.snapshot.value.call
                if (existingCall != null) {
                    paused = true
                    pauseReason = if (existingCall.direction == CallDirection.INCOMING) {
                        PauseReason.INCOMING_CALL
                    } else {
                        PauseReason.OTHER_CALL
                    }
                    holdWhilePaused(queue, index, settings)
                    if (stopRequested) break
                    if (index < queue.size && waitAfterResume(queue, index, settings)) break
                    continue
                }

                if (paused) {
                    holdWhilePaused(queue, index, settings)
                    if (stopRequested) break
                    if (index < queue.size && waitAfterResume(queue, index, settings)) break
                    continue
                }

                val contact = queue[index]
                val startedAt = System.currentTimeMillis()
                updateContactStatus(contact.id, ContactAttemptStatus.IN_PROGRESS)
                val result = attemptCall(contact, index, queue.size, settings)

                when (result) {
                    is AttemptResult.Answered -> {
                        answeredCount++
                        completedCount++
                        updateContactStatus(contact.id, ContactAttemptStatus.ANSWERED)
                        recordHistory(
                            contact, startedAt, result.endedAt, CallOutcome.ANSWERED,
                            result.talkSeconds, result.ringSeconds, null,
                            if (result.endedByStop) HistoryCodes.ENDED_BY_STOP else null,
                        )
                        index++
                        // The queue always waits while an answered call is active. After it
                        // ends, ask for Resume unless automatic continuation is enabled.
                        if (!paused && !settings.autoContinueAfterAnswer && !stopRequested) {
                            paused = true
                            pauseReason = PauseReason.ANSWERED
                        }
                    }
                    is AttemptResult.NoAnswer -> {
                        noAnswerCount++
                        completedCount++
                        updateContactStatus(contact.id, ContactAttemptStatus.NO_ANSWER)
                        recordHistory(
                            contact, startedAt, result.endedAt, CallOutcome.NO_ANSWER,
                            0, result.ringSeconds, result.reasonCode, null,
                        )
                        index++
                    }
                    is AttemptResult.Failed -> {
                        failedCount++
                        completedCount++
                        updateContactStatus(contact.id, ContactAttemptStatus.FAILED)
                        recordHistory(
                            contact, startedAt, result.endedAt, CallOutcome.FAILED,
                            0, 0, result.reasonCode, result.detail,
                        )
                        if (result.fatal) {
                            val error = when (result.reasonCode) {
                                HistoryCodes.FAILED_HANGUP -> SessionError.HangupFailed(
                                    result.detail?.toIntOrNull() ?: settings.rings,
                                )
                                HistoryCodes.FAILED_HANGUP_FULL -> SessionError.HangupFailedFull
                                HistoryCodes.FAILED_PERMISSION -> SessionError.PermissionOrRoleMissing
                                HistoryCodes.FAILED_TELECOM_UNAVAILABLE -> SessionError.TelecomUnavailable
                                else -> SessionError.PlaceCallFailed(result.detail)
                            }
                            fatalFailure = SessionStatus.Failure(error, result.detail?.takeIf {
                                result.reasonCode == HistoryCodes.FAILED_PLACE_CALL
                            })
                            break
                        }
                        index++
                    }
                    is AttemptResult.Cancelled -> {
                        cancelledCount++
                        updateContactStatus(contact.id, ContactAttemptStatus.CANCELLED)
                        recordHistory(
                            contact, startedAt, result.endedAt, CallOutcome.CANCELLED,
                            0, result.ringSeconds, result.reasonCode,
                            if (result.dueToPause) HistoryCodes.WILL_RETRY else null,
                        )
                        if (result.dueToStop || stopRequested) break
                        if (result.dueToPause) {
                            holdWhilePaused(queue, index, settings)
                            if (stopRequested) break
                            if (index < queue.size && waitAfterResume(queue, index, settings)) break
                            continue
                        }
                        index++
                    }
                }

                publishCounts()
                if (stopRequested) break
                if (index >= queue.size) break

                // Paused while an answered call was in progress: hold before the next contact.
                if (paused) continue

                if (result is AttemptResult.NoAnswer || result is AttemptResult.Failed) {
                    if (!settings.skipUnansweredOrFailed) {
                        paused = true
                        pauseReason = if (result is AttemptResult.NoAnswer) {
                            PauseReason.UNANSWERED
                        } else {
                            PauseReason.FAILED
                        }
                        continue
                    }
                }

                val waitResult = waitBetweenCalls(
                    index,
                    queue.size,
                    queue[index],
                    settings.delaySeconds,
                    settings.rings,
                )
                when (waitResult) {
                    WaitResult.STOPPED -> break
                    WaitResult.PAUSED -> continue
                    WaitResult.DONE -> Unit
                }
            }

            if (fatalFailure != null) {
                finalizeSession(SessionPhase.ERROR, fatalFailure)
            } else if (stopRequested) {
                finalizeSession(SessionPhase.STOPPED, finishedStatus(FinishKind.STOPPED))
            } else {
                finalizeSession(SessionPhase.COMPLETED, finishedStatus(FinishKind.COMPLETED))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            finalizeSession(
                SessionPhase.ERROR,
                SessionStatus.Failure(SessionError.Unexpected(error.message)),
            )
        } finally {
            incomingWatcher.cancel()
        }
    }

    /** After a pause is released, keep the configured gap before dialing the next contact. */
    private suspend fun waitAfterResume(
        queue: List<QueueContact>,
        index: Int,
        settings: CallSettings,
    ): Boolean {
        if (index >= queue.size) return false
        return when (
            waitBetweenCalls(
                index,
                queue.size,
                queue[index],
                settings.delaySeconds,
                settings.rings,
            )
        ) {
            WaitResult.STOPPED -> true
            WaitResult.PAUSED -> true
            WaitResult.DONE -> false
        }
    }

    // ---------------------------------------------------------------------
    // Single call attempt
    // ---------------------------------------------------------------------

    private suspend fun attemptCall(
        contact: QueueContact,
        index: Int,
        total: Int,
        settings: CallSettings,
    ): AttemptResult {
        pauseEndedCurrentAttempt = false
        stopEndedCurrentAttempt = false

        val shortMode = contact.mode == CallingMode.SHORT
        val ringTargetMs = settings.estimatedRingSeconds * 1000L
        val ringCycleMs = settings.ringCycleSeconds * 1000L

        val baseline = manager.snapshot.value.sequence
        val updates = Channel<LiveCall>(Channel.UNLIMITED)
        val watcher = serviceScope.launch(start = CoroutineStart.UNDISPATCHED) {
            manager.snapshot.collect { snapshot ->
                snapshot.calls.forEach { if (it.sequence > baseline) updates.trySend(it) }
                snapshot.lastEnded?.let { if (it.sequence > baseline) updates.trySend(it) }
            }
        }

        suspend fun nextUpdate(timeoutMs: Long, predicate: (LiveCall) -> Boolean): LiveCall? =
            withTimeoutOrNull(timeoutMs.coerceAtLeast(1L)) {
                var update = updates.receive()
                while (!predicate(update)) update = updates.receive()
                update
            }

        var seq = -1L
        var current: LiveCall? = null
        var everAnswered = false
        var answeredAtElapsed = 0L
        var dialingStartElapsed = 0L
        var ringStarted = false
        var estimatedRinging = false
        var ringStartElapsed = 0L
        var hangupRequested = false
        var hangupForPause = false
        var hangupForStop = false
        var safetyTimeoutHit = false
        var absentSinceElapsed: Long? = null
        var ringTicker: Job? = null

        fun requestHangup(forPause: Boolean, forStop: Boolean) {
            if (hangupRequested || everAnswered) return
            hangupRequested = true
            if (forPause) hangupForPause = true
            if (forStop) hangupForStop = true
            ringTicker?.cancel()
            ringTicker = null
            manager.endActiveCall(seq.takeIf { it > 0 })
        }

        /**
         * Anti-stuck guard: if the call disappears from Telecom without any state
         * update (for example the InCallService was unbound), synthesise an end so
         * the queue never waits forever. It never ends a call that is still tracked.
         */
        fun checkPresence(live: LiveCall) {
            val snapshot = manager.snapshot.value
            val present = snapshot.calls.any { it.sequence == seq }
            if (present) {
                absentSinceElapsed = null
                return
            }
            val now = SystemClock.elapsedRealtime()
            val since = absentSinceElapsed
            if (since == null) {
                absentSinceElapsed = now
                return
            }
            if (now - since >= ABSENT_GRACE_MS) {
                absentSinceElapsed = null
                current = live.copy(
                    state = LiveCallState.DISCONNECTED,
                    disconnectCause = "Call ended",
                    disconnectKind = if (shortMode) DisconnectKind.UNKNOWN else DisconnectKind.REMOTE,
                )
            }
        }

        fun startRing(estimated: Boolean) {
            if (ringStarted) return
            ringStarted = true
            estimatedRinging = estimated
            ringStartElapsed = SystemClock.elapsedRealtime()
            val initialRingsDone = if (shortMode) 1 else 0
            val ringsTarget = if (shortMode) settings.rings else 0
            updateState { state ->
                state.copy(
                    phase = SessionPhase.RINGING,
                    ringsDone = initialRingsDone,
                    ringsTarget = ringsTarget,
                    waitSecondsRemaining = 0,
                    status = SessionStatus.Ringing(contact.mode, estimated, initialRingsDone, ringsTarget, 0),
                )
            }
            ringTicker = serviceScope.launch {
                while (isActive) {
                    val elapsed = SystemClock.elapsedRealtime() - ringStartElapsed
                    val elapsedSec = (elapsed / 1000L).toInt().coerceAtLeast(0)
                    if (shortMode) {
                        if (elapsed >= ringTargetMs) break
                        val ringNumber = ((elapsed / ringCycleMs).toInt() + 1).coerceIn(1, settings.rings)
                        updateState { state ->
                            if ((state.phase == SessionPhase.RINGING || state.phase == SessionPhase.DIALING) &&
                                !state.isPaused
                            ) {
                                state.copy(
                                    phase = SessionPhase.RINGING,
                                    ringsDone = ringNumber,
                                    ringsTarget = settings.rings,
                                    status = SessionStatus.Ringing(
                                        contact.mode, estimated, ringNumber, settings.rings, elapsedSec,
                                    ),
                                )
                            } else {
                                state
                            }
                        }
                    } else {
                        updateState { state ->
                            if ((state.phase == SessionPhase.RINGING || state.phase == SessionPhase.DIALING) &&
                                !state.isPaused
                            ) {
                                state.copy(
                                    phase = SessionPhase.RINGING,
                                    ringsDone = 0,
                                    ringsTarget = 0,
                                    status = SessionStatus.Ringing(contact.mode, estimated, 0, 0, elapsedSec),
                                )
                            } else {
                                state
                            }
                        }
                    }
                    delay(250L)
                }
            }
        }

        fun ringElapsedSeconds(): Int {
            if (!ringStarted) return 0
            val end = if (everAnswered) answeredAtElapsed else SystemClock.elapsedRealtime()
            return ((end - ringStartElapsed).coerceAtLeast(0L) / 1000L).toInt()
        }

        try {
            updateState { state ->
                state.copy(
                    phase = SessionPhase.STARTING,
                    currentIndex = index + 1,
                    total = total,
                    currentName = contact.name,
                    currentNumber = contact.phoneNumber,
                    currentMode = contact.mode,
                    status = SessionStatus.PlacingCall,
                    ringsDone = 0,
                    ringsTarget = if (shortMode) settings.rings else 0,
                    waitSecondsRemaining = 0,
                    isCallActive = false,
                    isPaused = paused,
                    pauseReason = pauseReason,
                    callDurationSeconds = 0,
                )
            }

            if (ContextCompat.checkSelfPermission(this@RannaCallService, Manifest.permission.CALL_PHONE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return AttemptResult.Failed(HistoryCodes.FAILED_PERMISSION)
            }
            val telecomManager = telecom
                ?: return AttemptResult.Failed(HistoryCodes.FAILED_TELECOM_UNAVAILABLE)

            // Forward the Automatic Speakerphone setting through Telecom's official call
            // extra, and let CallSessionManager enforce the real call-audio route.
            manager.prepareOutgoingCall(settings.autoSpeakerphone)
            val uri = Uri.fromParts("tel", contact.phoneNumber, null)
            val extras = Bundle().apply {
                putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, settings.autoSpeakerphone)
            }
            try {
                telecomManager.placeCall(uri, extras)
            } catch (security: SecurityException) {
                return AttemptResult.Failed(HistoryCodes.FAILED_PERMISSION)
            } catch (error: Exception) {
                return AttemptResult.Failed(HistoryCodes.FAILED_PLACE_CALL, detail = error.message)
            }

            val first = nextUpdate(CALL_ADD_TIMEOUT_MS) {
                it.sequence > baseline && it.direction == CallDirection.OUTGOING
            } ?: return AttemptResult.Failed(HistoryCodes.FAILED_CALL_DID_NOT_START)

            seq = first.sequence
            current = first
            dialingStartElapsed = SystemClock.elapsedRealtime()

            while (true) {
                val live = current ?: break

                if (live.state == LiveCallState.DISCONNECTED) break

                // Answered or held calls: the ring timer must never end them.
                if (live.state == LiveCallState.ACTIVE || live.state == LiveCallState.HOLDING) {
                    if (!everAnswered) {
                        everAnswered = true
                        answeredAtElapsed = SystemClock.elapsedRealtime()
                        ringTicker?.cancel()
                        ringTicker = null
                        // The queue always waits while the answered call is active. When
                        // automatic continuation is off it stays paused after the call ends.
                        if (!settings.autoContinueAfterAnswer && !paused) {
                            paused = true
                            pauseReason = PauseReason.ANSWERED
                        }
                        val nowPaused = paused
                        updateState { state ->
                            state.copy(
                                phase = SessionPhase.CALL_ACTIVE,
                                isCallActive = true,
                                isPaused = nowPaused,
                                pauseReason = if (nowPaused) pauseReason else null,
                                status = SessionStatus.CallActive(nowPaused),
                                ringsDone = if (shortMode) settings.rings else 0,
                                ringsTarget = if (shortMode) settings.rings else 0,
                                waitSecondsRemaining = 0,
                                callDurationSeconds = 0,
                            )
                        }
                    }

                    // Stop is an explicit user action and may end an answered call.
                    if (stopRequested && !hangupRequested) {
                        hangupRequested = true
                        hangupForStop = true
                        manager.endActiveCall(seq)
                    }

                    val next = nextUpdate(250L) {
                        it.sequence == seq && (it.state == LiveCallState.DISCONNECTED || it.state != live.state)
                    }
                    if (next != null) {
                        current = next
                    } else {
                        val duration = ((SystemClock.elapsedRealtime() - answeredAtElapsed) / 1000L)
                            .toInt().coerceAtLeast(0)
                        val pausedNow = paused
                        updateState { state ->
                            if (state.phase == SessionPhase.CALL_ACTIVE) {
                                state.copy(
                                    callDurationSeconds = duration,
                                    isPaused = pausedNow,
                                    pauseReason = if (pausedNow) pauseReason else null,
                                    status = SessionStatus.CallActive(pausedNow),
                                )
                            } else {
                                state
                            }
                        }
                        checkPresence(live)
                    }
                    continue
                }

                // Not answered yet: react to pause / stop even if the handler missed the call.
                if (paused && !hangupRequested) {
                    requestHangup(forPause = true, forStop = false)
                    updateState { state ->
                        state.copy(isPaused = true, pauseReason = pauseReason, status = SessionStatus.Pausing)
                    }
                }
                if (stopRequested && !hangupRequested) {
                    requestHangup(forPause = false, forStop = true)
                    updateState { state -> state.copy(status = SessionStatus.Stopping) }
                }

                // A hang-up was requested while the call was still unanswered: wait for Telecom.
                if (hangupRequested) {
                    val next = nextUpdate(HANGUP_TIMEOUT_MS) {
                        it.sequence == seq && (
                            it.state == LiveCallState.DISCONNECTED ||
                                it.state == LiveCallState.DISCONNECTING ||
                                it.state == LiveCallState.ACTIVE ||
                                it.state == LiveCallState.HOLDING
                            )
                    }
                    current = next ?: live.copy(
                        state = LiveCallState.DISCONNECTED,
                        disconnectCause = "Call ended",
                        disconnectKind = DisconnectKind.CANCELED,
                    )
                    continue
                }

                if (live.state == LiveCallState.DISCONNECTING) {
                    val next = nextUpdate(HANGUP_TIMEOUT_MS) {
                        it.sequence == seq && it.state == LiveCallState.DISCONNECTED
                    }
                    current = next ?: live.copy(
                        state = LiveCallState.DISCONNECTED,
                        disconnectCause = live.disconnectCause ?: "Call ended",
                        disconnectKind = live.disconnectKind ?: DisconnectKind.UNKNOWN,
                    )
                    continue
                }

                if (!ringStarted) {
                    if (live.state == LiveCallState.RINGING) {
                        startRing(estimated = false)
                        continue
                    }
                    val graceRemaining = DIALING_GRACE_MS - (SystemClock.elapsedRealtime() - dialingStartElapsed)
                    if (graceRemaining > 0L) {
                        if (!paused && !stopRequested && !hangupRequested) {
                            updateState { state ->
                                state.copy(phase = SessionPhase.DIALING, status = SessionStatus.Dialing, ringsDone = 0)
                            }
                        }
                        val next = nextUpdate(graceRemaining.coerceAtMost(500L)) {
                            it.sequence == seq && it.state != live.state
                        }
                        if (next != null) current = next else checkPresence(live)
                        continue
                    }
                    // Some carriers never report RINGING: estimate from the end of the grace period.
                    startRing(estimated = true)
                    continue
                }

                // Ringing (reported or estimated).
                if (shortMode) {
                    // Short Ringing: end the call once the estimated ring window has elapsed.
                    val remaining = ringTargetMs - (SystemClock.elapsedRealtime() - ringStartElapsed)
                    if (remaining <= 0L) {
                        ringTicker?.cancel()
                        ringTicker = null
                        val latest = manager.snapshot.value.calls.firstOrNull { it.sequence == seq }
                        if (latest != null &&
                            (latest.state == LiveCallState.ACTIVE || latest.state == LiveCallState.HOLDING)
                        ) {
                            current = latest
                            continue
                        }
                        if (!hangupRequested) {
                            requestHangup(forPause = false, forStop = false)
                            updateState { state ->
                                state.copy(
                                    ringsDone = settings.rings,
                                    status = SessionStatus.EndingUnanswered,
                                    waitSecondsRemaining = 0,
                                )
                            }
                        }
                        val next = nextUpdate(HANGUP_TIMEOUT_MS) {
                            it.sequence == seq && (
                                it.state == LiveCallState.DISCONNECTED ||
                                    it.state == LiveCallState.ACTIVE ||
                                    it.state == LiveCallState.HOLDING
                                )
                        }
                        if (next == null) {
                            return AttemptResult.Failed(
                                HistoryCodes.FAILED_HANGUP,
                                detail = settings.rings.toString(),
                                fatal = true,
                            )
                        }
                        current = next
                        continue
                    }
                    val next = nextUpdate(minOf(remaining, 300L)) {
                        it.sequence == seq && (it.state != live.state || it.state == LiveCallState.DISCONNECTED)
                    }
                    if (next != null) current = next else checkPresence(live)
                } else {
                    // Full Ringing: nothing ends this call except the contact, the network,
                    // the user (Pause/Stop), or the long 15-minute anti-stuck safety guard.
                    val elapsed = SystemClock.elapsedRealtime() - ringStartElapsed
                    if (elapsed >= FULL_SAFETY_CAP_MS) {
                        safetyTimeoutHit = true
                        ringTicker?.cancel()
                        ringTicker = null
                        val latest = manager.snapshot.value.calls.firstOrNull { it.sequence == seq }
                        if (latest != null &&
                            (latest.state == LiveCallState.ACTIVE || latest.state == LiveCallState.HOLDING)
                        ) {
                            current = latest
                            continue
                        }
                        if (!hangupRequested) {
                            requestHangup(forPause = false, forStop = false)
                            updateState { state ->
                                state.copy(status = SessionStatus.EndingUnanswered, waitSecondsRemaining = 0)
                            }
                        }
                        val next = nextUpdate(HANGUP_TIMEOUT_MS) {
                            it.sequence == seq && (
                                it.state == LiveCallState.DISCONNECTED ||
                                    it.state == LiveCallState.ACTIVE ||
                                    it.state == LiveCallState.HOLDING
                                )
                        }
                        if (next == null) {
                            return AttemptResult.Failed(
                                HistoryCodes.FAILED_HANGUP_FULL,
                                fatal = true,
                            )
                        }
                        current = next
                        continue
                    }
                    val poll = minOf(FULL_RING_POLL_MS, FULL_SAFETY_CAP_MS - elapsed).coerceAtLeast(1L)
                    val next = nextUpdate(poll) {
                        it.sequence == seq && (it.state != live.state || it.state == LiveCallState.DISCONNECTED)
                    }
                    if (next != null) current = next else checkPresence(live)
                }
            }

            ringTicker?.cancel()
            ringTicker = null
            val endedAt = System.currentTimeMillis()
            val finalCall = current ?: manager.snapshot.value.lastEnded

            if (everAnswered) {
                val talk = ((SystemClock.elapsedRealtime() - answeredAtElapsed) / 1000L)
                    .toInt().coerceAtLeast(0)
                return AttemptResult.Answered(
                    talkSeconds = talk,
                    ringSeconds = ringElapsedSeconds(),
                    endedByStop = stopEndedCurrentAttempt || hangupForStop,
                    endedAt = endedAt,
                )
            }
            if (stopRequested || stopEndedCurrentAttempt || hangupForStop) {
                return AttemptResult.Cancelled(
                    reasonCode = HistoryCodes.STOPPED_BEFORE_ANSWER,
                    dueToPause = false,
                    dueToStop = true,
                    ringSeconds = ringElapsedSeconds(),
                    endedAt = endedAt,
                )
            }
            if (hangupForPause || pauseEndedCurrentAttempt || paused) {
                return AttemptResult.Cancelled(
                    reasonCode = HistoryCodes.PAUSED_BEFORE_ANSWER,
                    dueToPause = true,
                    dueToStop = false,
                    ringSeconds = ringElapsedSeconds(),
                    endedAt = endedAt,
                )
            }
            if (safetyTimeoutHit) {
                return AttemptResult.NoAnswer(
                    reasonCode = HistoryCodes.FULL_SAFETY_TIMEOUT,
                    ringSeconds = ringElapsedSeconds(),
                    endedAt = endedAt,
                )
            }
            if (hangupRequested) {
                val code = if (shortMode) {
                    val estimatedFlag = if (estimatedRinging) 1 else 0
                    "${HistoryCodes.NO_ANSWER_SHORT_PREFIX}:${settings.rings}:$estimatedFlag"
                } else {
                    HistoryCodes.NO_ANSWER_FULL
                }
                return AttemptResult.NoAnswer(
                    reasonCode = code,
                    ringSeconds = ringElapsedSeconds(),
                    endedAt = endedAt,
                )
            }
            return classifyEarlyDisconnect(finalCall, endedAt, ringElapsedSeconds(), contact.mode)
        } finally {
            ringTicker?.cancel()
            watcher.cancel()
            updates.close()
        }
    }

    private fun classifyEarlyDisconnect(
        call: LiveCall?,
        endedAt: Long,
        ringSeconds: Int,
        mode: CallingMode,
    ): AttemptResult {
        val kind = call?.disconnectKind ?: DisconnectKind.UNKNOWN
        return when (kind) {
            DisconnectKind.LOCAL -> AttemptResult.Cancelled(
                HistoryCodes.ENDED_FROM_CALL_SCREEN, false, false, ringSeconds, endedAt,
            )
            DisconnectKind.CANCELED -> AttemptResult.Cancelled(
                HistoryCodes.CALL_CANCELED, false, false, ringSeconds, endedAt,
            )
            DisconnectKind.PULLED -> AttemptResult.Cancelled(
                HistoryCodes.CALL_PULLED, false, false, ringSeconds, endedAt,
            )
            DisconnectKind.BUSY -> AttemptResult.NoAnswer(HistoryCodes.BUSY, ringSeconds, endedAt)
            DisconnectKind.REJECTED -> AttemptResult.NoAnswer(HistoryCodes.DECLINED, ringSeconds, endedAt)
            DisconnectKind.MISSED -> AttemptResult.NoAnswer(HistoryCodes.MISSED, ringSeconds, endedAt)
            DisconnectKind.RESTRICTED -> AttemptResult.NoAnswer(HistoryCodes.RESTRICTED, ringSeconds, endedAt)
            DisconnectKind.ANSWERED_ELSEWHERE ->
                AttemptResult.NoAnswer(HistoryCodes.ANSWERED_ELSEWHERE, ringSeconds, endedAt)
            DisconnectKind.REMOTE -> if (mode == CallingMode.FULL) {
                AttemptResult.NoAnswer(HistoryCodes.NO_ANSWER_FULL, ringSeconds, endedAt)
            } else {
                AttemptResult.NoAnswer(HistoryCodes.ENDED_REMOTELY, ringSeconds, endedAt)
            }
            DisconnectKind.ERROR -> AttemptResult.Failed(HistoryCodes.CALL_ERROR, endedAt = endedAt)
            DisconnectKind.NOT_SUPPORTED -> AttemptResult.Failed(HistoryCodes.CALL_NOT_SUPPORTED, endedAt = endedAt)
            DisconnectKind.UNKNOWN -> if (mode == CallingMode.FULL) {
                AttemptResult.NoAnswer(HistoryCodes.NO_ANSWER_FULL, ringSeconds, endedAt)
            } else {
                AttemptResult.Failed(HistoryCodes.CALL_UNKNOWN, endedAt = endedAt)
            }
            DisconnectKind.OTHER -> AttemptResult.Failed(HistoryCodes.CALL_OTHER, endedAt = endedAt)
        }
    }

    // ---------------------------------------------------------------------
    // Waiting, pausing, stopping
    // ---------------------------------------------------------------------

    private suspend fun waitBetweenCalls(
        nextIndex: Int,
        total: Int,
        nextContact: QueueContact,
        delaySeconds: Int,
        shortRings: Int = CallSettings.DEFAULT_RINGS,
    ): WaitResult {
        val totalMs = delaySeconds * 1000L
        val start = SystemClock.elapsedRealtime()
        var lastShownSeconds = -1

        updateState { state ->
            withCounts(state).copy(
                phase = SessionPhase.WAITING,
                currentIndex = nextIndex + 1,
                total = total,
                currentName = nextContact.name,
                currentNumber = nextContact.phoneNumber,
                currentMode = nextContact.mode,
                status = SessionStatus.NextCallIn(delaySeconds),
                ringsDone = 0,
                ringsTarget = if (nextContact.mode == CallingMode.SHORT) shortRings else 0,
                waitSecondsRemaining = delaySeconds,
                isPaused = false,
                pauseReason = null,
                isCallActive = false,
                callDurationSeconds = 0,
            )
        }

        while (true) {
            if (stopRequested) return WaitResult.STOPPED
            if (paused) return WaitResult.PAUSED
            val remainingMs = totalMs - (SystemClock.elapsedRealtime() - start)
            if (remainingMs <= 0L) {
                updateState { state -> state.copy(waitSecondsRemaining = 0) }
                return WaitResult.DONE
            }
            val seconds = ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
            if (seconds != lastShownSeconds) {
                lastShownSeconds = seconds
                updateState { state ->
                    if (state.phase == SessionPhase.WAITING) {
                        state.copy(
                            waitSecondsRemaining = seconds,
                            status = SessionStatus.NextCallIn(seconds),
                        )
                    } else {
                        state
                    }
                }
            }
            delay(minOf(200L, remainingMs))
        }
    }

    private suspend fun holdWhilePaused(
        queue: List<QueueContact>,
        index: Int,
        settings: CallSettings,
    ) {
        paused = true
        val nextContact = queue.getOrNull(index)
        val finishedContact = queue.getOrNull(index - 1)
        val reason = pauseReason ?: PauseReason.USER
        val subject = when (reason) {
            PauseReason.ANSWERED, PauseReason.UNANSWERED, PauseReason.FAILED -> finishedContact?.name
            else -> null
        }
        updateState { state ->
            withCounts(state).copy(
                phase = SessionPhase.PAUSED,
                isRunning = true,
                isPaused = true,
                pauseReason = reason,
                currentIndex = (index + 1).coerceAtMost(queue.size),
                total = queue.size,
                currentName = nextContact?.name,
                currentNumber = nextContact?.phoneNumber,
                currentMode = nextContact?.mode,
                status = SessionStatus.Paused(reason, subject),
                ringsDone = 0,
                ringsTarget = if (nextContact?.mode == CallingMode.SHORT) settings.rings else 0,
                waitSecondsRemaining = 0,
                isCallActive = false,
                callDurationSeconds = 0,
            )
        }

        // Wait until resumed or stopped. paused is cleared by Resume and by Stop.
        while (paused && !stopRequested) {
            delay(100L)
        }
        if (!stopRequested) {
            pauseReason = null
            updateState { state -> state.copy(isPaused = false, pauseReason = null) }
        }
    }

    private fun handlePause() {
        if (!sessionActive) {
            stopSelf()
            return
        }
        if (stopRequested || paused) return
        paused = true
        pauseReason = PauseReason.USER
        val live = manager.snapshot.value.call
        val outgoingInProgress = live?.takeIf {
            it.direction == CallDirection.OUTGOING &&
                it.state !in setOf(
                    LiveCallState.ACTIVE,
                    LiveCallState.HOLDING,
                    LiveCallState.DISCONNECTING,
                    LiveCallState.DISCONNECTED,
                )
        }
        if (outgoingInProgress != null) {
            pauseEndedCurrentAttempt = true
            manager.endActiveCall(outgoingInProgress.sequence)
        }
        manager.updateSessionState { state ->
            when (state.phase) {
                SessionPhase.CALL_ACTIVE -> state.copy(
                    isPaused = true,
                    pauseReason = PauseReason.USER,
                    status = SessionStatus.CallActive(true),
                )
                SessionPhase.PAUSED -> state.copy(
                    isPaused = true,
                    pauseReason = PauseReason.USER,
                    status = SessionStatus.Paused(PauseReason.USER),
                )
                else -> state.copy(
                    isPaused = true,
                    pauseReason = PauseReason.USER,
                    status = if (live != null && live.direction == CallDirection.OUTGOING) {
                        SessionStatus.Pausing
                    } else {
                        state.status
                    },
                )
            }
        }
    }

    private fun handleResume() {
        if (!sessionActive) {
            stopSelf()
            return
        }
        if (stopRequested || !paused) return
        paused = false
        pauseReason = null
        manager.updateSessionState { state ->
            when (state.phase) {
                SessionPhase.PAUSED -> state.copy(
                    isPaused = false,
                    pauseReason = null,
                    status = SessionStatus.Resuming,
                )
                SessionPhase.CALL_ACTIVE -> state.copy(
                    isPaused = false,
                    pauseReason = null,
                    status = SessionStatus.CallActive(false),
                )
                else -> state.copy(isPaused = false, pauseReason = null)
            }
        }
    }

    private fun handleStop() {
        if (!sessionActive) {
            stopSelf()
            return
        }
        if (stopRequested) return
        stopRequested = true
        paused = false
        val live = manager.snapshot.value.call
        if (live != null &&
            live.direction == CallDirection.OUTGOING &&
            live.state != LiveCallState.DISCONNECTED &&
            live.state != LiveCallState.DISCONNECTING
        ) {
            stopEndedCurrentAttempt = true
            manager.endActiveCall(live.sequence)
        }
        manager.updateSessionState { state ->
            state.copy(isPaused = false, pauseReason = null, status = SessionStatus.Stopping)
        }
    }

    // ---------------------------------------------------------------------
    // State, history, cleanup
    // ---------------------------------------------------------------------

    private fun updateState(transform: (SessionUiState) -> SessionUiState) {
        manager.updateSessionState(transform)
    }

    private fun updateContactStatus(contactId: Long, status: ContactAttemptStatus) {
        manager.updateSessionState { state ->
            state.copy(contactStatuses = state.contactStatuses + (contactId to status))
        }
    }

    private fun withCounts(state: SessionUiState): SessionUiState = state.copy(
        completedCount = completedCount,
        answeredCount = answeredCount,
        noAnswerCount = noAnswerCount,
        failedCount = failedCount,
        cancelledCount = cancelledCount,
    )

    private fun publishCounts() {
        updateState { state -> withCounts(state) }
    }

    private fun finishedStatus(kind: FinishKind): SessionStatus.Finished =
        SessionStatus.Finished(
            kind = kind,
            completed = completedCount,
            total = manager.sessionState.value.total,
            answered = answeredCount,
            noAnswer = noAnswerCount,
            failed = failedCount,
            cancelled = cancelledCount,
        )

    private suspend fun recordHistory(
        contact: QueueContact,
        startedAt: Long,
        endedAt: Long,
        outcome: CallOutcome,
        talkSeconds: Int,
        ringSeconds: Int,
        reason: String?,
        note: String?,
    ) {
        try {
            historyRepository.record(
                CallHistoryEntry(
                    id = 0,
                    sessionId = sessionId,
                    contactName = contact.name,
                    phoneNumber = contact.phoneNumber,
                    startedAt = startedAt,
                    endedAt = endedAt,
                    outcome = outcome,
                    talkDurationSeconds = talkSeconds,
                    ringDurationSeconds = ringSeconds,
                    reason = reason,
                    note = note,
                    mode = contact.mode,
                ),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // History must never abort an active calling session.
        }
    }

    private fun finalizeSession(phase: SessionPhase, status: SessionStatus) {
        sessionActive = false
        val state = manager.sessionState.value
        val finalState = withCounts(state).copy(
            phase = phase,
            isRunning = false,
            isPaused = false,
            pauseReason = null,
            isCallActive = false,
            status = status,
            waitSecondsRemaining = 0,
            ringsDone = 0,
            ringsTarget = 0,
            callDurationSeconds = 0,
            currentIndex = if (phase == SessionPhase.COMPLETED) state.total else state.currentIndex,
            sessionId = sessionId,
        )
        manager.resetSessionState(finalState)
        CallNotificationHelper.cancelSession(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (sessionActive) {
            sessionActive = false
            manager.updateSessionState { state ->
                withCounts(state).copy(
                    phase = SessionPhase.STOPPED,
                    isRunning = false,
                    isPaused = false,
                    pauseReason = null,
                    isCallActive = false,
                    status = finishedStatus(FinishKind.INTERRUPTED),
                    waitSecondsRemaining = 0,
                )
            }
        }
        CallNotificationHelper.cancelSession(this)
        engineJob?.cancel()
        notificationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private enum class WaitResult { DONE, PAUSED, STOPPED }

    companion object {
        const val ACTION_START = "com.ranna.callingassistant.action.START_CALLING"
        const val ACTION_PAUSE = "com.ranna.callingassistant.action.PAUSE_CALLING"
        const val ACTION_RESUME = "com.ranna.callingassistant.action.RESUME_CALLING"
        const val ACTION_STOP = "com.ranna.callingassistant.action.STOP_CALLING"

        private const val EXTRA_QUEUE_JSON = "queue_json"
        private const val DIALING_GRACE_MS = 8_000L
        private const val CALL_ADD_TIMEOUT_MS = 12_000L
        private const val HANGUP_TIMEOUT_MS = 6_000L
        private const val ABSENT_GRACE_MS = 2_000L
        private const val FULL_RING_POLL_MS = 500L

        /** Last-resort guard so a network that never reports an end cannot stall the queue. */
        private const val FULL_SAFETY_CAP_MS = 15 * 60 * 1000L

        fun start(context: Context, queue: List<QueueContact>) {
            if (queue.isEmpty()) return
            val intent = Intent(context, RannaCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_QUEUE_JSON, encodeQueue(queue))
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) {
            runCatching {
                context.startService(Intent(context, RannaCallService::class.java).setAction(ACTION_PAUSE))
            }
        }

        fun resume(context: Context) {
            runCatching {
                context.startService(Intent(context, RannaCallService::class.java).setAction(ACTION_RESUME))
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, RannaCallService::class.java).setAction(ACTION_STOP))
            }
        }

        private fun encodeQueue(queue: List<QueueContact>): String {
            val array = JSONArray()
            for (contact in queue) {
                array.put(
                    JSONObject()
                        .put("id", contact.id)
                        .put("name", contact.name)
                        .put("number", contact.phoneNumber)
                        .put("mode", contact.mode.name),
                )
            }
            return array.toString()
        }

        private fun decodeQueue(json: String?): List<QueueContact> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val number = item.optString("number").trim()
                        if (number.isEmpty()) continue
                        add(
                            QueueContact(
                                id = item.optLong("id", 0L),
                                name = item.optString("name").trim().ifEmpty { number },
                                phoneNumber = number,
                                mode = CallingMode.fromName(item.optString("mode")),
                            ),
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
