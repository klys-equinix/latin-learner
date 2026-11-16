package com.example.latinlearner.data

class Repository(private val dao: LatinDao) {
    suspend fun verses(chapter: Int): List<VerseEntity> = dao.versesByChapter(chapter)
    suspend fun chapterCount(): Int = dao.chapterCount()
    suspend fun idioms(chapter: Int): List<IdiomEntity> = dao.idiomsByChapter(chapter)
    suspend fun wordInfo(form: String): WordInfo? = dao.findForm(form)
}
