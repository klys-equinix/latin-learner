package com.example.latinlearner.text

data class Token(val text: String, val start: Int, val end: Int) {
    /** Dictionary key; same normalisation as tools/build_db.py. */
    val key: String get() = text.lowercase()
}

private val TOKEN_REGEX = Regex("[A-Za-zÆÅæœ]+")

fun tokenize(latin: String): List<Token> =
    TOKEN_REGEX.findAll(latin).map { Token(it.value, it.range.first, it.range.last + 1) }.toList()
