package com.ranna.callingassistant.ui

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ranna.callingassistant.RannaApplication
import com.ranna.callingassistant.domain.model.CallAudioState
import com.ranna.callingassistant.domain.model.CallDirection
import com.ranna.callingassistant.domain.model.LiveCall
import com.ranna.callingassistant.domain.model.LiveCallState
import com.ranna.callingassistant.i18n.AppLocale
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.service.CallSessionManager
import com.ranna.callingassistant.ui.components.ContactAvatar
import com.ranna.callingassistant.ui.components.RannaLogo
import com.ranna.callingassistant.ui.theme.RannaInCallBottom
import com.ranna.callingassistant.ui.theme.RannaInCallTop
import com.ranna.callingassistant.ui.theme.RannaMint
import com.ranna.callingassistant.ui.theme.RannaTheme
import com.ranna.callingassistant.util.TimeFormat
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    private val container by lazy { (application as RannaApplication).container }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        setContent {
            val language by container.observeLanguage().collectAsStateWithLifecycle(
                initialValue = AppLocale.language,
            )
            RannaTheme(language = language) {
                InCallRoute(
                    manager = container.callSessionManager,
                    lookupContactName = { number -> container.contactRepository.findNameByNumber(number) },
                )
            }
        }
    }
}

@Composable
private fun InCallRoute(
    manager: CallSessionManager,
    lookupContactName: suspend (String) -> String?,
) {
    val snapshot by manager.snapshot.collectAsStateWithLifecycle()
    val audio by manager.audioState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity

    val liveCall = snapshot.call
    val displayedCall = liveCall ?: snapshot.lastEnded
    val hasLiveCall = liveCall != null

    var contactName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(displayedCall?.phoneNumber) {
        val number = displayedCall?.phoneNumber.orEmpty()
        contactName = if (number.isBlank()) null else runCatching { lookupContactName(number) }.getOrNull()
    }

    // Leave a short moment on "Call ended" before closing the call screen.
    LaunchedEffect(hasLiveCall) {
        if (!hasLiveCall) {
            delay(900L)
            if (manager.snapshot.value.call == null) {
                activity?.finishAndRemoveTask()
            }
        }
    }

    var activeSinceElapsed by remember { mutableLongStateOf(0L) }
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(displayedCall?.sequence) {
        activeSinceElapsed = 0L
    }
    LaunchedEffect(displayedCall?.sequence, displayedCall?.state) {
        val state = displayedCall?.state
        if ((state == LiveCallState.ACTIVE || state == LiveCallState.HOLDING) && activeSinceElapsed == 0L) {
            activeSinceElapsed = SystemClock.elapsedRealtime()
        }
    }
    LaunchedEffect(displayedCall?.state) {
        val state = displayedCall?.state
        while (state == LiveCallState.ACTIVE || state == LiveCallState.HOLDING) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(500L)
        }
    }
    val durationSeconds = if (activeSinceElapsed > 0L &&
        (displayedCall?.state == LiveCallState.ACTIVE || displayedCall?.state == LiveCallState.HOLDING)
    ) {
        ((nowElapsed - activeSinceElapsed) / 1000L).toInt().coerceAtLeast(0)
    } else {
        0
    }

    BackHandler {
        if (hasLiveCall) {
            activity?.moveTaskToBack(true)
        } else {
            activity?.finish()
        }
    }

    InCallContent(
        call = displayedCall,
        contactName = contactName,
        durationSeconds = durationSeconds,
        audio = audio,
        onAnswer = { manager.answerActiveCall() },
        onDecline = { manager.rejectActiveCall() },
        onEndCall = { manager.endActiveCall() },
        onToggleMute = { manager.setMuted(!audio.isMuted) },
        onToggleSpeaker = { manager.setSpeakerOn(!audio.isSpeakerOn) },
    )
}

