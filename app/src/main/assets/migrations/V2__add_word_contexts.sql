-- Migration 1 -> 2: adds word_contexts; existing progress is kept.
CREATE TABLE IF NOT EXISTS `word_contexts` (
    `form` TEXT NOT NULL,
    `verse_id` INTEGER NOT NULL,
    `phrase` TEXT NOT NULL,
    `hit_start` INTEGER NOT NULL,
    `hit_end` INTEGER NOT NULL,
    PRIMARY KEY(`form`, `verse_id`)
);
