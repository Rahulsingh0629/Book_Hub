package com.rslab.bookhub.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.rslab.bookhub.data.WordRepository

class WordPuzzleViewModelFactory(private val repo: WordRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WordPuzzleViewModel::class.java)) {
            return WordPuzzleViewModel(repo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
