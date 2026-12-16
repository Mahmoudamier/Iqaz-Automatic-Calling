package com.ranna.callingassistant.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ranna.callingassistant.RannaApplication
import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallAudioState
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.LiveCall
import com.ranna.callingassistant.domain.model.PhoneContact
import com.ranna.callingassistant.domain.model.SessionUiState
import com.ranna.callingassistant.i18n.AppLocale
import com.ranna.callingassistant.i18n.AppStrings
import com.ranna.callingassistant.i18n.appStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.localized
import com.ranna.callingassistant.system.DeviceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DialerRequest(
    val id: Long,
    val number: String,
)

data class MainUiState(
    val contacts: List<Contact> = emptyList(),
    val history: List<CallHistoryEntry> = emptyList(),
    val settings: CallSettings = CallSettings(),
    val language: AppLanguage = AppLanguage.systemDefault(),
    val session: SessionUiState = SessionUiState(),
    val deviceStatus: DeviceStatus = DeviceStatus(),
    val liveCall: LiveCall? = null,
    val audio: CallAudioState = CallAudioState(),
    val phoneContacts: List<PhoneContact> = emptyList(),
    val importLoading: Boolean = false,
    val importError: String? = null,
    val snackbarMessage: String? = null,
    val dialerRequest: DialerRequest? = null,
) {
    val shortContacts: List<Contact> get() = contacts.filter { it.mode == CallingMode.SHORT }
    val fullContacts: List<Contact> get() = contacts.filter { it.mode == CallingMode.FULL }
    val selectedContacts: List<Contact> get() = contacts.filter { it.isSelected }
    val selectedCount: Int get() = selectedContacts.size

    fun contactsIn(mode: CallingMode): List<Contact> = when (mode) {
        CallingMode.SHORT -> shortContacts
        CallingMode.FULL -> fullContacts
    }

    fun selectedCountIn(mode: CallingMode): Int = contacts.count { it.mode == mode && it.isSelected }
}

private data class CoreUi(
    val contacts: List<Contact>,
    val history: List<CallHistoryEntry>,
    val settings: CallSettings,
    val session: SessionUiState,
    val liveCall: LiveCall?,
)

private data class AuxUi(
    val language: AppLanguage,
    val audio: CallAudioState,
    val snackbarMessage: String?,
    val dialerRequest: DialerRequest?,
)

