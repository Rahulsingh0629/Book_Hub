package com.rslab.bookhub.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rslab.bookhub.data.CategoryKey
import com.rslab.bookhub.data.WordRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.*

data class PuzzleUiState(
    val word: String = "",
    val level: Int = 1,
    val backgroundUrl: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val category: CategoryKey = CategoryKey.EASY
)

class WordPuzzleViewModel(
    private val repo: WordRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PuzzleUiState())
    val uiState: StateFlow<PuzzleUiState> = _uiState

    // keep last request params for retry
    private var lastMinLen: Int = 4
    private var lastMaxLen: Int = 8
    private var lastCategory: CategoryKey = CategoryKey.EASY
    private var lastAdvanceLevel: Boolean = true
    private var lastWasInitial: Boolean = true

    /**
     * Load initial puzzle for a category and length range.
     */
    fun loadInitial(category: CategoryKey = CategoryKey.EASY, minLen: Int = 4, maxLen: Int = 8) {
        lastMinLen = minLen
        lastMaxLen = maxLen
        lastCategory = category
        lastAdvanceLevel = false
        lastWasInitial = true

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            try {
                val word = repo.fetchRandomWord(category, minLen, maxLen)
                val bg = repo.picsumUrlForLevel(1)
                _uiState.value = PuzzleUiState(word = word.uppercase(Locale.ROOT), level = 1, backgroundUrl = bg, loading = false, error = null, category = category)
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(loading = false, error = "Unable to load words: ${t.message}")
            }
        }
    }

    /**
     * Load the next puzzle. If advanceLevel is true, increment level, else keep same level.
     */
    fun loadNextLevel(advanceLevel: Boolean = true, category: CategoryKey = CategoryKey.EASY, minLen: Int = 4, maxLen: Int = 8) {
        // save last
        lastMinLen = minLen
        lastMaxLen = maxLen
        lastCategory = category
        lastAdvanceLevel = advanceLevel
        lastWasInitial = false

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            val candidateLevel = if (advanceLevel) (_uiState.value.level + 1) else _uiState.value.level
            try {
                val word = repo.fetchRandomWord(category, minLen, maxLen)
                val bg = repo.picsumUrlForLevel(candidateLevel)
                _uiState.value = PuzzleUiState(word = word.uppercase(Locale.ROOT), level = candidateLevel, backgroundUrl = bg, loading = false, error = null, category = category)
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(loading = false, error = "Unable to fetch new word: ${t.message}")
            }
        }
    }

    /**
     * Load deterministic Daily Challenge word for given category. Does NOT alter level.
     */
    fun loadDailyChallenge(category: CategoryKey = CategoryKey.EASY, minLen: Int = 4, maxLen: Int = 12) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, error = null)
            try {
                val word = repo.dailyChallengeWord(category, minLen, maxLen)
                val bg = repo.picsumUrlForLevel(777) // pick a fixed seed/level for daily background
                _uiState.value = PuzzleUiState(word = word.uppercase(Locale.ROOT), level = _uiState.value.level, backgroundUrl = bg, loading = false, error = null, category = category)
            } catch (t: Throwable) {
                _uiState.value = _uiState.value.copy(loading = false, error = "Daily challenge unavailable: ${t.message}")
            }
        }
    }

    fun retryLast() {
        if (lastWasInitial) loadInitial(lastCategory, lastMinLen, lastMaxLen)
        else loadNextLevel(lastAdvanceLevel, lastCategory, lastMinLen, lastMaxLen)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
