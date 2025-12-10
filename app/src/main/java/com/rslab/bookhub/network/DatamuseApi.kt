package com.rslab.bookhub.network

import retrofit2.http.GET
import retrofit2.http.Query

data class DatamuseWordDto(val word: String, val score: Int? = null)

interface DatamuseApi {
    /**
     * sp = pattern (e.g. "????" for 4-letter words)
     * max = number of results
     * ml = meaning like (optional)
     */
    @GET("words")
    suspend fun words(
        @Query("sp") pattern: String? = null,
        @Query("ml") meaningLike: String? = null,
        @Query("max") max: Int = 100
    ): List<DatamuseWordDto>
}