@Composable
private fun InCallContent(
    call: LiveCall?,
    contactName: String?,
    durationSeconds: Int,
    audio: CallAudioState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
) {
    val s = LocalStrings.current
    val ic = s.inCall
    val isIncoming = call?.direction == CallDirection.INCOMING
    val number = call?.phoneNumber.orEmpty().ifBlank { s.common.unknownNumber }
    val title = contactName?.takeIf { it.isNotBlank() } ?: number
    val subtitle = if (contactName != null && call?.phoneNumber?.isNotBlank() == true) number else null
    val state = call?.state

    val statusText = when (state) {
        LiveCallState.RINGING -> if (isIncoming) ic.incomingCall else ic.ringing
        LiveCallState.DIALING, LiveCallState.NEW, LiveCallState.CONNECTING ->
            if (isIncoming) ic.incomingCall else ic.calling
        LiveCallState.ACTIVE -> TimeFormat.formatDuration(durationSeconds)
        LiveCallState.HOLDING -> fmt(ic.onHold, TimeFormat.formatDuration(durationSeconds))
        LiveCallState.DISCONNECTING -> ic.endingCall
        LiveCallState.DISCONNECTED -> ic.callEnded
        LiveCallState.OTHER -> if (isIncoming) ic.incomingCall else ic.connecting
        null -> ic.callEnded
    }
    val showSpeakerStatus = state != null &&
        state != LiveCallState.DISCONNECTED &&
        state != LiveCallState.DISCONNECTING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RannaInCallTop, RannaInCallBottom))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RannaLogo(size = 34.dp)
                Spacer(Modifier.width(9.dp))
                Text(
                    text = s.common.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    contentColor = RannaMint,
                ) {
                    Text(
                        text = if (isIncoming) ic.incomingBadge else ic.rannaCallBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                ContactAvatar(name = title, size = 94.dp)
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = RannaMint,
                fontWeight = FontWeight.SemiBold,
            )

            if (showSpeakerStatus) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = if (audio.isSpeakerOn) {
                        RannaMint.copy(alpha = 0.18f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    },
                    contentColor = if (audio.isSpeakerOn) RannaMint else Color.White.copy(alpha = 0.78f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (audio.isSpeakerOn) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (audio.isSpeakerOn) ic.speakerOn else ic.earpiece,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            when {
                isIncoming && state == LiveCallState.RINGING -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(56.dp)) {
                        CallCircleButton(
                            icon = Icons.Rounded.CallEnd,
                            contentDescription = ic.declineDesc,
                            label = ic.decline,
                            containerColor = Color(0xFFE5484D),
                            contentColor = Color.White,
                            onClick = onDecline,
                        )
                        CallCircleButton(
                            icon = Icons.Rounded.Call,
                            contentDescription = ic.answerDesc,
                            label = ic.answer,
                            containerColor = Color(0xFF2FBF71),
                            contentColor = Color.White,
                            onClick = onAnswer,
                        )
                    }
                }

                state == LiveCallState.ACTIVE || state == LiveCallState.HOLDING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(26.dp),
                    ) {
                        CallToggleButton(
                            icon = if (audio.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (audio.isMuted) ic.unmuteDesc else ic.muteDesc,
                            label = if (audio.isMuted) ic.unmute else ic.mute,
                            active = audio.isMuted,
                            onClick = onToggleMute,
                        )
                        CallCircleButton(
                            icon = Icons.Rounded.CallEnd,
                            contentDescription = ic.endCall,
                            label = ic.end,
                            containerColor = Color(0xFFE5484D),
                            contentColor = Color.White,
                            size = 76.dp,
                            onClick = onEndCall,
                        )
                        CallToggleButton(
                            icon = if (audio.isSpeakerOn) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (audio.isSpeakerOn) ic.speakerOnDesc else ic.speakerOffDesc,
                            label = ic.speakerLabel,
                            active = audio.isSpeakerOn,
                            onClick = onToggleSpeaker,
                        )
                    }
                }

                state != LiveCallState.DISCONNECTED && state != LiveCallState.DISCONNECTING -> {
                    CallCircleButton(
                        icon = Icons.Rounded.CallEnd,
                        contentDescription = ic.endCall,
                        label = ic.endCall,
                        containerColor = Color(0xFFE5484D),
                        contentColor = Color.White,
                        onClick = onEndCall,
                    )
                }

                else -> {
                    Text(
                        text = ic.closing,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun CallCircleButton(
    icon: ImageVector,
    contentDescription: String,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    size: Dp = 72.dp,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = Modifier.size(size),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(size * 0.42f),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.86f),
        )
    }
}

@Composable
private fun CallToggleButton(
    icon: ImageVector,
    contentDescription: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) RannaMint else Color.White.copy(alpha = 0.12f),
            contentColor = if (active) Color(0xFF063E35) else Color.White,
            modifier = Modifier.size(62.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.82f),
        )
    }
}
