package com.ranna.callingassistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.util.PhoneNumbers

private enum class DialerError { ENTER_NUMBER, PLACE_FAILED, ACTIVE_CALL }

// ITU E.161 keypad letters stay in Latin script in both languages.
private val dialKeys = listOf(
    "1" to "",
    "2" to "ABC",
    "3" to "DEF",
    "4" to "GHI",
    "5" to "JKL",
    "6" to "MNO",
    "7" to "PQRS",
    "8" to "TUV",
    "9" to "WXYZ",
    "*" to "",
    "0" to "+",
    "#" to "",
)

@Composable
fun DialerSheet(
    initialNumber: String,
    canUseDirectCall: Boolean,
    hasActiveCall: Boolean,
    onDismiss: () -> Unit,
    onPlaceCall: (String) -> Boolean,
    onOpenSystemDialer: (String) -> Unit,
) {
    val s = LocalStrings.current
    val d = s.dialer
    var number by remember(initialNumber) { mutableStateOf(initialNumber) }
    var error by remember { mutableStateOf<DialerError?>(null) }

    val errorText = when (error) {
        DialerError.ENTER_NUMBER -> d.errorEnterFirst
        DialerError.PLACE_FAILED -> d.errorPlace
        DialerError.ACTIVE_CALL -> d.activeCall
        null -> null
    }

    fun appendKey(key: String) {
        if (number.length < 24) {
            number += key
            error = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = d.close)
                    }
                    Text(
                        text = d.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.size(48.dp))
                }

                Spacer(Modifier.weight(0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = number.ifEmpty { d.enterNumber },
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (number.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (number.isNotEmpty()) {
                                number = number.dropLast(1)
                                error = null
                            }
                        },
                        enabled = number.isNotEmpty(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = d.deleteLast)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorText ?: when {
                        hasActiveCall -> d.activeCall
                        !canUseDirectCall -> d.notDefault
                        else -> " "
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                )

                Spacer(Modifier.height(10.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    dialKeys.chunked(3).forEach { rowKeys ->
                        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                            rowKeys.forEach { (digit, letters) ->
                                Column(
                                    modifier = Modifier
                                        .size(74.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable { appendKey(digit) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = digit,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (letters.isNotEmpty()) {
                                        Text(
                                            text = letters,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(0.8f))

                Button(
                    onClick = {
                        val cleaned = PhoneNumbers.cleanForDial(number)
                        if (cleaned == null) {
                            error = DialerError.ENTER_NUMBER
                        } else if (hasActiveCall) {
                            error = DialerError.ACTIVE_CALL
                        } else if (canUseDirectCall) {
                            if (onPlaceCall(cleaned)) {
                                onDismiss()
                            } else {
                                error = DialerError.PLACE_FAILED
                            }
                        } else {
                            onOpenSystemDialer(cleaned)
                            onDismiss()
                        }
                    },
                    enabled = number.isNotEmpty() && !hasActiveCall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = if (canUseDirectCall) d.call else d.openPhoneApp,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
