package com.ranna.callingassistant.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.Contact

@Entity(
    tableName = "contacts",
    indices = [Index(value = ["normalizedNumber"], unique = true)],
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val isSelected: Boolean,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "'SHORT'")
    val mode: String = CallingMode.SHORT.name,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Long = 0L,
)

fun ContactEntity.toDomain(): Contact = Contact(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    normalizedNumber = normalizedNumber,
    isSelected = isSelected,
    mode = CallingMode.fromName(mode),
    sortOrder = sortOrder,
)
