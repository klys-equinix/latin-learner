package com.example.latinlearner.data.migration

import android.content.res.AssetManager
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Runs a versioned SQL changelog script (Liquibase/Flyway-style `V<version>__<name>.sql`)
 * from `assets/migrations/`, keeping migration SQL out of database code.
 *
 * Statements are split on semicolons and `--` starts a line comment, so scripts
 * must not contain triggers or semicolons inside string literals.
 */
class SqlMigration(assets: AssetManager, from: Int, to: Int, script: String) : Migration(from, to) {

    private val statements: List<String> =
        assets.open("migrations/$script").bufferedReader().use { it.readText() }.let(::splitStatements)

    override fun migrate(db: SupportSQLiteDatabase) {
        statements.forEach(db::execSQL)
    }
}

internal fun splitStatements(sql: String): List<String> = sql
    .lines()
    .map { it.substringBefore("--") }
    .joinToString("\n")
    .split(";")
    .map { it.trim() }
    .filter { it.isNotEmpty() }
