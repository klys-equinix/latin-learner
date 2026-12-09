package com.example.latinlearner.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.LatinDatabase
import com.example.latinlearner.data.Repository
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.data.WordInfo
import com.example.latinlearner.data.wordbase.WordbaseRepository
import com.example.latinlearner.text.Token
import com.example.latinlearner.text.findIdiom
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.min

data class SelectedWord(val verseId: Int, val start: Int)

data class WordPopup(val word: String, val wordInfo: WordInfo?, val idiom: IdiomEntity?)

class ReaderViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = Repository(LatinDatabase.get(app).dao())
    private val wordbase = WordbaseRepository.create(app)
    private val prefs = app.getSharedPreferences("reader", Context.MODE_PRIVATE)

    var chapter by mutableIntStateOf(prefs.getInt(KEY_CHAPTER, 1))
        private set
    var chapterCount by mutableIntStateOf(24)
        private set
    var verses by mutableStateOf<List<VerseEntity>>(emptyList())
        private set
    var idiomsByVerse by mutableStateOf<Map<Int, List<IdiomEntity>>>(emptyMap())
        private set
    var expandedVerseId by mutableStateOf<Int?>(null)
        private set
    var popup by mutableStateOf<WordPopup?>(null)
        private set
    var selectedWord by mutableStateOf<SelectedWord?>(null)
        private set

    /** Ids of verses marked read, across all chapters. */
    val readVerseIds: StateFlow<Set<Int>> =
        wordbase.readVerseIds().stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Verses of the current chapter already handed to the store as passed, by index. */
    private var markedUpTo = 0

    init {
        viewModelScope.launch { chapterCount = repository.chapterCount() }
        load(chapter)
    }

    /**
     * Switches chapter. [lastScreenVerseIds] are the verses visible when the user left
     * from the chapter's last screen; they count as read.
     */
    fun selectChapter(value: Int, lastScreenVerseIds: List<Int> = emptyList()) {
        viewModelScope.launch { wordbase.markRead(lastScreenVerseIds) }
        chapter = value
        prefs.edit().putInt(KEY_CHAPTER, value).apply()
        expandedVerseId = null
        popup = null
        selectedWord = null
        markedUpTo = 0
        load(value)
    }

    /**
     * Marks verses that have scrolled fully above the viewport. [firstVisibleIndex] is the
     * index of the first partly visible verse, so verses before it are gone.
     */
    fun markPassed(chapter: Int, firstVisibleIndex: Int) {
        if (chapter != this.chapter || verses.firstOrNull()?.chapter != chapter) return
        val upTo = min(firstVisibleIndex, verses.size)
        if (upTo <= markedUpTo) return
        val passed = verses.subList(markedUpTo, upTo).map { it.id }
        markedUpTo = upTo
        viewModelScope.launch { wordbase.markRead(passed) }
    }

    /** Long press on a read verse: mark it unread again. */
    fun unmarkVerse(verseId: Int) {
        viewModelScope.launch { wordbase.unmarkRead(listOf(verseId)) }
    }

    private fun load(value: Int) {
        viewModelScope.launch {
            val v = repository.verses(value)
            val i = repository.idioms(value).groupBy { it.verseId }
            if (chapter == value) {
                verses = v
                idiomsByVerse = i
            }
        }
    }

    fun toggleVerse(verseId: Int) {
        expandedVerseId = if (expandedVerseId == verseId) null else verseId
    }

    fun onWordTap(verse: VerseEntity, token: Token) {
        val idiom = findIdiom(
            idiomsByVerse[verse.id].orEmpty(), token.start, { it.startChar }, { it.endChar },
        )
        selectedWord = SelectedWord(verse.id, token.start)
        viewModelScope.launch {
            popup = WordPopup(token.text, repository.wordInfo(token.key), idiom)
        }
    }

    fun dismissPopup() {
        popup = null
        selectedWord = null
    }

    private companion object {
        const val KEY_CHAPTER = "chapter"
    }
}
