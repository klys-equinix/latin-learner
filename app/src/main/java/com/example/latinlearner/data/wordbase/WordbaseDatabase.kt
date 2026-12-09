package com.example.latinlearner.data.wordbase

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * User progress: read verses, excluded wordbase items, FSRS cards, review log and word contexts.
 * Separate from latin.db so rebuilding the content asset does not erase progress.
 */
@Database(
    entities = [
        ReadVerseEntity::class,
        ExcludedItemEntity::class,
        CardEntity::class,
        ReviewLogEntity::class,
        WordContextEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class WordbaseDatabase : RoomDatabase() {
    abstract fun dao(): WordbaseDao

    companion object {
        /** Adds word_contexts; existing progress is kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `word_contexts` (" +
                        "`form` TEXT NOT NULL, " +
                        "`verse_id` INTEGER NOT NULL, " +
                        "`phrase` TEXT NOT NULL, " +
                        "`hit_start` INTEGER NOT NULL, " +
                        "`hit_end` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`form`, `verse_id`))",
                )
            }
        }

        @Volatile
        private var instance: WordbaseDatabase? = null

        fun get(context: Context): WordbaseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WordbaseDatabase::class.java,
                    "user.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
