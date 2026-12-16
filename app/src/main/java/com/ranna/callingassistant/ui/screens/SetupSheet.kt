package com.ranna.callingassistant.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.system.DeviceStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupSheet(
    deviceStatus: DeviceStatus,
    onDismiss: () -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onRequestContacts: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val s = LocalStrings.current
    val su = s.setup
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val completed = listOf(
        deviceStatus.hasPhonePermissions,
        deviceStatus.isDefaultDialer,
        deviceStatus.hasNotifications,
        deviceStatus.isIgnoringBatteryOptimizations,
    ).count { it }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = su.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = su.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (completed == 4) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    contentColor = if (completed == 4) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                ) {
                    Text(
                        text = "$completed / 4",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = su.close)
                }
            }

            Spacer(Modifier.height(14.dp))

            SetupStep(
                icon = Icons.Rounded.Call,
                title = su.step1Title,
                description = su.step1Desc,
                done = deviceStatus.hasPhonePermissions,
                doneLabel = su.step1Done,
                actionLabel = su.step1Action,
                onAction = onRequestPhonePermissions,
            )

            Spacer(Modifier.height(10.dp))

            SetupStep(
                icon = Icons.Rounded.PhoneAndroid,
                title = su.step2Title,
                description = su.step2Desc,
                done = deviceStatus.isDefaultDialer,
                doneLabel = su.step2Done,
                actionLabel = su.step2Action,
                onAction = onRequestDefaultDialer,
            )

            Spacer(Modifier.height(10.dp))

            SetupStep(
                icon = Icons.Rounded.Notifications,
                title = su.step3Title,
                description = su.step3Desc,
                done = deviceStatus.hasNotifications,
                doneLabel = su.step3Done,
                actionLabel = su.step3Action,
                onAction = onRequestNotifications,
            )

            Spacer(Modifier.height(10.dp))

            SetupStep(
                icon = Icons.Rounded.BatteryChargingFull,
                title = su.step4Title,
                description = su.step4Desc,
                done = deviceStatus.isIgnoringBatteryOptimizations,
                doneLabel = su.step4Done,
                actionLabel = su.step4Action,
                onAction = onRequestBatteryExemption,
                secondaryActionLabel = su.step4Secondary,
                onSecondaryAction = onOpenAppSettings,
            )

            Spacer(Modifier.height(10.dp))

            SetupStep(
                icon = Icons.Rounded.Contacts,
                title = su.step5Title,
                description = su.step5Desc,
                done = deviceStatus.hasReadContacts,
                doneLabel = su.step5Done,
                actionLabel = su.step5Action,
                onAction = onRequestContacts,
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(
                    text = su.whyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onOpenAppSettings) {
                    Text(su.openAppSettings)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(if (deviceStatus.canAutoCall) su.done else su.close)
                }
            }
        }
    }
}

@Composable
private fun SetupStep(
    icon: ImageVector,
    title: String,
    description: String,
    done: Boolean,
    doneLabel: String,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    val su = LocalStrings.current.setup
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (done) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (done) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    shape = CircleShape,
                    color = if (done) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    contentColor = if (done) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(21.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (done) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = doneLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = su.notSetUp,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    TextButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                if (!done) {
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}
