package com.example.latinlearner.data.wordbase

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.latinlearner.data.migration.SqlMigration

/**
 * User progress: read verses, excluded wordbase items, FSRS cards, review log and word contexts.
 * Separate from latin.db so rebuilding the content asset does not erase progress.
 *
 * Migration SQL lives in versioned changelog scripts under assets/migrations/,
 * executed here through [SqlMigration].
 */
@Database(
    entities = [
        ReadVerseEntity::class,
        ExcludedItemEntity::class,
        CardEntity::class,
        ReviewLogEntity::class,
        WordContextEntity::class,
        WeeklyGoalEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class WordbaseDatabase : RoomDatabase() {
    abstract fun dao(): WordbaseDao

    companion object {
        @Volatile
        private var instance: WordbaseDatabase? = null

        fun get(context: Context): WordbaseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WordbaseDatabase::class.java,
                    "user.db",
                ).addMigrations(
                    SqlMigration(context.assets, 1, 2, "V2__add_word_contexts.sql"),
                    SqlMigration(context.assets, 2, 3, "V3__add_text_id_to_read_verses.sql"),
                    SqlMigration(context.assets, 3, 4, "V4__add_weekly_goal.sql"),
                ).build().also { instance = it }
            }
    }
}
