package com.ranna.callingassistant.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.i18n.LocalStrings
import com.ranna.callingassistant.system.DeviceStatus
import com.ranna.callingassistant.ui.components.RannaLogo
import com.ranna.callingassistant.ui.screens.ContactsScreen
import com.ranna.callingassistant.ui.screens.DialerSheet
import com.ranna.callingassistant.ui.screens.HistoryScreen
import com.ranna.callingassistant.ui.screens.SettingsScreen
import com.ranna.callingassistant.ui.screens.SetupSheet
import com.ranna.callingassistant.ui.theme.RannaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels { MainViewModelFactory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleDialIntent(intent)
        setContent {
            MainScreen(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleDialIntent(intent)
    }
}

private enum class MainTab(val icon: ImageVector) {
    CONTACTS(Icons.Rounded.People),
    HISTORY(Icons.Rounded.History),
    SETTINGS(Icons.Rounded.Tune),
}

// Requesting the battery-optimization exemption is intentional for a sideloaded
// personal calling assistant; Google Play policy does not apply to this build.
@SuppressLint("BatteryLife")
@Composable
private fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = MainTab.entries[selectedTabIndex.coerceIn(0, MainTab.entries.lastIndex)]
    var showSetup by rememberSaveable { mutableStateOf(false) }
    var dialerNumber by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    LaunchedEffect(state.dialerRequest?.id) {
        val request = state.dialerRequest
        if (request != null) {
            dialerNumber = request.number
            viewModel.consumeDialerRequest()
        }
    }

    val phonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshDeviceStatus() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshDeviceStatus() }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshDeviceStatus() }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshDeviceStatus() }

    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { viewModel.refreshDeviceStatus() }

    RannaTheme(language = state.language) {
        val s = LocalStrings.current
        val tabLabels = listOf(s.tabs.contacts, s.tabs.history, s.tabs.settings)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                RannaTopBar(
                    status = state.deviceStatus,
                    language = state.language,
                    onSetupClick = { showSetup = true },
                    onDialpadClick = { dialerNumber = "" },
                    onToggleLanguage = viewModel::toggleLanguage,
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        val label = tabLabels[index]
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            when (selectedTab) {
                MainTab.CONTACTS -> ContactsScreen(
                    state = state,
                    onToggleContact = viewModel::setContactSelected,
                    onSetGroupSelected = viewModel::setGroupSelected,
                    onDeleteContact = viewModel::deleteContact,
                    onMoveContactToGroup = viewModel::moveContactToGroup,
                    onMoveContact = viewModel::moveContact,
                    onAddContact = viewModel::addContact,
                    onLoadPhoneContacts = viewModel::loadPhoneContacts,
                    onImportPhoneContacts = viewModel::importPhoneContacts,
                    onResetImport = viewModel::resetImportState,
                    onRefreshStatus = viewModel::refreshDeviceStatus,
                    onShowMessage = viewModel::showMessage,
                    onOpenSetup = { showSetup = true },
                    onStart = viewModel::startCalling,
                    onTogglePause = viewModel::togglePause,
                    onStop = viewModel::stopCalling,
                    onToggleSpeaker = viewModel::toggleSpeaker,
                    onViewHistory = { selectedTabIndex = MainTab.HISTORY.ordinal },
                    contentPadding = padding,
                )

                MainTab.HISTORY -> HistoryScreen(
                    history = state.history,
                    onClearHistory = viewModel::clearHistory,
                    contentPadding = padding,
                )

                MainTab.SETTINGS -> SettingsScreen(
                    settings = state.settings,
                    language = state.language,
                    sessionRunning = state.session.isRunning,
                    deviceStatus = state.deviceStatus,
                    onSetLanguage = viewModel::setLanguage,
                    onSetRings = viewModel::setRings,
                    onSetDelaySeconds = viewModel::setDelaySeconds,
                    onSetRingCycleSeconds = viewModel::setRingCycleSeconds,
                    onSetSkipUnansweredOrFailed = viewModel::setSkipUnansweredOrFailed,
                    onSetAutoContinueAfterAnswer = viewModel::setAutoContinueAfterAnswer,
                    onSetAutoSpeakerphone = viewModel::setAutoSpeakerphone,
                    onOpenSetup = { showSetup = true },
                    onResetSettings = viewModel::resetSettings,
                    contentPadding = padding,
                )
            }
        }

        if (showSetup) {
            SetupSheet(
                deviceStatus = state.deviceStatus,
                onDismiss = {
                    showSetup = false
                    viewModel.refreshDeviceStatus()
                },
                onRequestPhonePermissions = {
                    phonePermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.CALL_PHONE,
                            Manifest.permission.READ_PHONE_STATE,
                            Manifest.permission.READ_CALL_LOG,
                            Manifest.permission.ANSWER_PHONE_CALLS,
                        ),
                    )
                },
                onRequestDefaultDialer = {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                        runCatching {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                        }.onFailure {
                            openDefaultDialerPicker(context)
                        }
                    } else {
                        openDefaultDialerPicker(context)
                    }
                },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.refreshDeviceStatus()
                    }
                },
                onRequestBatteryExemption = {
                    try {
                        batteryLauncher.launch(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    } catch (_: ActivityNotFoundException) {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }
                },
                onRequestContacts = {
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                },
                onOpenAppSettings = { openAppDetails(context) },
            )
        }

        val currentDialerNumber = dialerNumber
        if (currentDialerNumber != null) {
            DialerSheet(
                initialNumber = currentDialerNumber,
                canUseDirectCall = state.deviceStatus.hasCallPhone && state.deviceStatus.isDefaultDialer,
                hasActiveCall = state.liveCall != null,
                onDismiss = { dialerNumber = null },
                onPlaceCall = { number -> viewModel.placeManualCall(number) },
                onOpenSystemDialer = { number -> openSystemDialer(context, number) },
            )
        }
    }
}

@Composable
private fun RannaTopBar(
    status: DeviceStatus,
    language: AppLanguage,
    onSetupClick: () -> Unit,
    onDialpadClick: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    val s = LocalStrings.current
    val tb = s.topBar
    val pillBackground = when {
        status.isFullySetUp -> MaterialTheme.colorScheme.primaryContainer
        status.canAutoCall -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val pillForeground = when {
        status.isFullySetUp -> MaterialTheme.colorScheme.onPrimaryContainer
        status.canAutoCall -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val pillLabel = when {
        status.isFullySetUp -> tb.statusReady
        status.canAutoCall -> tb.statusAlmost
        else -> tb.statusSetup
    }
    val otherLanguageLabel = if (language == AppLanguage.ARABIC) {
        tb.languageCodeEnglish
    } else {
        tb.languageCodeArabic
    }
    val languageActionLabel = if (language == AppLanguage.ARABIC) {
        tb.switchToEnglish
    } else {
        tb.switchToArabic
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RannaLogo(size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.common.appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = s.common.appTagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClickLabel = languageActionLabel, onClick = onToggleLanguage),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(
                    text = otherLanguageLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                )
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onSetupClick),
                shape = CircleShape,
                color = pillBackground,
                contentColor = pillForeground,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(pillForeground, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            IconButton(onClick = onDialpadClick) {
                Icon(
                    imageVector = Icons.Rounded.Dialpad,
                    contentDescription = tb.openKeypad,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

private fun openDefaultDialerPicker(context: Context) {
    val telecomIntent = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
        putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(telecomIntent)
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

private fun openAppDetails(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun openSystemDialer(context: Context, number: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
