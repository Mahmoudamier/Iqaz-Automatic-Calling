package com.ranna.callingassistant.domain.usecase

import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow

class ObserveHistoryUseCase(private val repository: HistoryRepository) {
    operator fun invoke(): Flow<List<CallHistoryEntry>> = repository.observeHistory()
}

class ClearHistoryUseCase(private val repository: HistoryRepository) {
    suspend operator fun invoke() = repository.clear()
}
