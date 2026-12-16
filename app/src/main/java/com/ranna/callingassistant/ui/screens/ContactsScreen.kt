package com.ranna.callingassistant.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.ContactAttemptStatus
import com.ranna.callingassistant.domain.model.PhoneContact
import com.ranna.callingassistant.domain.model.SessionPhase
import com.ranna.callingassistant.domain.model.SessionStatus
import com.ranna.callingassistant.domain.model.SessionUiState
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.localized
import com.ranna.callingassistant.i18n.localizedStatus
import com.ranna.callingassistant.i18n.missingCoreLabels
import com.ranna.callingassistant.i18n.missingRecommendedLabels
import com.ranna.callingassistant.ui.MainUiState
import com.ranna.callingassistant.ui.components.ContactAvatar
import com.ranna.callingassistant.ui.components.SectionHeader
import com.ranna.callingassistant.util.TimeFormat
import java.time.LocalDate

private enum class AddError { REQUIRED, INVALID, DUPLICATE }

@Composable
fun ContactsScreen(
    state: MainUiState,
    onToggleContact: (Long, Boolean) -> Unit,
    onSetGroupSelected: (CallingMode, Boolean) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onMoveContactToGroup: (Long, CallingMode) -> Unit,
    onMoveContact: (Long, Boolean) -> Unit,
    onAddContact: (String, String, CallingMode, (AddContactResult) -> Unit) -> Unit,
    onLoadPhoneContacts: () -> Unit,
    onImportPhoneContacts: (List<PhoneContact>, CallingMode, () -> Unit) -> Unit,
    onResetImport: () -> Unit,
    onRefreshStatus: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenSetup: () -> Unit,
    onStart: () -> Unit,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onViewHistory: () -> Unit,
    contentPadding: PaddingValues,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    val locked = state.session.isRunning

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var addTargetMode by rememberSaveable { mutableStateOf(CallingMode.SHORT) }
    var showImportSheet by rememberSaveable { mutableStateOf(false) }
    var importTargetMode by rememberSaveable { mutableStateOf(CallingMode.SHORT) }
    var pendingDelete by remember { mutableStateOf<Contact?>(null) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onRefreshStatus()
            onLoadPhoneContacts()
            showImportSheet = true
        } else {
            onShowMessage(cs.contactsPermissionDenied)
        }
    }

    fun requestImport(mode: CallingMode) {
        importTargetMode = mode
        if (state.deviceStatus.hasReadContacts) {
            onLoadPhoneContacts()
            showImportSheet = true
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    fun openAddDialog(mode: CallingMode) {
        addTargetMode = mode
        showAddDialog = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!state.deviceStatus.isFullySetUp) {
            item(key = "setup_banner") {
                SetupBanner(
                    canAutoCall = state.deviceStatus.canAutoCall,
                    labels = state.deviceStatus.missingCoreLabels(s) +
                        state.deviceStatus.missingRecommendedLabels(s),
                    onClick = onOpenSetup,
                )
            }
        }

        item(key = "session_card") {
            if (state.session.isRunning) {
                ActiveSessionCard(
                    session = state.session,
                    settings = state.settings,
                    speakerOn = state.audio.isSpeakerOn,
                    canToggleSpeaker = state.liveCall != null,
                    onTogglePause = onTogglePause,
                    onStop = onStop,
                    onToggleSpeaker = onToggleSpeaker,
                )
            } else {
                IdleHeroCard(
                    selectedCount = state.selectedCount,
                    fullSelectedCount = state.selectedCountIn(CallingMode.FULL),
                    settings = state.settings,
                    ready = state.deviceStatus.canAutoCall,
                    lastSession = state.session,
                    onStart = onStart,
                    onOpenSetup = onOpenSetup,
                )
            }
        }

        item(key = "today_card") {
            TodayCard(history = state.history, onViewHistory = onViewHistory)
        }

        item(key = "contacts_actions") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { requestImport(CallingMode.SHORT) },
                        enabled = !locked,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(cs.importFromPhone, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { openAddDialog(CallingMode.SHORT) },
                        enabled = !locked,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(cs.addManually, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (locked) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = cs.listLocked,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // -----------------------------------------------------------------
        // Group 1: Short Ringing (3–4 rings)
        // -----------------------------------------------------------------
        item(key = "group_short_header") {
            GroupHeader(
                mode = CallingMode.SHORT,
                title = cs.groupShortTitle,
                badge = cs.groupShortBadge,
                subtitle = fmt(cs.groupShortSubtitle, state.settings.rings),
                contacts = state.shortContacts,
                selectedCount = state.selectedCountIn(CallingMode.SHORT),
                enabled = !locked,
                onSetSelected = { selected -> onSetGroupSelected(CallingMode.SHORT, selected) },
            )
        }
        val shortContacts = state.shortContacts
        if (shortContacts.isEmpty()) {
            item(key = "group_short_empty") {
                GroupEmptyState(
                    mode = CallingMode.SHORT,
                    enabled = !locked,
                    onAdd = { openAddDialog(CallingMode.SHORT) },
                    onImport = { requestImport(CallingMode.SHORT) },
                )
            }
        } else {
            itemsIndexed(shortContacts, key = { _, contact -> "short_${contact.id}" }) { index, contact ->
                ContactRow(
                    contact = contact,
                    rings = state.settings.rings,
                    status = state.session.contactStatuses[contact.id],
                    enabled = !locked,
                    canMoveUp = index > 0,
                    canMoveDown = index < shortContacts.lastIndex,
                    onToggle = { selected -> onToggleContact(contact.id, selected) },
                    onMoveToGroup = { onMoveContactToGroup(contact.id, CallingMode.FULL) },
                    onMoveUp = { onMoveContact(contact.id, true) },
                    onMoveDown = { onMoveContact(contact.id, false) },
                    onDelete = { pendingDelete = contact },
                )
            }
        }

        // -----------------------------------------------------------------
        // Group 2: Full Ringing
        // -----------------------------------------------------------------
        item(key = "group_full_header") {
            GroupHeader(
                mode = CallingMode.FULL,
                title = cs.groupFullTitle,
                badge = cs.groupFullBadge,
                subtitle = cs.groupFullSubtitle,
                contacts = state.fullContacts,
                selectedCount = state.selectedCountIn(CallingMode.FULL),
                enabled = !locked,
                onSetSelected = { selected -> onSetGroupSelected(CallingMode.FULL, selected) },
            )
        }
        val fullContacts = state.fullContacts
        if (fullContacts.isEmpty()) {
            item(key = "group_full_empty") {
                GroupEmptyState(
                    mode = CallingMode.FULL,
                    enabled = !locked,
                    onAdd = { openAddDialog(CallingMode.FULL) },
                    onImport = { requestImport(CallingMode.FULL) },
                )
            }
        } else {
            itemsIndexed(fullContacts, key = { _, contact -> "full_${contact.id}" }) { index, contact ->
                ContactRow(
                    contact = contact,
                    rings = state.settings.rings,
                    status = state.session.contactStatuses[contact.id],
                    enabled = !locked,
                    canMoveUp = index > 0,
                    canMoveDown = index < fullContacts.lastIndex,
                    onToggle = { selected -> onToggleContact(contact.id, selected) },
                    onMoveToGroup = { onMoveContactToGroup(contact.id, CallingMode.SHORT) },
                    onMoveUp = { onMoveContact(contact.id, true) },
                    onMoveDown = { onMoveContact(contact.id, false) },
                    onDelete = { pendingDelete = contact },
                )
            }
        }
    }

    if (showAddDialog) {
        AddContactDialog(
            initialMode = addTargetMode,
            onDismiss = { showAddDialog = false },
            onAdd = onAddContact,
        )
    }

    pendingDelete?.let { contact ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(cs.removeDialogTitle) },
            text = { Text(fmt(cs.removeDialogBody, contact.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteContact(contact.id)
                        pendingDelete = null
                    },
                ) {
                    Text(s.common.remove, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(s.common.cancel) }
            },
        )
    }

    if (showImportSheet) {
        ImportContactsSheet(
            phoneContacts = state.phoneContacts,
            isLoading = state.importLoading,
            error = state.importError,
            initialMode = importTargetMode,
            onDismiss = {
                showImportSheet = false
                onResetImport()
            },
            onRetry = onLoadPhoneContacts,
            onImport = { selected, mode ->
                onImportPhoneContacts(selected, mode) {
                    showImportSheet = false
                    onResetImport()
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Header & empty state
// ---------------------------------------------------------------------------

@Composable
private fun GroupHeader(
    mode: CallingMode,
    title: String,
    badge: String,
    subtitle: String,
    contacts: List<Contact>,
    selectedCount: Int,
    enabled: Boolean,
    onSetSelected: (Boolean) -> Unit,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    val allSelected = contacts.isNotEmpty() && selectedCount == contacts.size
    val accentContainer = if (mode == CallingMode.SHORT) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val accentOnContainer = if (mode == CallingMode.SHORT) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accentContainer,
                    contentColor = accentOnContainer,
                ) {
                    Icon(
                        imageVector = if (mode == CallingMode.SHORT) Icons.Rounded.Timer else Icons.Rounded.AllInclusive,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(21.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = fmt(cs.groupCount, selectedCount, contacts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (contacts.isNotEmpty()) {
                    TextButton(
                        onClick = { onSetSelected(!allSelected) },
                        enabled = enabled,
                    ) {
                        Text(if (allSelected) cs.clearGroup else cs.selectGroup, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentContainer,
                    contentColor = accentOnContainer,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GroupEmptyState(
    mode: CallingMode,
    enabled: Boolean,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val cs = LocalStrings.current.contacts
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = if (mode == CallingMode.SHORT) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (mode == CallingMode.SHORT) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            ) {
                Icon(
                    imageVector = if (mode == CallingMode.SHORT) Icons.Rounded.Timer else Icons.Rounded.AllInclusive,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(13.dp)
                        .size(24.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = cs.groupEmptyTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = cs.groupEmptyMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onImport,
                    enabled = enabled,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(cs.importFromPhone, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onAdd,
                    enabled = enabled,
                    shape = RoundedCornerShape(13.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(cs.addManually, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SetupBanner(
    canAutoCall: Boolean,
    labels: List<String>,
    onClick: () -> Unit,
) {
    val cs = LocalStrings.current.contacts
    val s = LocalStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (canAutoCall) cs.setupBannerImprove else cs.setupBannerFinish,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (canAutoCall) {
                        fmt(cs.setupBannerRecommended, labels.joinToString(", "))
                    } else {
                        fmt(cs.setupBannerNeeded, labels.joinToString(", "))
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = s.common.openSetup, modifier = Modifier.size(22.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Session cards
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleHeroCard(
    selectedCount: Int,
    fullSelectedCount: Int,
    settings: CallSettings,
    ready: Boolean,
    lastSession: SessionUiState,
    onStart: () -> Unit,
    onOpenSetup: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.98f, size.height * 0.02f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.38f,
                    center = Offset(size.width * 0.08f, size.height * 0.98f),
                )
            }
            Column(modifier = Modifier.padding(22.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        text = cs.heroTag,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (selectedCount == 0) {
                        cs.heroNoContacts
                    } else {
                        fmt(cs.heroReadyCount, selectedCount)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = fmt(cs.heroDescription, settings.rings, settings.delaySeconds),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                )
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroChip(fmt(cs.heroChipShortRings, settings.rings))
                    HeroChip(fmt(cs.heroChipFullCount, fullSelectedCount))
                    HeroChip(fmt(cs.heroChipDelay, settings.delaySeconds))
                    HeroChip(if (settings.autoSpeakerphone) cs.heroChipSpeakerOn else cs.heroChipSpeakerOff)
                    HeroChip(
                        if (settings.autoContinueAfterAnswer) {
                            cs.heroChipAutoContinue
                        } else {
                            cs.heroChipAskAfterAnswer
                        },
                    )
                }
                if (lastSession.hasSummary) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = when (lastSession.phase) {
                                    SessionPhase.COMPLETED -> cs.lastSessionFinished
                                    SessionPhase.ERROR -> cs.lastSessionIssue
                                    else -> cs.lastSessionStopped
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = lastSession.localizedStatus(s),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { if (ready) onStart() else onOpenSetup() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onPrimary,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (ready) cs.startCalling else cs.setUpToStart,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        !ready -> cs.hintSetup
                        selectedCount == 0 -> cs.hintSelect
                        else -> cs.hintRunning
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionCard(
    session: SessionUiState,
    settings: CallSettings,
    speakerOn: Boolean,
    canToggleSpeaker: Boolean,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onToggleSpeaker: () -> Unit,
) {
    val s = LocalStrings.current
    val ss = s.session
    val paused = session.isPaused
    val ringing = session.status as? SessionStatus.Ringing
    val modeLabel = session.currentMode?.let { mode ->
        if (mode == CallingMode.SHORT) {
            fmt(ss.modeShortLabel, session.ringsTarget.takeIf { it > 0 } ?: settings.rings)
        } else {
            ss.modeFullLabel
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (paused) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            },
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SessionBadge(session)
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${session.currentIndex.coerceIn(1, session.total.coerceAtLeast(1))} / ${session.total}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContactAvatar(name = session.currentName ?: s.common.appName, size = 56.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.currentName ?: s.common.genericContact,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!session.currentNumber.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = session.currentNumber.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (modeLabel != null) {
                        Spacer(Modifier.height(5.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (session.currentMode == CallingMode.FULL) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (session.currentMode == CallingMode.FULL) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        ) {
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = session.localizedStatus(s),
                style = MaterialTheme.typography.bodyLarge,
                color = if (paused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (paused) FontWeight.SemiBold else FontWeight.Normal,
            )

            if (ringing != null && ringing.mode == CallingMode.SHORT) {
                Spacer(Modifier.height(12.dp))
                RingProgress(
                    ringsDone = ringing.ringsDone,
                    ringsTarget = ringing.ringsTarget,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = fmt(
                        ss.estimatedRing,
                        ringing.ringsDone.coerceIn(1, ringing.ringsTarget.coerceAtLeast(1)),
                        ringing.ringsTarget.coerceAtLeast(1),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (session.phase == SessionPhase.WAITING) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = {
                        val total = session.total.coerceAtLeast(1)
                        session.completedCount.toFloat() / total
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CountChip(fmt(ss.countAnswered, session.answeredCount), MaterialTheme.colorScheme.primary)
                CountChip(fmt(ss.countNoAnswer, session.noAnswerCount), MaterialTheme.colorScheme.tertiary)
                if (session.failedCount > 0) {
                    CountChip(fmt(ss.countFailed, session.failedCount), MaterialTheme.colorScheme.error)
                }
                if (session.cancelledCount > 0) {
                    CountChip(fmt(ss.countCancelled, session.cancelledCount), MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (paused) ss.resumeButton else ss.pauseButton,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = ss.stopButton,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = canToggleSpeaker, onClick = onToggleSpeaker),
                shape = RoundedCornerShape(16.dp),
                color = if (speakerOn) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (speakerOn) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = if (canToggleSpeaker) 1f else 0.5f)
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (speakerOn) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = ss.toggleSpeaker,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (speakerOn) ss.speakerChipOn else ss.speakerChipOff,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (session.phase == SessionPhase.CALL_ACTIVE) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (paused) ss.answeredPausedNote else ss.answeredActiveNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SessionBadge(session: SessionUiState) {
    val ss = LocalStrings.current.session
    val paused = session.isPaused
    val label = when {
        session.phase == SessionPhase.CALL_ACTIVE && paused -> ss.badgeOnCallPaused
        session.phase == SessionPhase.CALL_ACTIVE -> ss.badgeOnCall
        session.phase == SessionPhase.PAUSED -> ss.badgePaused
        session.phase == SessionPhase.WAITING -> ss.badgeNextUp
        else -> ss.badgeLive
    }
    val background = if (paused) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val foreground = if (paused) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(shape = CircleShape, color = background, contentColor = foreground) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(foreground, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun RingProgress(ringsDone: Int, ringsTarget: Int) {
    val target = ringsTarget.coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(target) { index ->
            val active = index < ringsDone
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp),
                shape = CircleShape,
                color = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                content = {},
            )
        }
    }
}

@Composable
private fun CountChip(text: String, dotColor: Color) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape),
            )
            Spacer(Modifier.width(5.dp))
            Text(text = text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

// ---------------------------------------------------------------------------
// Today summary
// ---------------------------------------------------------------------------

@Composable
private fun TodayCard(
    history: List<CallHistoryEntry>,
    onViewHistory: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    val today = remember { LocalDate.now() }
    val entries = remember(history, today) {
        history.filter { TimeFormat.dateOf(it.startedAt) == today }
    }
    val answered = entries.count { it.outcome == CallOutcome.ANSWERED }
    val noAnswer = entries.count { it.outcome == CallOutcome.NO_ANSWER }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cs.todayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (entries.isEmpty()) {
                        cs.todayEmpty
                    } else {
                        fmt(cs.todaySummary, entries.size, answered, noAnswer)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onViewHistory) {
                Text(cs.viewHistory, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Contact row
// ---------------------------------------------------------------------------

@Composable
private fun ContactRow(
    contact: Contact,
    rings: Int,
    status: ContactAttemptStatus?,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: (Boolean) -> Unit,
    onMoveToGroup: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    val selected = contact.isSelected
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled) { onToggle(!selected) },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = onToggle,
                enabled = enabled,
            )
            ContactAvatar(name = contact.name, size = 44.dp)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    ModeBadge(
                        mode = contact.mode,
                        shortLabel = fmt(cs.badgeShortFormat, rings),
                        fullLabel = cs.badgeFull,
                    )
                }
                if (status != null) {
                    Spacer(Modifier.height(6.dp))
                    StatusChip(status)
                }
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = cs.moreActions,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (contact.mode == CallingMode.SHORT) cs.moveToFull else cs.moveToShort) },
                        leadingIcon = {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        onClick = {
                            menuOpen = false
                            onMoveToGroup()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(cs.moveUp) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        enabled = canMoveUp,
                        onClick = {
                            menuOpen = false
                            onMoveUp()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(cs.moveDown) },
                        leadingIcon = {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(20.dp))
                        },
                        enabled = canMoveDown,
                        onClick = {
                            menuOpen = false
                            onMoveDown()
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text(s.common.remove, color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeBadge(
    mode: CallingMode,
    shortLabel: String,
    fullLabel: String,
) {
    Surface(
        shape = CircleShape,
        color = if (mode == CallingMode.SHORT) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        },
        contentColor = if (mode == CallingMode.SHORT) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
    ) {
        Text(
            text = if (mode == CallingMode.SHORT) shortLabel else fullLabel,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun StatusChip(status: ContactAttemptStatus) {
    val s = LocalStrings.current
    val (background, foreground) = when (status) {
        ContactAttemptStatus.QUEUED ->
            MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurfaceVariant
        ContactAttemptStatus.IN_PROGRESS ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ContactAttemptStatus.ANSWERED ->
            MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        ContactAttemptStatus.NO_ANSWER ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ContactAttemptStatus.FAILED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ContactAttemptStatus.CANCELLED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = CircleShape, color = background, contentColor = foreground) {
        Text(
            text = status.localized(s),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Add contact dialog
// ---------------------------------------------------------------------------

@Composable
private fun AddContactDialog(
    initialMode: CallingMode,
    onDismiss: () -> Unit,
    onAdd: (String, String, CallingMode, (AddContactResult) -> Unit) -> Unit,
) {
    val s = LocalStrings.current
    val cs = s.contacts
    var name by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var error by rememberSaveable { mutableStateOf<AddError?>(null) }
    var saving by remember { mutableStateOf(false) }

    val errorText = when (error) {
        AddError.REQUIRED -> cs.errorEnterNumber
        AddError.INVALID -> cs.errorInvalidNumber
        AddError.DUPLICATE -> cs.errorDuplicate
        null -> null
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(cs.addDialogTitle) },
        text = {
            Column {
                Text(
                    text = cs.addDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text(cs.nameLabel) },
                    singleLine = true,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = number,
                    onValueChange = {
                        number = it
                        error = null
                    },
                    label = { Text(cs.numberLabel) },
                    placeholder = { Text(cs.numberPlaceholder) },
                    singleLine = true,
                    enabled = !saving,
                    isError = errorText != null,
                    supportingText = errorText?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = cs.addDialogGroupLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupChoice(
                        label = s.importSheet.groupShort,
                        selected = mode == CallingMode.SHORT,
                        enabled = !saving,
                        onClick = { mode = CallingMode.SHORT },
                        modifier = Modifier.weight(1f),
                    )
                    GroupChoice(
                        label = s.importSheet.groupFull,
                        selected = mode == CallingMode.FULL,
                        enabled = !saving,
                        onClick = { mode = CallingMode.FULL },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (number.isBlank()) {
                        error = AddError.REQUIRED
                        return@Button
                    }
                    saving = true
                    onAdd(name, number, mode) { result ->
                        saving = false
                        when (result) {
                            is AddContactResult.Added -> onDismiss()
                            AddContactResult.InvalidNumber -> error = AddError.INVALID
                            AddContactResult.Duplicate -> error = AddError.DUPLICATE
                        }
                    }
                },
                enabled = !saving,
            ) {
                Text(if (saving) cs.adding else cs.addContactButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text(s.common.cancel) }
        },
    )
}

@Composable
fun GroupChoice(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
