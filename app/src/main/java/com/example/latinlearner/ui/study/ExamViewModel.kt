package com.example.latinlearner.ui.study

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.latinlearner.R
import com.example.latinlearner.data.StudyPrefs
import com.example.latinlearner.data.wordbase.CardEntity
import com.example.latinlearner.data.wordbase.WordbaseItem
import com.example.latinlearner.data.wordbase.WordbaseRepository
import com.example.latinlearner.data.wordbase.cardState
import com.example.latinlearner.fsrs.CardState
import com.example.latinlearner.fsrs.Grade
import com.example.latinlearner.fsrs.MINUTE_MS
import com.example.latinlearner.ui.WordPopup
import kotlinx.coroutines.launch
import kotlin.math.max

data class ExamCard(val item: WordbaseItem, val card: CardEntity)

/** Runs the Słówka exam: learning cards first, then due reviews, then new cards up to the daily cap. */
class ExamViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WordbaseRepository.create(app)
    private val prefs = StudyPrefs(app)

    /** Newly introduced cards per day, set by the user. */
    var newPerDay by mutableStateOf(prefs.newPerDay)
        private set

    var loading by mutableStateOf(true)
        private set
    var queue by mutableStateOf<List<ExamCard>>(emptyList())
        private set
    var revealed by mutableStateOf(false)
        private set
    /** Button labels for the current card, e.g. "10 min" or "3 d". */
    var intervals by mutableStateOf<Map<Grade, String>>(emptyMap())
        private set

    val current: ExamCard? get() = queue.firstOrNull()

    /** Dictionary sheet for a word tapped in a context phrase (same sheet as the reader). */
    var popup by mutableStateOf<WordPopup?>(null)
        private set

    fun lookup(form: String) {
        viewModelScope.launch { popup = WordPopup(form, repo.wordInfo(form), idiom = null) }
    }

    fun dismissPopup() {
        popup = null
    }

    fun reload() {
        viewModelScope.launch {
            loading = true
            val items = repo.wordbase().filterNot { it.excluded }
            val cards = repo.cardsFor(items)
            val now = System.currentTimeMillis()
            val all = items.mapNotNull { item -> cards[item.key]?.let { ExamCard(item, it) } }

            val learning = all.filter { it.card.cardState != CardState.NEW && it.card.cardState != CardState.REVIEW }
                .filter { it.card.due <= now }
                .sortedBy { it.card.due }
            val reviews = all.filter { it.card.cardState == CardState.REVIEW && it.card.due <= now }
                .sortedBy { it.card.due }
            val newLimit = max(0, newPerDay - repo.newReviewsToday())
            val news = all.filter { it.card.cardState == CardState.NEW }.take(newLimit)

            queue = learning + reviews + news
            revealed = false
            loading = false
            refreshIntervals()
        }
    }

    /**
     * Removes the current item from the wordbase used by the exam (same as "Usuń" in Słownik).
     * It stays in the dictionary and can be restored from Słownik.
     */
    fun removeCurrent() {
        val current = queue.firstOrNull() ?: return
        viewModelScope.launch {
            repo.setExcluded(current.item.key, excluded = true)
            queue = queue.filterNot { it.item.key == current.item.key }
            revealed = false
            refreshIntervals()
        }
    }

    /** Saves the daily new-word cap and rebuilds the queue with it. */
    fun changeNewPerDay(value: Int) {
        prefs.newPerDay = value
        newPerDay = prefs.newPerDay
        reload()
    }

    fun reveal() {
        revealed = true
    }

    fun answer(grade: Grade) {
        val current = queue.firstOrNull() ?: return
        viewModelScope.launch {
            val updated = repo.review(current.item.key, grade)
            val now = System.currentTimeMillis()
            val rest = queue.drop(1)
            // Short learning steps come back in this session; longer ones wait for the next session.
            val again = updated.cardState != CardState.REVIEW && updated.due <= now + 15 * MINUTE_MS
            queue = if (again) rest + ExamCard(current.item, updated) else rest
            revealed = false
            refreshIntervals()
        }
    }

    private fun refreshIntervals() {
        val card = current ?: run {
            intervals = emptyMap()
            return
        }
        val app = getApplication<Application>()
        intervals = repo.previewDelays(card.card).mapValues { (_, ms) -> formatDelay(app.resources, ms) }
    }
}

/** Human-readable delay, e.g. "10 min", "3 d", "2 mies.". */
internal fun formatDelay(resources: android.content.res.Resources, ms: Long): String {
    val minutes = ms / MINUTE_MS
    return when {
        minutes < 60 -> resources.getString(R.string.unit_minutes, max(1L, minutes))
        minutes < 60 * 24 -> resources.getString(R.string.unit_hours, minutes / 60)
        minutes < 60 * 24 * 30 -> resources.getString(R.string.unit_days, minutes / (60 * 24))
        minutes < 60 * 24 * 365 -> resources.getString(R.string.unit_months, minutes / (60 * 24 * 30))
        else -> resources.getString(R.string.unit_years, minutes / (60 * 24 * 365))
    }
}
