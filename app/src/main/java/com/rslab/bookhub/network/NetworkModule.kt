package com.rslab.bookhub.network

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    // NOTE: base URL must end with a trailing slash
    private const val DATAMUSE_BASE = "https://api.datamuse.com/"

    private val logging = HttpLoggingInterceptor { msg -> Log.d("HTTP", msg) }.apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val api: DatamuseApi by lazy {
        Retrofit.Builder()
            .baseUrl(DATAMUSE_BASE)                // <-- correct: domain + trailing '/'
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()
            .create(DatamuseApi::class.java)
    }
}
