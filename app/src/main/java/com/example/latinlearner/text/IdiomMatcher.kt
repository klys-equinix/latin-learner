package com.example.latinlearner.text

/** Item whose span `[start, end)` contains [offset]; shortest span wins when several overlap. */
fun <T> findIdiom(idioms: List<T>, offset: Int, start: (T) -> Int, end: (T) -> Int): T? =
    idioms
        .filter { offset >= start(it) && offset < end(it) }
        .minByOrNull { end(it) - start(it) }
