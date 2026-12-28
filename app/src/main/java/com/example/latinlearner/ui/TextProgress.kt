package com.example.latinlearner.ui

import com.example.latinlearner.data.TextEntity

/** Verses of one text marked read, out of all its verses. */
data class TextProgress(val read: Int, val total: Int)

/** Pairs per-text read counts (wordbase DB) with per-text totals (Latin DB). */
fun combineProgress(
    texts: List<TextEntity>,
    totals: Map<Int, Int>,
    readCounts: Map<Int, Int>,
): Map<Int, TextProgress> = texts.associate { t ->
    t.id to TextProgress(readCounts[t.id] ?: 0, totals[t.id] ?: 0)
}

/** Share of the text's verses marked read, in 0..1; 0 when the text has no verses. */
fun TextProgress.readFraction(): Float =
    if (total <= 0) 0f else (read.toFloat() / total).coerceIn(0f, 1f)
