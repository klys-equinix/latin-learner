package com.example.latinlearner.data

import android.content.Context

/**
 * User study options. Stored in SharedPreferences, not in user.db or latin.db,
 * so app updates and database migrations never touch them.
 */
class StudyPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Maximum number of new (never studied) words introduced per day. */
    var newPerDay: Int
        get() = clampNewPerDay(prefs.getInt(KEY_NEW_PER_DAY, DEFAULT_NEW_PER_DAY))
        set(value) {
            prefs.edit().putInt(KEY_NEW_PER_DAY, clampNewPerDay(value)).apply()
        }

    companion object {
        const val DEFAULT_NEW_PER_DAY = 20
        const val MIN_NEW_PER_DAY = 0
        const val MAX_NEW_PER_DAY = 100

        private const val FILE = "study_prefs"
        private const val KEY_NEW_PER_DAY = "new_per_day"
    }
}

/** Keeps a daily new-word cap inside [StudyPrefs.MIN_NEW_PER_DAY]..[StudyPrefs.MAX_NEW_PER_DAY]. */
fun clampNewPerDay(value: Int): Int = value.coerceIn(StudyPrefs.MIN_NEW_PER_DAY, StudyPrefs.MAX_NEW_PER_DAY)
