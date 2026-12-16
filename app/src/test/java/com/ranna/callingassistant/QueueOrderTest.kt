package com.ranna.callingassistant

import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact
import com.ranna.callingassistant.util.QueueOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueOrderTest {

    private fun contact(
        id: Long,
        mode: CallingMode,
        sortOrder: Long,
        selected: Boolean = true,
    ) = Contact(
        id = id,
        name = "Contact $id",
        phoneNumber = "+2010000000$id",
        normalizedNumber = "2010000000$id",
        isSelected = selected,
        mode = mode,
        sortOrder = sortOrder,
    )

    @Test
    fun shortGroupIsAlwaysCalledBeforeFullGroup() {
        val contacts = listOf(
            contact(1, CallingMode.FULL, 0),
            contact(2, CallingMode.SHORT, 5),
            contact(3, CallingMode.FULL, 1),
            contact(4, CallingMode.SHORT, 2),
        )
        val queue = QueueOrder.buildQueue(contacts)
        assertEquals(listOf(4L, 2L, 1L, 3L), queue.map { it.id })
        assertEquals(
            listOf(CallingMode.SHORT, CallingMode.SHORT, CallingMode.FULL, CallingMode.FULL),
            queue.map { it.mode },
        )
    }

    @Test
    fun unselectedContactsAreExcluded() {
        val contacts = listOf(
            contact(1, CallingMode.SHORT, 0, selected = false),
            contact(2, CallingMode.SHORT, 1),
            contact(3, CallingMode.FULL, 0, selected = false),
            contact(4, CallingMode.FULL, 1),
        )
        assertEquals(listOf(2L, 4L), QueueOrder.buildQueue(contacts).map { it.id })
    }

    @Test
    fun tiesAreBrokenByContactId() {
        val contacts = listOf(
            contact(9, CallingMode.SHORT, 0),
            contact(3, CallingMode.SHORT, 0),
            contact(5, CallingMode.SHORT, 0),
        )
        assertEquals(listOf(3L, 5L, 9L), QueueOrder.buildQueue(contacts).map { it.id })
    }

    @Test
    fun emptySelectionProducesEmptyQueue() {
        assertEquals(emptyList<Long>(), QueueOrder.buildQueue(emptyList()).map { it.id })
    }
}
