package com.example.latinlearner.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TextEntity::class,
        ChapterEntity::class,
        VerseEntity::class,
        LemmaEntity::class,
        FormEntity::class,
        IdiomEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class LatinDatabase : RoomDatabase() {
    abstract fun dao(): LatinDao

    companion object {
        @Volatile
        private var instance: LatinDatabase? = null

        fun get(context: Context): LatinDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LatinDatabase::class.java,
                    "latin.db",
                )
                    .createFromAsset("database/latin.db")
                    // Content only, no user data: an older bundled copy is simply replaced.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { instance = it }
            }
    }
}
