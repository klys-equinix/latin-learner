package com.example.latinlearner.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VerseEntity::class, LemmaEntity::class, FormEntity::class, IdiomEntity::class],
    version = 1,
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
                ).createFromAsset("database/latin.db").build().also { instance = it }
            }
    }
}
