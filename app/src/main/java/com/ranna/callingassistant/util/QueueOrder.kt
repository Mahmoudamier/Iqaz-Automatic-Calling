package com.ranna.callingassistant.util

import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact

/**
 * Pure ordering rule for the calling queue: selected Short Ringing contacts first,
 * then selected Full Ringing contacts, each group in the user's saved order.
 */
object QueueOrder {
    fun buildQueue(contacts: List<Contact>): List<Contact> =
        contacts.asSequence()
            .filter { it.isSelected }
            .sortedWith(
                compareBy<Contact>(
                    { if (it.mode == CallingMode.SHORT) 0 else 1 },
                    { it.sortOrder },
                    { it.id },
                ),
            )
            .toList()
}
