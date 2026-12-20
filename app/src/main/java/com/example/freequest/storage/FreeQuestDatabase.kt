package com.example.freequest.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ResourceEntity::class,
        SavedEntryEntity::class,
        ConnectorEntity::class,
        CrawlQueueEntity::class,
        CrawlLogEntity::class,
        SavedSearchEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FreeQuestDatabase : RoomDatabase() {
    abstract fun dao(): FreeQuestDao

    companion object {
        const val DB_NAME = "freequest_ledger.db"

        /** Placeholder migration hook proving clean non-destructive schema evolution. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for future schema additions without destructive resets.
            }
        }

        @Volatile
        private var instance: FreeQuestDatabase? = null

        fun getInstance(context: Context): FreeQuestDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FreeQuestDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
