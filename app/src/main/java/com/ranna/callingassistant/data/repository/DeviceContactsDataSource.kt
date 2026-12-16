package com.ranna.callingassistant.data.repository

import android.content.Context
import android.provider.ContactsContract
import com.ranna.callingassistant.domain.model.PhoneContact
import com.ranna.callingassistant.util.PhoneNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the device's phone contacts. Requires READ_CONTACTS at the call site. */
class DeviceContactsDataSource(
    private val context: Context,
) {
    suspend fun loadPhoneContacts(): List<PhoneContact> = withContext(Dispatchers.IO) {
        val byNumber = LinkedHashMap<String, PhoneContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            sortOrder,
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val rawNumber = cursor.getString(numberIndex) ?: continue
                val cleaned = PhoneNumbers.cleanContactNumber(rawNumber) ?: continue
                val key = PhoneNumbers.dedupeKey(cleaned)
                if (key.isEmpty() || byNumber.containsKey(key)) continue
                val displayName = cursor.getString(nameIndex)?.trim().orEmpty().ifEmpty { cleaned }
                byNumber[key] = PhoneContact(key = key, name = displayName, phoneNumber = cleaned)
            }
        }
        byNumber.values.sortedBy { it.name.lowercase() }
    }
}
