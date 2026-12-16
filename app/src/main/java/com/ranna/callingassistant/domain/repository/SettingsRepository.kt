package com.ranna.callingassistant.domain.repository

import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<CallSettings>
    val language: Flow<AppLanguage>
    suspend fun update(transform: (CallSettings) -> CallSettings)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun reset()
}
