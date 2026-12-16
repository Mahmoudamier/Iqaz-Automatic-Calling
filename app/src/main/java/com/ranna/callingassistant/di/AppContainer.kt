package com.ranna.callingassistant.di

import android.content.Context
import com.ranna.callingassistant.data.local.RannaDatabase
import com.ranna.callingassistant.data.repository.ContactRepositoryImpl
import com.ranna.callingassistant.data.repository.DeviceContactsDataSource
import com.ranna.callingassistant.data.repository.HistoryRepositoryImpl
import com.ranna.callingassistant.data.repository.SettingsRepositoryImpl
import com.ranna.callingassistant.domain.repository.ContactRepository
import com.ranna.callingassistant.domain.repository.HistoryRepository
import com.ranna.callingassistant.domain.repository.SettingsRepository
import com.ranna.callingassistant.domain.usecase.AddContactUseCase
import com.ranna.callingassistant.domain.usecase.ClearHistoryUseCase
import com.ranna.callingassistant.domain.usecase.DeleteContactUseCase
import com.ranna.callingassistant.domain.usecase.ImportContactsUseCase
import com.ranna.callingassistant.domain.usecase.MoveContactToGroupUseCase
import com.ranna.callingassistant.domain.usecase.MoveContactUseCase
import com.ranna.callingassistant.domain.usecase.ObserveContactsUseCase
import com.ranna.callingassistant.domain.usecase.ObserveHistoryUseCase
import com.ranna.callingassistant.domain.usecase.ObserveLanguageUseCase
import com.ranna.callingassistant.domain.usecase.ObserveSettingsUseCase
import com.ranna.callingassistant.domain.usecase.PauseCallingSessionUseCase
import com.ranna.callingassistant.domain.usecase.PlaceManualCallUseCase
import com.ranna.callingassistant.domain.usecase.ResetSettingsUseCase
import com.ranna.callingassistant.domain.usecase.ResumeCallingSessionUseCase
import com.ranna.callingassistant.domain.usecase.SetAllContactsSelectedUseCase
import com.ranna.callingassistant.domain.usecase.SetContactSelectedUseCase
import com.ranna.callingassistant.domain.usecase.SetGroupSelectedUseCase
import com.ranna.callingassistant.domain.usecase.SetLanguageUseCase
import com.ranna.callingassistant.domain.usecase.StartCallingSessionUseCase
import com.ranna.callingassistant.domain.usecase.StopCallingSessionUseCase
import com.ranna.callingassistant.domain.usecase.UpdateSettingsUseCase
import com.ranna.callingassistant.service.CallSessionManager
import com.ranna.callingassistant.system.DeviceStatusChecker

/** Manual dependency container: one instance per application process. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = RannaDatabase.getInstance(appContext)

    val callSessionManager = CallSessionManager()
    val deviceStatusChecker = DeviceStatusChecker(appContext)
    val deviceContactsDataSource = DeviceContactsDataSource(appContext)

    val contactRepository: ContactRepository = ContactRepositoryImpl(database)
    val historyRepository: HistoryRepository = HistoryRepositoryImpl(database)
    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(appContext)

    val observeContacts = ObserveContactsUseCase(contactRepository)
    val addContact = AddContactUseCase(contactRepository)
    val importContacts = ImportContactsUseCase(contactRepository)
    val deleteContact = DeleteContactUseCase(contactRepository)
    val setContactSelected = SetContactSelectedUseCase(contactRepository)
    val setAllContactsSelected = SetAllContactsSelectedUseCase(contactRepository)
    val setGroupSelected = SetGroupSelectedUseCase(contactRepository)
    val moveContactToGroup = MoveContactToGroupUseCase(contactRepository)
    val moveContact = MoveContactUseCase(contactRepository)

    val observeHistory = ObserveHistoryUseCase(historyRepository)
    val clearHistory = ClearHistoryUseCase(historyRepository)

    val observeSettings = ObserveSettingsUseCase(settingsRepository)
    val observeLanguage = ObserveLanguageUseCase(settingsRepository)
    val setLanguage = SetLanguageUseCase(settingsRepository)
    val updateSettings = UpdateSettingsUseCase(settingsRepository)
    val resetSettings = ResetSettingsUseCase(settingsRepository)

    val startCallingSession = StartCallingSessionUseCase(appContext)
    val pauseCallingSession = PauseCallingSessionUseCase(appContext)
    val resumeCallingSession = ResumeCallingSessionUseCase(appContext)
    val stopCallingSession = StopCallingSessionUseCase(appContext)
    val placeManualCall = PlaceManualCallUseCase(appContext, callSessionManager)
}
