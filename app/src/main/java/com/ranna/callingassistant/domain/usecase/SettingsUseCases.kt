package com.ranna.callingassistant.domain.usecase

import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveSettingsUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<CallSettings> = repository.settings
}

class ObserveLanguageUseCase(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<AppLanguage> = repository.language
}

class SetLanguageUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(language: AppLanguage) = repository.setLanguage(language)
}

class UpdateSettingsUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke(transform: (CallSettings) -> CallSettings) =
        repository.update(transform)
}

class ResetSettingsUseCase(private val repository: SettingsRepository) {
    suspend operator fun invoke() = repository.reset()
}
