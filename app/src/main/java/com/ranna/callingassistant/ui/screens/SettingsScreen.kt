package com.ranna.callingassistant.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ranna.callingassistant.BuildConfig
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.missingCoreLabels
import com.ranna.callingassistant.i18n.missingRecommendedLabels
import com.ranna.callingassistant.system.DeviceStatus
import com.ranna.callingassistant.ui.components.NumberStepper
import com.ranna.callingassistant.ui.components.RannaLogo
import com.ranna.callingassistant.ui.components.RannaSwitchRow
import com.ranna.callingassistant.ui.components.SectionHeader

@Composable
fun SettingsScreen(
    settings: CallSettings,
    language: AppLanguage,
    sessionRunning: Boolean,
    deviceStatus: DeviceStatus,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetRings: (Int) -> Unit,
    onSetDelaySeconds: (Int) -> Unit,
    onSetRingCycleSeconds: (Int) -> Unit,
    onSetSkipUnansweredOrFailed: (Boolean) -> Unit,
    onSetAutoContinueAfterAnswer: (Boolean) -> Unit,
    onSetAutoSpeakerphone: (Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    onResetSettings: () -> Unit,
    contentPadding: PaddingValues,
) {
    val s = LocalStrings.current
    val ss = s.settings
    var showResetDialog by remember { mutableStateOf(false) }

    val completedSteps = listOf(
        deviceStatus.hasPhonePermissions,
        deviceStatus.isDefaultDialer,
        deviceStatus.hasNotifications,
        deviceStatus.isIgnoringBatteryOptimizations,
    ).count { it }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "settings_title") {
            SectionHeader(
                title = ss.title,
                subtitle = ss.subtitle,
            )
        }

        // -----------------------------------------------------------------
        // Language — can be changed at any time, even during a session
        // -----------------------------------------------------------------
        item(key = "language") {
            Column {
                SectionLabel(ss.languageSection)
                SettingsCard {
                    Text(
                        text = ss.languageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = ss.languageSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GroupChoice(
                            label = ss.languageEnglish,
                            selected = language == AppLanguage.ENGLISH,
                            enabled = true,
                            onClick = { onSetLanguage(AppLanguage.ENGLISH) },
                            modifier = Modifier.weight(1f),
                        )
                        GroupChoice(
                            label = ss.languageArabic,
                            selected = language == AppLanguage.ARABIC,
                            enabled = true,
                            onClick = { onSetLanguage(AppLanguage.ARABIC) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // -----------------------------------------------------------------
        // Short Ringing group
        // -----------------------------------------------------------------
        item(key = "rhythm") {
            Column {
                SectionLabel(ss.rhythmSection)
                SettingsCard {
                    Text(
                        text = ss.ringsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = ss.ringsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CallSettings.SHORT_RING_OPTIONS.forEach { option ->
                            GroupChoice(
                                label = fmt(ss.ringOption, option),
                                selected = settings.rings == option,
                                enabled = !sessionRunning,
                                onClick = { onSetRings(option) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    NumberStepper(
                        title = ss.delayTitle,
                        subtitle = ss.delaySubtitle,
                        valueLabel = fmt(ss.delayValue, settings.delaySeconds),
                        canDecrease = settings.delaySeconds > CallSettings.MIN_DELAY_SECONDS,
                        canIncrease = settings.delaySeconds < CallSettings.MAX_DELAY_SECONDS,
                        onDecrease = { onSetDelaySeconds(settings.delaySeconds - 1) },
                        onIncrease = { onSetDelaySeconds(settings.delaySeconds + 1) },
                        enabled = !sessionRunning,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NumberStepper(
                        title = ss.ringCycleTitle,
                        subtitle = ss.ringCycleSubtitle,
                        valueLabel = fmt(ss.ringCycleValue, settings.ringCycleSeconds),
                        canDecrease = settings.ringCycleSeconds > CallSettings.MIN_RING_CYCLE_SECONDS,
                        canIncrease = settings.ringCycleSeconds < CallSettings.MAX_RING_CYCLE_SECONDS,
                        onDecrease = { onSetRingCycleSeconds(settings.ringCycleSeconds - 1) },
                        onIncrease = { onSetRingCycleSeconds(settings.ringCycleSeconds + 1) },
                        enabled = !sessionRunning,
                    )
                    Spacer(Modifier.height(8.dp))
                    InfoNote(
                        text = fmt(
                            ss.estimateNote,
                            settings.rings,
                            settings.ringCycleSeconds,
                            settings.estimatedRingSeconds,
                        ),
                        background = MaterialTheme.colorScheme.primaryContainer,
                        foreground = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                    InfoNote(
                        text = ss.fullModeInfo,
                        background = MaterialTheme.colorScheme.secondaryContainer,
                        foreground = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                if (sessionRunning) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = ss.locked,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }

        // -----------------------------------------------------------------
        // Automation & audio
        // -----------------------------------------------------------------
        item(key = "rules") {
            Column {
                SectionLabel(ss.rulesSection)
                SettingsCard {
                    RannaSwitchRow(
                        title = ss.speakerTitle,
                        subtitle = ss.speakerSubtitle,
                        checked = settings.autoSpeakerphone,
                        onCheckedChange = onSetAutoSpeakerphone,
                        enabled = !sessionRunning,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RannaSwitchRow(
                        title = ss.continueTitle,
                        subtitle = ss.continueSubtitle,
                        checked = settings.autoContinueAfterAnswer,
                        onCheckedChange = onSetAutoContinueAfterAnswer,
                        enabled = !sessionRunning,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    RannaSwitchRow(
                        title = ss.skipTitle,
                        subtitle = ss.skipSubtitle,
                        checked = settings.skipUnansweredOrFailed,
                        onCheckedChange = onSetSkipUnansweredOrFailed,
                        enabled = !sessionRunning,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ss.noteAnsweredNeverEnded,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // -----------------------------------------------------------------
        // Setup & permissions
        // -----------------------------------------------------------------
        item(key = "setup") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenSetup),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (completedSteps == 4) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = if (completedSteps == 4) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ss.setupTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (completedSteps == 4) {
                                ss.setupComplete
                            } else {
                                fmt(
                                    ss.setupProgress,
                                    completedSteps,
                                    (deviceStatus.missingCoreLabels(s) + deviceStatus.missingRecommendedLabels(s))
                                        .joinToString(", "),
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = s.common.openSetup,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // -----------------------------------------------------------------
        // How ring counting works
        // -----------------------------------------------------------------
        item(key = "how_it_works") {
            Column {
                SectionLabel(ss.howSection)
                SettingsCard {
                    Text(
                        text = ss.howIntro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(10.dp))
                    BulletLine(ss.howBullet1)
                    BulletLine(ss.howBullet2)
                    BulletLine(ss.howBullet3)
                    BulletLine(ss.howBullet4)
                    BulletLine(ss.howBullet5)
                }
            }
        }

        // -----------------------------------------------------------------
        // About
        // -----------------------------------------------------------------
        item(key = "about") {
            Column {
                SectionLabel(ss.aboutSection)
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RannaLogo(size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.common.appName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = fmt(s.common.versionFormat, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = ss.privacyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = { showResetDialog = true },
                        enabled = !sessionRunning,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                    ) {
                        Text(ss.resetButton)
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(ss.resetDialogTitle) },
            text = { Text(ss.resetDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetSettings()
                    },
                ) {
                    Text(ss.resetConfirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(s.common.cancel) }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            content = content,
        )
    }
}

@Composable
private fun InfoNote(
    text: String,
    background: androidx.compose.ui.graphics.Color,
    foreground: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = background,
        contentColor = foreground,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun BulletLine(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            content = {},
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
