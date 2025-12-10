package com.rslab.bookhub.data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json


class BookRepository(private val context: Context) {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun loadAllBooksFromAssets(filename: String = "books.json"): List<BookDto> {
        return try {
            val jsonString = context.assets
                .open(filename)
                .bufferedReader()
                .use { it.readText() }

            // IMPORTANT: use jsonString here
            jsonParser.decodeFromString<List<BookDto>>(jsonString)

        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
