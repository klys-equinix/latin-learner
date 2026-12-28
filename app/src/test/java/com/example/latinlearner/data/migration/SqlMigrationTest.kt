package com.example.latinlearner.data.migration

import org.junit.Assert.assertEquals
import org.junit.Test

class SqlMigrationTest {

    @Test
    fun singleStatementWithCommentIsKeptWhole() {
        val sql = """
            -- Migration 2 -> 3: adds text_id to read_verses.
            -- Only one text (id 1) existed when these rows were written.
            ALTER TABLE `read_verses` ADD COLUMN `text_id` INTEGER NOT NULL DEFAULT 1;
        """.trimIndent()
        assertEquals(
            listOf("ALTER TABLE `read_verses` ADD COLUMN `text_id` INTEGER NOT NULL DEFAULT 1"),
            splitStatements(sql),
        )
    }

    @Test
    fun multiLineStatementKeepsInternalNewlines() {
        val sql = """
            CREATE TABLE IF NOT EXISTS `word_contexts` (
                `form` TEXT NOT NULL,
                `verse_id` INTEGER NOT NULL,
                PRIMARY KEY(`form`, `verse_id`)
            );
        """.trimIndent()
        val statements = splitStatements(sql)
        assertEquals(1, statements.size)
        assertEquals(true, statements[0].contains("`form` TEXT NOT NULL,\n    `verse_id`"))
    }

    @Test
    fun multipleStatementsAreSplitAndEmptiesDropped() {
        val sql = """
            -- comment line
            CREATE TABLE `a` (`id` INTEGER NOT NULL);

            DROP TABLE `a`;
            -- trailing comment
        """.trimIndent()
        assertEquals(
            listOf(
                "CREATE TABLE `a` (`id` INTEGER NOT NULL)",
                "DROP TABLE `a`",
            ),
            splitStatements(sql),
        )
    }
}
