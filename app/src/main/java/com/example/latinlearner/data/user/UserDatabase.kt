package com.example.latinlearner.data.user

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * User progress: read verses, excluded wordbase items, FSRS cards and review log.
 * Separate from latin.db so rebuilding the content asset does not erase progress.
 */
@Database(
    entities = [ReadVerseEntity::class, ExcludedItemEntity::class, CardEntity::class, ReviewLogEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    companion object {
        @Volatile
        private var instance: UserDatabase? = null

        fun get(context: Context): UserDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    "user.db",
                ).build().also { instance = it }
            }
    }
}
