package com.ranna.callingassistant.domain.usecase

import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.ImportSummary
import com.ranna.callingassistant.domain.repository.ContactRepository
import kotlinx.coroutines.flow.Flow

class ObserveContactsUseCase(private val repository: ContactRepository) {
    operator fun invoke(): Flow<List<Contact>> = repository.observeContacts()
}

class AddContactUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(
        name: String,
        phoneNumber: String,
        mode: CallingMode = CallingMode.SHORT,
    ): AddContactResult = repository.addContact(name, phoneNumber, mode)
}

class ImportContactsUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(
        entries: List<Pair<String, String>>,
        mode: CallingMode = CallingMode.SHORT,
    ): ImportSummary = repository.importContacts(entries, mode)
}

class DeleteContactUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(id: Long) = repository.deleteContact(id)
}

class SetContactSelectedUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(id: Long, selected: Boolean) = repository.setSelected(id, selected)
}

class SetAllContactsSelectedUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(selected: Boolean) = repository.setAllSelected(selected)
}

class SetGroupSelectedUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(mode: CallingMode, selected: Boolean) =
        repository.setSelectedForMode(mode, selected)
}

class MoveContactToGroupUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(id: Long, mode: CallingMode) = repository.moveContactToGroup(id, mode)
}

class MoveContactUseCase(private val repository: ContactRepository) {
    suspend operator fun invoke(id: Long, up: Boolean) = repository.moveContact(id, up)
}
