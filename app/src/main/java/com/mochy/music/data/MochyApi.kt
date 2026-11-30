package com.mochy.music.data

import com.mochy.music.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Path
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

interface MochyApi {
    @GET("api/search") suspend fun search(@Query("q") query: String, @Query("type") type: String = "songs"): SearchResponse
    @GET("api/trending") suspend fun trending(): SearchResponse
    @GET("api/recommendations") suspend fun recommendations(): SearchResponse
    @GET("api/lyrics/{trackId}") suspend fun lyrics(@Path("trackId") id: String): LyricsResponse
    companion object {
        fun create(): MochyApi {
            val log = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            val client = OkHttpClient.Builder().addInterceptor(log)
                .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
            return Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL)
                .client(client).addConverterFactory(GsonConverterFactory.create()).build()
                .create(MochyApi::class.java)
        }
    }
}
