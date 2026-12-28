package com.example.latinlearner.data

class Repository(private val dao: LatinDao) {
    suspend fun texts(): List<TextEntity> = dao.texts()
    suspend fun chapters(textId: Int): List<ChapterEntity> = dao.chaptersOfText(textId)
    suspend fun verseCountsByText(): Map<Int, Int> = dao.verseCountsByText().associate { it.textId to it.count }
    suspend fun verses(chapterId: Int): List<VerseEntity> = dao.versesOfChapter(chapterId)
    suspend fun idioms(chapterId: Int): List<IdiomEntity> = dao.idiomsOfChapter(chapterId)
    suspend fun wordInfo(form: String): WordInfo? = dao.findForm(form)
}
