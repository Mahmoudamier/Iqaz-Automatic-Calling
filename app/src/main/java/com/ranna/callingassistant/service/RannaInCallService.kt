package com.ranna.callingassistant.service

import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import androidx.annotation.RequiresApi
import com.ranna.callingassistant.RannaApplication
import com.ranna.callingassistant.domain.model.LiveCallState
import com.ranna.callingassistant.ui.InCallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Bound by Android Telecom while Ranna holds the default phone app role.
 * It observes every call, feeds [CallSessionManager], keeps the in-call
 * notification in sync, and brings up Ranna's call screen.
 */
class RannaInCallService : InCallService() {

    private val manager by lazy {
        (application as RannaApplication).container.callSessionManager
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        manager.attachInCallService(this)

        serviceScope.launch {
            manager.snapshot.collect { snapshot ->
                val call = snapshot.call
                if (call != null && call.state != LiveCallState.DISCONNECTED) {
                    CallNotificationHelper.notifyInCall(this@RannaInCallService, call)
                } else {
                    CallNotificationHelper.cancelInCall(this@RannaInCallService)
                }
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        manager.onInCallAdded(call)
        startInCallActivity()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        manager.onInCallRemoved(call)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(endpoint: CallEndpoint) {
        super.onCallEndpointChanged(endpoint)
        manager.onEndpointChanged(endpoint)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onAvailableCallEndpointsChanged(endpoints: MutableList<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(endpoints)
        manager.onAvailableEndpointsChanged(endpoints)
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        manager.updateMuteState(isMuted)
    }

    /**
     * Audio-route callbacks are deprecated on API 34+ (CallEndpoint is used
     * there). They remain the only public audio API on Android 10-13.
     */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.updateAudioStateLegacy(audioState)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        manager.detachInCallService(this)
        super.onDestroy()
    }

    private fun startInCallActivity() {
        val intent = Intent(this, InCallActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP,
            )
        }
        runCatching { startActivity(intent) }
    }
}
