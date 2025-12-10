package com.rslab.bookhub.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rslab.bookhub.data.BookDto
import com.rslab.bookhub.data.BookRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class CategoryUi(val name: String, val books: List<BookDto>)

data class BooksUiState(
    val allBooks: List<BookDto> = emptyList(),
    val mostPopular: List<BookDto> = emptyList(),
    val trending: List<BookDto> = emptyList(),
    val categories: List<CategoryUi> = emptyList()
)

/**
 * Simplified BookViewModel with download-related functionality removed.
 * Keeps JSON loading and compatibility flows.
 */
class BookViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BooksUiState())
    val uiState: StateFlow<BooksUiState> = _uiState

    // compatibility flows (if used elsewhere)
    val popularBooks = MutableStateFlow<List<BookDto>>(emptyList())
    val readableBooks = MutableStateFlow<List<BookDto>>(emptyList())
    val trendingBooks = MutableStateFlow<List<BookDto>>(emptyList())

    // ---------------- JSON loading ----------------
    fun loadBooks(context: Context, filename: String = "books.json") {
        viewModelScope.launch(Dispatchers.IO) {
            val repo = BookRepository(context)
            val all = repo.loadAllBooksFromAssets(filename)

            // compute popular / trending heuristics
            val mostPopular = all.sortedByDescending { it.download_count }.take(20)
            val trending = all.sortedBy { it.title.length }.take(20) // placeholder
            val readable = all.filter { it.formats.keys.any { k -> k.contains("text/plain") || k.contains("html") } }.take(20)

            // group categories by bookshelves trimmed ("Category: X" -> "X")
            val shelfToBooks = mutableMapOf<String, MutableList<BookDto>>()
            for (b in all) {
                if (b.bookshelves.isEmpty()) {
                    shelfToBooks.getOrPut("Uncategorized") { mutableListOf() }.add(b)
                } else {
                    for (shelf in b.bookshelves) {
                        val clean = shelf.removePrefix("Category: ").trim()
                        shelfToBooks.getOrPut(clean.ifEmpty { "Other" }) { mutableListOf() }.add(b)
                    }
                }
            }

            val categories = shelfToBooks.map { CategoryUi(it.key, it.value) }
                .sortedByDescending { it.books.size } // show larger categories first

            _uiState.value = BooksUiState(
                allBooks = all,
                mostPopular = mostPopular,
                trending = trending,
                categories = categories
            )

            // update compatibility flows
            popularBooks.value = mostPopular
            trendingBooks.value = trending
            readableBooks.value = readable
        }
    }

    // ---------------- Favorites (optional) ----------------
    // If you had favorites backed by Room, remove or keep as needed.
    // Placeholder toggleFavorite kept as in-memory behavior (or remove entirely).
    private val _favorites = MutableStateFlow<List<BookDto>>(emptyList())
    val favorites: StateFlow<List<BookDto>> = _favorites

    fun toggleFavorite(book: BookDto) {
        viewModelScope.launch {
            val current = _favorites.value.toMutableList()
            val idx = current.indexOfFirst { it.id == book.id }
            if (idx >= 0) current.removeAt(idx) else current.add(0, book)
            _favorites.value = current
        }
    }
}
