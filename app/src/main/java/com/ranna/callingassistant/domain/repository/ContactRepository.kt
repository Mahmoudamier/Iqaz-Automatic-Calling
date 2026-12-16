package com.ranna.callingassistant.domain.repository

import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.ImportSummary
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    fun observeContacts(): Flow<List<Contact>>
    suspend fun addContact(
        name: String,
        phoneNumber: String,
        mode: CallingMode = CallingMode.SHORT,
    ): AddContactResult

    suspend fun importContacts(
        entries: List<Pair<String, String>>,
        mode: CallingMode = CallingMode.SHORT,
    ): ImportSummary

    suspend fun deleteContact(id: Long)
    suspend fun setSelected(id: Long, selected: Boolean)
    suspend fun setAllSelected(selected: Boolean)
    suspend fun setSelectedForMode(mode: CallingMode, selected: Boolean)
    suspend fun moveContactToGroup(id: Long, mode: CallingMode)
    suspend fun moveContact(id: Long, up: Boolean)
    suspend fun findNameByNumber(phoneNumber: String): String?
}