private data class ImportUi(
    val contacts: List<PhoneContact> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as RannaApplication).container
    private val manager = container.callSessionManager

    private val deviceStatus = MutableStateFlow(DeviceStatus())
    private val importUi = MutableStateFlow(ImportUi())
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private val dialerRequest = MutableStateFlow<DialerRequest?>(null)

    private val coreFlow = combine(
        container.observeContacts(),
        container.observeHistory(),
        container.observeSettings(),
        manager.sessionState,
        manager.snapshot,
    ) { contacts, history, settings, session, snapshot ->
        CoreUi(
            contacts = contacts,
            history = history,
            settings = settings,
            session = session,
            liveCall = snapshot.call,
        )
    }

    private val auxFlow = combine(
        container.observeLanguage(),
        manager.audioState,
        snackbarMessage,
        dialerRequest,
    ) { language, audio, message, dialRequest ->
        AuxUi(
            language = language,
            audio = audio,
            snackbarMessage = message,
            dialerRequest = dialRequest,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreFlow,
        deviceStatus,
        importUi,
        auxFlow,
    ) { core, status, importState, aux ->
        MainUiState(
            contacts = core.contacts,
            history = core.history,
            settings = core.settings,
            language = aux.language,
            session = core.session,
            deviceStatus = status,
            liveCall = core.liveCall,
            audio = aux.audio,
            phoneContacts = importState.contacts,
            importLoading = importState.loading,
            importError = importState.error,
            snackbarMessage = aux.snackbarMessage,
            dialerRequest = aux.dialerRequest,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState())

    init {
        refreshDeviceStatus()
    }

    // ---------------------------------------------------------------------
    // Device status
    // ---------------------------------------------------------------------

    fun refreshDeviceStatus() {
        deviceStatus.value = container.deviceStatusChecker.current()
    }

    // ---------------------------------------------------------------------
    // Language
    // ---------------------------------------------------------------------

    fun setLanguage(language: AppLanguage) {
        if (uiState.value.language == language) return
        // Update the process-wide mirror first so services and notifications
        // switch immediately, then persist; DataStore's flow updates the UI.
        AppLocale.set(language)
        viewModelScope.launch {
            container.setLanguage(language)
            val s = appStrings(language)
            emitMessage(
                if (language == AppLanguage.ARABIC) {
                    s.messages.languageChangedArabic
                } else {
                    s.messages.languageChangedEnglish
                },
            )
        }
    }

    fun toggleLanguage() {
        setLanguage(
            if (uiState.value.language == AppLanguage.ARABIC) {
                AppLanguage.ENGLISH
            } else {
                AppLanguage.ARABIC
            },
        )
    }

    // ---------------------------------------------------------------------
    // Contacts
    // ---------------------------------------------------------------------

    fun setContactSelected(id: Long, selected: Boolean) {
        viewModelScope.launch { container.setContactSelected(id, selected) }
    }

    fun setGroupSelected(mode: CallingMode, selected: Boolean) {
        viewModelScope.launch { container.setGroupSelected(mode, selected) }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch {
            container.deleteContact(id)
            emitMessage { it.messages.contactRemoved }
        }
    }

    fun moveContactToGroup(id: Long, mode: CallingMode) {
        val name = uiState.value.contacts.firstOrNull { it.id == id }?.name ?: return
        viewModelScope.launch {
            container.moveContactToGroup(id, mode)
            val s = AppLocale.strings()
            emitMessage(fmt(s.messages.movedToGroup, name, mode.localized(s)))
        }
    }

    fun moveContact(id: Long, up: Boolean) {
        viewModelScope.launch { container.moveContact(id, up) }
    }

    fun addContact(
        name: String,
        rawNumber: String,
        mode: CallingMode,
        onResult: (AddContactResult) -> Unit,
    ) {
        viewModelScope.launch {
            val result = container.addContact(name, rawNumber, mode)
            if (result is AddContactResult.Added) {
                emitMessage { fmt(it.messages.contactAdded, result.contact.name) }
            }
            onResult(result)
        }
    }

    fun loadPhoneContacts() {
        importUi.update { it.copy(loading = true, error = null, contacts = emptyList()) }
        viewModelScope.launch {
            val s = AppLocale.strings()
            try {
                val loaded = container.deviceContactsDataSource.loadPhoneContacts()
                importUi.update { it.copy(loading = false, contacts = loaded, error = null) }
            } catch (_: SecurityException) {
                importUi.update {
                    it.copy(
                        loading = false,
                        contacts = emptyList(),
                        error = s.importSheet.errorPermission,
                    )
                }
            } catch (error: Exception) {
                importUi.update {
                    it.copy(
                        loading = false,
                        contacts = emptyList(),
                        error = fmt(s.importSheet.errorRead, error.message ?: error.javaClass.simpleName),
                    )
                }
            }
        }
    }

    fun importPhoneContacts(
        selected: List<PhoneContact>,
        mode: CallingMode,
        onDone: () -> Unit,
    ) {
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val summary = container.importContacts(selected.map { it.name to it.phoneNumber }, mode)
            emitMessage {
                when {
                    summary.added == 0 -> fmt(it.messages.importNone, summary.skipped)
                    summary.skipped > 0 -> fmt(it.messages.importSome, summary.added, summary.skipped)
                    else -> fmt(it.messages.importAll, summary.added)
                }
            }
            onDone()
        }
    }

    fun resetImportState() {
        importUi.value = ImportUi()
    }

    // ---------------------------------------------------------------------
    // History
    // ---------------------------------------------------------------------

    fun clearHistory() {
        viewModelScope.launch {
            container.clearHistory()
            emitMessage { it.messages.historyCleared }
        }
    }

    // ---------------------------------------------------------------------
    // Settings
    // ---------------------------------------------------------------------

    private fun updateSettings(transform: (CallSettings) -> CallSettings) {
        viewModelScope.launch { container.updateSettings(transform) }
    }

    fun setRings(value: Int) = updateSettings {
        it.copy(rings = value.coerceIn(CallSettings.MIN_RINGS, CallSettings.MAX_RINGS))
    }

    fun setDelaySeconds(value: Int) = updateSettings {
        it.copy(delaySeconds = value.coerceIn(CallSettings.MIN_DELAY_SECONDS, CallSettings.MAX_DELAY_SECONDS))
    }

    fun setRingCycleSeconds(value: Int) = updateSettings {
        it.copy(
            ringCycleSeconds = value.coerceIn(
                CallSettings.MIN_RING_CYCLE_SECONDS,
                CallSettings.MAX_RING_CYCLE_SECONDS,
            ),
        )
    }

    fun setSkipUnansweredOrFailed(enabled: Boolean) = updateSettings {
        it.copy(skipUnansweredOrFailed = enabled)
    }

    fun setAutoContinueAfterAnswer(enabled: Boolean) = updateSettings {
        it.copy(autoContinueAfterAnswer = enabled)
    }

    fun setAutoSpeakerphone(enabled: Boolean) = updateSettings {
        it.copy(autoSpeakerphone = enabled)
    }

    fun resetSettings() {
        viewModelScope.launch {
            container.resetSettings()
            emitMessage { it.messages.settingsReset }
        }
    }

    // ---------------------------------------------------------------------
    // Calling session
    // ---------------------------------------------------------------------

    fun startCalling() {
        val state = uiState.value
        if (state.session.isRunning) return
        if (!state.deviceStatus.canAutoCall) {
            emitMessage { it.messages.finishSetupFirst }
            return
        }
        if (state.selectedContacts.isEmpty()) {
            emitMessage { it.messages.selectAtLeastOne }
            return
        }
        if (state.liveCall != null) {
            emitMessage { it.messages.callInProgress }
            return
        }
        container.startCallingSession(state.selectedContacts)
    }

    fun pauseCalling() {
        if (!uiState.value.session.isRunning) return
        container.pauseCallingSession()
    }

    fun resumeCalling() {
        if (!uiState.value.session.isRunning) return
        container.resumeCallingSession()
    }

    fun togglePause() {
        val session = uiState.value.session
        if (!session.isRunning) return
        if (session.isPaused) resumeCalling() else pauseCalling()
    }

    fun stopCalling() {
        if (!uiState.value.session.isRunning) return
        container.stopCallingSession()
    }

    fun toggleSpeaker() {
        val state = uiState.value
        manager.setSpeakerOn(!state.audio.isSpeakerOn)
    }

    fun placeManualCall(rawNumber: String): Boolean {
        val result = container.placeManualCall(rawNumber, uiState.value.settings.autoSpeakerphone)
        result.onFailure { error ->
            val s = AppLocale.strings()
            val message = when (error.message) {
                "Invalid number", "Not default dialer", "Missing CALL_PHONE" -> s.dialer.errorPlace
                else -> s.messages.couldNotPlaceCall
            }
            emitMessage(message)
        }
        return result.isSuccess
    }

    // ---------------------------------------------------------------------
    // Dialer intents (ACTION_DIAL when Ranna is the default phone app)
    // ---------------------------------------------------------------------

    fun handleDialIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_DIAL) {
            val number = intent.data?.schemeSpecificPart.orEmpty()
            dialerRequest.value = DialerRequest(System.nanoTime(), number)
        }
    }

    fun consumeDialerRequest() {
        dialerRequest.value = null
    }

    // ---------------------------------------------------------------------
    // Snackbar messages
    // ---------------------------------------------------------------------

    private fun emitMessage(build: (AppStrings) -> String) {
        snackbarMessage.value = build(AppLocale.strings())
    }

    private fun emitMessage(message: String) {
        snackbarMessage.value = message
    }

    fun showMessage(message: String) {
        emitMessage(message)
    }

    fun consumeMessage() {
        snackbarMessage.value = null
    }
}

class MainViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
