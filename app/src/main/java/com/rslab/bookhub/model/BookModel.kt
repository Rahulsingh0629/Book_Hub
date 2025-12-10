package com.rslab.bookhub.model

data class Author(
    val name: String,
    val birth_year: Int? = null,
    val death_year: Int? = null
)

data class Book(
    val id: Int,
    val title: String,
    val authors: List<Author>? = null,
    val subjects: List<String>? = null,
    val bookshelves: List<String>? = null,
    val languages: List<String>? = null,
    val formats: Map<String, String>? = null,
    val download_count: Int? = null,

    val category: String? = null
)
