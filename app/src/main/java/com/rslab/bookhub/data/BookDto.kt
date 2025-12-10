package com.rslab.bookhub.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BookDto(
    @SerialName("id") val id: Int,
    @SerialName("title") val title: String,
    @SerialName("authors") val authors: List<AuthorDto> = emptyList(),
    @SerialName("bookshelves") val bookshelves: List<String> = emptyList(),
    @SerialName("formats") val formats: Map<String, String> = emptyMap(),
    @SerialName("download_count") val download_count: Int = 0
)

@Serializable
data class AuthorDto(
    @SerialName("name") val name: String? = ""
)
