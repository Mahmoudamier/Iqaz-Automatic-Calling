package com.ranna.callingassistant.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ranna.callingassistant.R
import com.ranna.callingassistant.domain.model.CallDirection
import com.ranna.callingassistant.domain.model.LiveCall
import com.ranna.callingassistant.domain.model.LiveCallState
import com.ranna.callingassistant.domain.model.SessionPhase
import com.ranna.callingassistant.domain.model.SessionUiState
import com.ranna.callingassistant.i18n.AppLocale
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.localized
import com.ranna.callingassistant.ui.InCallActivity
import com.ranna.callingassistant.ui.MainActivity

object CallNotificationHelper {
    const val CHANNEL_SESSION = "ranna_session"
    const val CHANNEL_CALLS = "ranna_calls"
    const val SESSION_NOTIFICATION_ID = 1001
    const val IN_CALL_NOTIFICATION_ID = 1002

    /**
     * Creates the channels using the current app language. Calling this again after a
     * language switch updates the channel names and descriptions in place.
     */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val strings = AppLocale.strings().notifications

        val sessionChannel = NotificationChannel(
            CHANNEL_SESSION,
            strings.channelSessionName,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.channelSessionDesc
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }

        // The system Telecom stack plays the incoming-call ringtone (Ranna does not
        // declare IN_CALL_SERVICE_RINGING), so this channel stays silent while still
        // allowing a high-priority full-screen incoming-call notification.
        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            strings.channelCallsName,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = strings.channelCallsDesc
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(sessionChannel)
        manager.createNotificationChannel(callsChannel)
    }

    fun buildSessionNotification(context: Context, state: SessionUiState): Notification {
        val app = AppLocale.strings()
        val s = app.notifications
        val contentIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (!state.currentName.isNullOrBlank()) {
            fmt(s.sessionTitleFormat, state.currentName, state.currentIndex, state.total)
        } else {
            s.sessionTitleFallback
        }
        val statusText = state.status.localized(app).ifBlank { s.sessionActiveFallback }
        val text = buildString {
            append(statusText)
            if (!state.currentNumber.isNullOrBlank() && state.currentNumber != state.currentName) {
                append(" · ${state.currentNumber}")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)

        if (state.total > 0) {
            builder.setProgress(state.total, state.completedCount.coerceIn(0, state.total), false)
        }

        if (state.phase == SessionPhase.CALL_ACTIVE) {
            builder.addAction(0, s.openCall, inCallPendingIntent(context, 21))
        }

        val pauseOrResume = if (state.isPaused) {
            NotificationCompat.Action(
                0,
                s.resume,
                servicePendingIntent(context, RannaCallService.ACTION_RESUME, 12),
            )
        } else {
            NotificationCompat.Action(
                0,
                s.pause,
                servicePendingIntent(context, RannaCallService.ACTION_PAUSE, 11),
            )
        }
        builder.addAction(pauseOrResume)
        builder.addAction(
            0,
            s.stop,
            servicePendingIntent(context, RannaCallService.ACTION_STOP, 13),
        )
        return builder.build()
    }

    fun notifySession(context: Context, state: SessionUiState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(SESSION_NOTIFICATION_ID, buildSessionNotification(context, state))
        }
    }

    fun cancelSession(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(SESSION_NOTIFICATION_ID) }
    }

    fun buildInCallNotification(context: Context, call: LiveCall): Notification {
        val s = AppLocale.strings().notifications
        val isIncomingRinging = call.direction == CallDirection.INCOMING && call.state == LiveCallState.RINGING
        val title = when {
            isIncomingRinging -> s.incomingCall
            call.state == LiveCallState.ACTIVE || call.state == LiveCallState.HOLDING -> s.callInProgress
            call.direction == CallDirection.INCOMING -> s.incomingCall
            else -> s.calling
        }
        val text = call.phoneNumber.ifBlank { s.unknownNumber }
        val intent = inCallPendingIntent(context, 20)

        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (isIncomingRinging) {
            builder.setFullScreenIntent(intent, true)
        }
        return builder.build()
    }

    fun notifyInCall(context: Context, call: LiveCall) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(IN_CALL_NOTIFICATION_ID, buildInCallNotification(context, call))
        }
    }

    fun cancelInCall(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(IN_CALL_NOTIFICATION_ID) }
    }

    private fun inCallPendingIntent(context: Context, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, InCallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun servicePendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
    ): PendingIntent = PendingIntent.getService(
        context,
        requestCode,
        Intent(context, RannaCallService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
