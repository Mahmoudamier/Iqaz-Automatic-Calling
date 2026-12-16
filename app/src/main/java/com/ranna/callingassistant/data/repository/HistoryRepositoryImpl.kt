package com.ranna.callingassistant.data.repository

import com.ranna.callingassistant.data.local.CallHistoryEntity
import com.ranna.callingassistant.data.local.RannaDatabase
import com.ranna.callingassistant.data.local.toDomain
import com.ranna.callingassistant.data.local.toEntity
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepositoryImpl(
    database: RannaDatabase,
) : HistoryRepository {

    private val dao = database.historyDao()

    override fun observeHistory(): Flow<List<CallHistoryEntry>> =
        dao.observeAll().map { entities -> entities.map(CallHistoryEntity::toDomain) }

    override suspend fun record(entry: CallHistoryEntry) {
        dao.insert(entry.toEntity())
    }

    override suspend fun clear() = dao.deleteAll()
}
