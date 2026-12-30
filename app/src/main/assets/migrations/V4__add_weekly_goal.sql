-- Migration 3 -> 4: adds the weekly reading goal (single row, id = 1).
CREATE TABLE IF NOT EXISTS `weekly_goal` (
    `id` INTEGER NOT NULL,
    `stored_at` INTEGER NOT NULL,
    `verse_count` INTEGER NOT NULL,
    `overridden` INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
);
