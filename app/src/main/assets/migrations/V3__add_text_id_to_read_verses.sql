-- Migration 2 -> 3: adds text_id to read_verses.
-- Only one text (id 1) existed when these rows were written, so the column
-- default backfills every existing row with that text.
ALTER TABLE `read_verses` ADD COLUMN `text_id` INTEGER NOT NULL DEFAULT 1;
