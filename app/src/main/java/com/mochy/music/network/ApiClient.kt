package com.mochy.music.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiClient(cacheDir: File, private val baseUrl: () -> String) {
    private val cache = Cache(File(cacheDir, "api"), 10L * 1024 * 1024)
    private val http = OkHttpClient.Builder().cache(cache)
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    suspend fun get(path: String, query: Map<String, String> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val url = (baseUrl().trimEnd('/') + path).toHttpUrlOrNull()
                ?: throw IOException("Alamat server tidak valid. Periksa Settings.")
            val full = url.newBuilder().apply { query.forEach { addQueryParameter(it.key, it.value) } }.build()
            http.newCall(Request.Builder().url(full).build()).execute().use { r ->
                val json = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
                if (!r.isSuccessful || json == null)
                    throw IOException(json?.optString("error")?.ifEmpty { null } ?: "Server error ${r.code}")
                json
            }
        }

    suspend fun clearCache() = withContext(Dispatchers.IO) { cache.evictAll() }
}
