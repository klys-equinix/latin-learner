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

/** Wordbase list (Słownik): remove or restore items, remove whole chapters. */
class WordbaseViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WordbaseRepository.create(app)

    var items by mutableStateOf<List<WordbaseItem>>(emptyList())
        private set

    fun reload() {
        viewModelScope.launch { items = repo.wordbase() }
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

    fun removeChapter(chapter: Int) {
        viewModelScope.launch {
            repo.unmarkChapter(chapter)
            items = repo.wordbase()
        }
    }
}
