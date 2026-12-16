package com.example.latinlearner.ui.study

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.latinlearner.data.wordbase.WordbaseItem
import com.example.latinlearner.data.wordbase.WordbaseRepository
import kotlinx.coroutines.launch

/** Label of a chapter for the wordbase list: its text and its number. */
data class ChapterLabel(val textTitle: String, val number: Int)

/** Wordbase list (Słownik): remove or restore items, remove whole chapters. */
class WordbaseViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WordbaseRepository.create(app)

    var items by mutableStateOf<List<WordbaseItem>>(emptyList())
        private set

    /** Chapter id to its label. */
    var chapterLabels by mutableStateOf<Map<Int, ChapterLabel>>(emptyMap())
        private set

    fun reload() {
        viewModelScope.launch {
            val titles = repo.texts().associate { it.id to it.title }
            chapterLabels = repo.allChapters().associate { c ->
                c.id to ChapterLabel(titles[c.textId].orEmpty(), c.number)
            }
            items = repo.wordbase()
        }
    }

    fun removeItem(key: String) {
        viewModelScope.launch {
            repo.setExcluded(key, excluded = true)
            items = repo.wordbase()
        }
    }

    fun restoreItem(key: String) {
        viewModelScope.launch {
            repo.setExcluded(key, excluded = false)
            items = repo.wordbase()
        }
    }

    fun removeChapter(chapterId: Int) {
        viewModelScope.launch {
            repo.unmarkChapter(chapterId)
            items = repo.wordbase()
        }
    }
}
