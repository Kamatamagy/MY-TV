package com.example.federaltv.data

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET

interface TvApiService {
    @GET("api/tv/channels")
    suspend fun getChannels(): TvResponse
}

object ApiClient {
    private const val BASE_URL = "https://your-api-domain.com"

    private val json = Json { ignoreUnknownKeys = true }

    val service: TvApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(TvApiService::class.java)
}
