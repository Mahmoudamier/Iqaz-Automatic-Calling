package com.ranna.callingassistant.domain.model

/**
 * Calling behaviour of a contact.
 *
 * [SHORT]: the call is ended automatically after the configured 3–4 estimated rings.
 * [FULL]: the call rings until the contact answers, declines, or the network ends it.
 */
enum class CallingMode {
    SHORT,
    FULL;

    val other: CallingMode
        get() = if (this == SHORT) FULL else SHORT

    companion object {
        fun fromName(name: String?): CallingMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SHORT
    }
}

data class Contact(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val isSelected: Boolean,
    val mode: CallingMode = CallingMode.SHORT,
    val sortOrder: Long = 0L,
)

data class PhoneContact(
    val key: String,
    val name: String,
    val phoneNumber: String,
)

sealed interface AddContactResult {
    data class Added(val contact: Contact) : AddContactResult
    data object InvalidNumber : AddContactResult
    data object Duplicate : AddContactResult
}

data class ImportSummary(
    val added: Int,
    val skipped: Int,
)
