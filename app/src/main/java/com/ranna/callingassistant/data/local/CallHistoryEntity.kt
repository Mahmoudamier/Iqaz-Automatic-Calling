package com.ranna.callingassistant.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ranna.callingassistant.domain.model.CallHistoryEntry
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallingMode

@Entity(tableName = "call_history")
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val contactName: String,
    val phoneNumber: String,
    val startedAt: Long,
    val endedAt: Long,
    val outcome: String,
    val talkDurationSeconds: Int,
    val ringDurationSeconds: Int,
    val reason: String?,
    val note: String?,
    @ColumnInfo(defaultValue = "'SHORT'")
    val mode: String = CallingMode.SHORT.name,
)

fun CallHistoryEntity.toDomain(): CallHistoryEntry = CallHistoryEntry(
    id = id,
    sessionId = sessionId,
    contactName = contactName,
    phoneNumber = phoneNumber,
    startedAt = startedAt,
    endedAt = endedAt,
    outcome = runCatching { CallOutcome.valueOf(outcome) }.getOrDefault(CallOutcome.FAILED),
    talkDurationSeconds = talkDurationSeconds,
    ringDurationSeconds = ringDurationSeconds,
    reason = reason,
    note = note,
    mode = CallingMode.fromName(mode),
)

fun CallHistoryEntry.toEntity(): CallHistoryEntity = CallHistoryEntity(
    id = id,
    sessionId = sessionId,
    contactName = contactName,
    phoneNumber = phoneNumber,
    startedAt = startedAt,
    endedAt = endedAt,
    outcome = outcome.name,
    talkDurationSeconds = talkDurationSeconds,
    ringDurationSeconds = ringDurationSeconds,
    reason = reason,
    note = note,
    mode = mode.name,
)
