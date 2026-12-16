package com.ranna.callingassistant.data.repository

import androidx.room.withTransaction
import com.ranna.callingassistant.data.local.ContactEntity
import com.ranna.callingassistant.data.local.RannaDatabase
import com.ranna.callingassistant.data.local.toDomain
import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.domain.model.ImportSummary
import com.ranna.callingassistant.domain.repository.ContactRepository
import com.ranna.callingassistant.util.PhoneNumbers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ContactRepositoryImpl(
    private val database: RannaDatabase,
) : ContactRepository {

    private val dao = database.contactDao()

    override fun observeContacts(): Flow<List<Contact>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun addContact(
        name: String,
        phoneNumber: String,
        mode: CallingMode,
    ): AddContactResult {
        val cleaned = PhoneNumbers.cleanContactNumber(phoneNumber)
            ?: return AddContactResult.InvalidNumber
        val digits = PhoneNumbers.dedupeKey(cleaned)
        if (dao.findByNormalized(digits) != null) return AddContactResult.Duplicate

        val displayName = name.trim().ifEmpty { cleaned }
        val saved = database.withTransaction {
            val order = dao.maxSortOrder(mode.name) + 1L
            val entity = ContactEntity(
                name = displayName,
                phoneNumber = cleaned,
                normalizedNumber = digits,
                isSelected = true,
                createdAt = System.currentTimeMillis(),
                mode = mode.name,
                sortOrder = order,
            )
            val id = dao.insert(entity)
            if (id == -1L) null else entity.copy(id = id)
        }
        return if (saved == null) {
            AddContactResult.Duplicate
        } else {
            AddContactResult.Added(saved.toDomain())
        }
    }

    override suspend fun importContacts(
        entries: List<Pair<String, String>>,
        mode: CallingMode,
    ): ImportSummary {
        var added = 0
        var skipped = 0
        database.withTransaction {
            val baseTime = System.currentTimeMillis()
            var order = dao.maxSortOrder(mode.name)
            for ((rawName, rawNumber) in entries) {
                val cleaned = PhoneNumbers.cleanContactNumber(rawNumber)
                if (cleaned == null) {
                    skipped++
                    continue
                }
                val digits = PhoneNumbers.dedupeKey(cleaned)
                val entity = ContactEntity(
                    name = rawName.trim().ifEmpty { cleaned },
                    phoneNumber = cleaned,
                    normalizedNumber = digits,
                    isSelected = true,
                    createdAt = baseTime + added,
                    mode = mode.name,
                    sortOrder = order + 1L,
                )
                val id = dao.insert(entity)
                if (id == -1L) {
                    skipped++
                } else {
                    added++
                    order += 1L
                }
            }
        }
        return ImportSummary(added = added, skipped = skipped)
    }

    override suspend fun deleteContact(id: Long) = dao.deleteById(id)

    override suspend fun setSelected(id: Long, selected: Boolean) = dao.setSelected(id, selected)

    override suspend fun setAllSelected(selected: Boolean) = dao.setAllSelected(selected)

    override suspend fun setSelectedForMode(mode: CallingMode, selected: Boolean) =
        dao.setSelectedForMode(mode.name, selected)

    override suspend fun moveContactToGroup(id: Long, mode: CallingMode) {
        database.withTransaction {
            val contact = dao.findById(id) ?: return@withTransaction
            if (CallingMode.fromName(contact.mode) == mode) return@withTransaction
            val order = dao.maxSortOrder(mode.name) + 1L
            dao.setModeAndOrder(id, mode.name, order)
        }
    }

    override suspend fun moveContact(id: Long, up: Boolean) {
        database.withTransaction {
            val all = dao.getAllOrdered()
            val contact = all.firstOrNull { it.id == id } ?: return@withTransaction
            val group = all.filter { it.mode == contact.mode }
            val index = group.indexOfFirst { it.id == id }
            val swapIndex = if (up) index - 1 else index + 1
            if (index < 0 || swapIndex !in group.indices) return@withTransaction
            val reordered = group.toMutableList().apply { add(swapIndex, removeAt(index)) }
            reordered.forEachIndexed { position, item ->
                if (item.sortOrder != position.toLong()) {
                    dao.setSortOrder(item.id, position.toLong())
                }
            }
        }
    }

    override suspend fun findNameByNumber(phoneNumber: String): String? {
        val digits = PhoneNumbers.dedupeKey(phoneNumber)
        if (digits.length < 3) return null
        return dao.findNameByNormalized(digits)
    }
}
