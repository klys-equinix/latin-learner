package com.example.latinlearner.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.latinlearner.data.ChapterEntity
import com.example.latinlearner.data.IdiomEntity
import com.example.latinlearner.data.LatinDatabase
import com.example.latinlearner.data.Repository
import com.example.latinlearner.data.TextEntity
import com.example.latinlearner.data.VerseEntity
import com.example.latinlearner.data.WordInfo
import com.example.latinlearner.data.wordbase.WeeklyProgress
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

    var texts by mutableStateOf<List<TextEntity>>(emptyList())
        private set
    /** Id of the text being read. */
    var textId by mutableIntStateOf(prefs.getInt(KEY_TEXT, 0))
        private set
    /** Chapters of the current text, in order. */
    var chapters by mutableStateOf<List<ChapterEntity>>(emptyList())
        private set
    /** Global id of the chapter being read. */
    var chapterId by mutableIntStateOf(0)
        private set
    var verses by mutableStateOf<List<VerseEntity>>(emptyList())
        private set
    var idiomsByVerse by mutableStateOf<Map<Int, List<IdiomEntity>>>(emptyMap())
        private set
    /** Reading progress per text id. */
    var progress by mutableStateOf<Map<Int, TextProgress>>(emptyMap())
        private set
    var expandedVerseId by mutableStateOf<Int?>(null)
        private set
    var popup by mutableStateOf<WordPopup?>(null)
        private set
    var selectedWord by mutableStateOf<SelectedWord?>(null)
        private set

    /** Ids of verses marked read, across all texts. */
    val readVerseIds: StateFlow<Set<Int>> =
        wordbase.readVerseIds().stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Weekly goal progress; null until the goal row exists. */
    val weeklyProgress: StateFlow<WeeklyProgress?> =
        wordbase.weeklyProgress()
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Verses of the current chapter already handed to the store as passed, by index. */
    private var markedUpTo = 0

    init {
        viewModelScope.launch {
            texts = repository.texts()
            val known = texts.map { it.id }
            if (known.isNotEmpty() && textId !in known) activate(known.first())
            else activate(textId)
            combineReadProgress()
        }
    }

    /** Combines total verse counts (Latin DB) with read counts (wordbase DB) into per-text progress. */
    private fun combineReadProgress() {
        viewModelScope.launch {
            val totals = repository.verseCountsByText()
            wordbase.readCountsByText().collect { readCounts ->
                progress = combineProgress(texts, totals, readCounts)
            }
        }
    }

    /** Chapter number shown to the user. */
    val chapterNumber: Int get() = chapters.firstOrNull { it.id == chapterId }?.number ?: 1

    /**
     * Switches text. [lastScreenVerseIds] are the verses visible when the user left
     * from the text's last screen; they count as read.
     */
    fun selectText(id: Int, lastScreenVerseIds: List<Int> = emptyList()) {
        if (id == textId) return
        viewModelScope.launch {
            wordbase.markRead(lastScreenVerseIds)
            activate(id)
        }
    }

    /**
     * Switches chapter of the current text. [lastScreenVerseIds] are the verses visible when the user left
     * from the chapter's last screen; they count as read.
     */
    fun selectChapter(id: Int, lastScreenVerseIds: List<Int> = emptyList()) {
        viewModelScope.launch { wordbase.markRead(lastScreenVerseIds) }
        chapterId = id
        prefs.edit().putInt(chapterKey(textId), id).apply()
        resetSelection()
        load()
    }

    /**
     * Marks verses that have scrolled fully above the viewport. [firstVisibleIndex] is the
     * index of the first partly visible verse, so verses before it are gone.
     */
    fun markPassed(chapterId: Int, firstVisibleIndex: Int) {
        if (chapterId != this.chapterId) return
        if (verses.firstOrNull()?.chapterId != chapterId) return // verses still loading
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

    /** Makes text [id] current and restores its last chapter (first chapter if none). */
    private suspend fun activate(id: Int) {
        textId = id
        prefs.edit().putInt(KEY_TEXT, id).apply()
        chapters = repository.chapters(id)
        val saved = prefs.getInt(chapterKey(id), -1)
        chapterId = chapters.firstOrNull { it.id == saved }?.id ?: chapters.firstOrNull()?.id ?: 0
        resetSelection()
        load()
    }

    private fun resetSelection() {
        expandedVerseId = null
        popup = null
        selectedWord = null
        markedUpTo = 0
    }

    private fun load() {
        val c = chapterId
        viewModelScope.launch {
            val v = repository.verses(c)
            val i = repository.idioms(c).groupBy { it.verseId }
            if (chapterId == c) {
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
        const val KEY_TEXT = "text"

        fun chapterKey(textId: Int) = "chapter_id_$textId"
    }
}
