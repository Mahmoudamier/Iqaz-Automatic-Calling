package com.ranna.callingassistant.domain.repository

import com.ranna.callingassistant.domain.model.CallHistoryEntry
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    fun observeHistory(): Flow<List<CallHistoryEntry>>
    suspend fun record(entry: CallHistoryEntry)
    suspend fun clear()
}
