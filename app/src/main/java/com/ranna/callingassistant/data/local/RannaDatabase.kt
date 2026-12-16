package com.ranna.callingassistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ContactEntity::class, CallHistoryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class RannaDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun historyDao(): CallHistoryDao

    companion object {
        @Volatile
        private var instance: RannaDatabase? = null

        /**
         * v1 → v2: adds calling groups and manual ordering to contacts, and the
         * calling mode to history. Existing rows keep their data:
         *  - every existing contact becomes a Short Ringing contact (v1 behaviour),
         *  - its sort order is initialised from its id, preserving the old order,
         *  - every existing history row becomes Short Ringing.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `contacts` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'SHORT'")
                db.execSQL("ALTER TABLE `contacts` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `contacts` SET `sortOrder` = `id`")
                db.execSQL("ALTER TABLE `call_history` ADD COLUMN `mode` TEXT NOT NULL DEFAULT 'SHORT'")
            }
        }

        fun getInstance(context: Context): RannaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RannaDatabase::class.java,
                    "ranna.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
