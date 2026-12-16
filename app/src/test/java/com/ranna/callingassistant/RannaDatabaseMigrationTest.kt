package com.ranna.callingassistant

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.ranna.callingassistant.data.local.RannaDatabase
import com.ranna.callingassistant.data.repository.ContactRepositoryImpl
import com.ranna.callingassistant.domain.model.AddContactResult
import com.ranna.callingassistant.domain.model.CallingMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the Room v1 → v2 migration against a real SQLite file created with the
 * exact v1 schema, so existing contacts and history from version 1.0.0 are kept.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RannaDatabaseMigrationTest {

    private lateinit var context: Context
    private val dbName = "ranna-migration-test.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        createVersion1Database()
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun createVersion1Database() {
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // Exact v1 (app version 1.0.0) schema.
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `contacts` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`name` TEXT NOT NULL, " +
                            "`phoneNumber` TEXT NOT NULL, " +
                            "`normalizedNumber` TEXT NOT NULL, " +
                            "`isSelected` INTEGER NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL)",
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_contacts_normalizedNumber` " +
                            "ON `contacts` (`normalizedNumber`)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `call_history` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`sessionId` TEXT NOT NULL, " +
                            "`contactName` TEXT NOT NULL, " +
                            "`phoneNumber` TEXT NOT NULL, " +
                            "`startedAt` INTEGER NOT NULL, " +
                            "`endedAt` INTEGER NOT NULL, " +
                            "`outcome` TEXT NOT NULL, " +
                            "`talkDurationSeconds` INTEGER NOT NULL, " +
                            "`ringDurationSeconds` INTEGER NOT NULL, " +
                            "`reason` TEXT, " +
                            "`note` TEXT)",
                    )
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS room_master_table " +
                            "(id INTEGER PRIMARY KEY, identity_hash TEXT)",
                    )
                    db.execSQL(
                        "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                            "VALUES(42, '273001ee1022cf2a7d9d66513fb5fc8e')",
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO contacts (id, name, phoneNumber, normalizedNumber, isSelected, createdAt) " +
                "VALUES (1, 'Mama', '+201000000001', '201000000001', 1, 1000)",
        )
        db.execSQL(
            "INSERT INTO contacts (id, name, phoneNumber, normalizedNumber, isSelected, createdAt) " +
                "VALUES (2, 'Ahmed', '+201000000002', '201000000002', 0, 2000)",
        )
        db.execSQL(
            "INSERT INTO call_history (sessionId, contactName, phoneNumber, startedAt, endedAt, outcome, " +
                "talkDurationSeconds, ringDurationSeconds, reason, note) VALUES " +
                "('session-1', 'Mama', '+201000000001', 1000, 2000, 'NO_ANSWER', 0, 12, " +
                "'No answer after 3 estimated rings', 'Will retry when resumed')",
        )
        db.execSQL(
            "INSERT INTO call_history (sessionId, contactName, phoneNumber, startedAt, endedAt, outcome, " +
                "talkDurationSeconds, ringDurationSeconds, reason, note) VALUES " +
                "('session-1', 'Ahmed', '+201000000002', 3000, 9000, 'ANSWERED', 42, 5, 'Call answered', null)",
        )
        helper.close()
    }

    @Test
    fun migration1To2_keepsContactsAndHistoryAndAddsGroupDefaults() = runBlocking {
        val db = Room.databaseBuilder(context, RannaDatabase::class.java, dbName)
            .addMigrations(RannaDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val contacts = db.contactDao().getAllOrdered()
            assertEquals(2, contacts.size)

            val mama = contacts[0]
            assertEquals(1L, mama.id)
            assertEquals("Mama", mama.name)
            assertEquals("+201000000001", mama.phoneNumber)
            assertEquals("201000000001", mama.normalizedNumber)
            assertTrue(mama.isSelected)
            assertEquals(1000L, mama.createdAt)
            assertEquals("SHORT", mama.mode)
            assertEquals(1L, mama.sortOrder)

            val ahmed = contacts[1]
            assertEquals(2L, ahmed.id)
            assertEquals("Ahmed", ahmed.name)
            assertFalse(ahmed.isSelected)
            assertEquals("SHORT", ahmed.mode)
            assertEquals(2L, ahmed.sortOrder)

            val history = db.historyDao().observeAll().first()
            assertEquals(2, history.size)
            val answered = history.first { it.contactName == "Ahmed" }
            assertEquals("ANSWERED", answered.outcome)
            assertEquals(42, answered.talkDurationSeconds)
            assertEquals("Call answered", answered.reason)
            assertEquals("SHORT", answered.mode)

            val noAnswer = history.first { it.contactName == "Mama" }
            assertEquals("NO_ANSWER", noAnswer.outcome)
            assertEquals(12, noAnswer.ringDurationSeconds)
            assertEquals("No answer after 3 estimated rings", noAnswer.reason)
            assertEquals("Will retry when resumed", noAnswer.note)
            assertEquals("SHORT", noAnswer.mode)
        } finally {
            db.close()
        }
    }

    @Test
    fun migratedDatabase_supportsGroupsReorderingAndNewContacts() = runBlocking {
        val db = Room.databaseBuilder(context, RannaDatabase::class.java, dbName)
            .addMigrations(RannaDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ContactRepositoryImpl(db)

            // Move the migrated "Mama" contact into Full Ringing.
            repository.moveContactToGroup(1L, CallingMode.FULL)
            val afterMove = repository.observeContacts().first()
            val mama = afterMove.first { it.id == 1L }
            assertEquals(CallingMode.FULL, mama.mode)
            assertEquals(CallingMode.SHORT, afterMove.first { it.id == 2L }.mode)

            // Add a new Short Ringing contact: it must be appended after "Ahmed".
            val addResult = repository.addContact("Sara", "01000000003", CallingMode.SHORT)
            assertTrue(addResult is AddContactResult.Added)
            val added = addResult as AddContactResult.Added
            val afterAdd = repository.observeContacts().first()
            assertEquals(listOf(2L, added.contact.id, 1L), afterAdd.map { it.id })
            assertEquals(CallingMode.FULL, afterAdd.last().mode)

            // Duplicate numbers are still rejected after the migration.
            assertEquals(AddContactResult.Duplicate, repository.addContact("Mama again", "+201000000001", CallingMode.SHORT))

            // Reorder inside the Short Ringing group.
            repository.moveContact(added.contact.id, up = true)
            val afterReorder = repository.observeContacts().first()
            assertEquals(listOf(added.contact.id, 2L), afterReorder.filter { it.mode == CallingMode.SHORT }.map { it.id })
        } finally {
            db.close()
        }
    }
}
