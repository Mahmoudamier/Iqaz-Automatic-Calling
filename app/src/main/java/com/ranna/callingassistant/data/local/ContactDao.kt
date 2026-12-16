package com.ranna.callingassistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    /** Short Ringing contacts first, then Full Ringing contacts, each in user-defined order. */
    @Query("SELECT * FROM contacts ORDER BY CASE mode WHEN 'SHORT' THEN 0 ELSE 1 END ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts ORDER BY CASE mode WHEN 'SHORT' THEN 0 ELSE 1 END ASC, sortOrder ASC, id ASC")
    suspend fun getAllOrdered(): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ContactEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM contacts WHERE mode = :mode")
    suspend fun maxSortOrder(mode: String): Long

    @Query("SELECT * FROM contacts WHERE normalizedNumber = :digits LIMIT 1")
    suspend fun findByNormalized(digits: String): ContactEntity?

    @Query("SELECT name FROM contacts WHERE normalizedNumber = :digits LIMIT 1")
    suspend fun findNameByNormalized(digits: String): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: ContactEntity): Long

    @Query("UPDATE contacts SET isSelected = :selected WHERE id = :id")
    suspend fun setSelected(id: Long, selected: Boolean)

    @Query("UPDATE contacts SET isSelected = :selected")
    suspend fun setAllSelected(selected: Boolean)

    @Query("UPDATE contacts SET isSelected = :selected WHERE mode = :mode")
    suspend fun setSelectedForMode(mode: String, selected: Boolean)

    @Query("UPDATE contacts SET mode = :mode, sortOrder = :sortOrder WHERE id = :id")
    suspend fun setModeAndOrder(id: Long, mode: String, sortOrder: Long)

    @Query("UPDATE contacts SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Long)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
