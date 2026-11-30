package com.mochy.music.data

import com.mochy.music.domain.*
import com.mochy.music.lyrics.LrcParser
import com.mochy.music.network.ApiClient

class RemoteMusicRepository(private val api: ApiClient) : MusicRepository {
    override suspend fun search(query: String, filter: String) =
        api.get("/search", mapOf("q" to query, "filter" to filter)).optJSONArray("items").items()

    override suspend fun list(path: String) = api.get(path).optJSONArray("items").items()

    override suspend fun detail(type: String, id: String): Detail {
        val j = api.get("/${type}s/$id")
        return Detail(j.optString("title"), j.optString("subtitle"), j.optString("image"),
            j.optJSONArray("items").items(), j.optJSONArray("albums").items())
    }

    override suspend fun lyrics(title: String, artist: String): Lyrics? {
        val j = api.get("/lyrics", mapOf("title" to title, "artist" to artist))
        if (!j.optBoolean("found")) return null
        return Lyrics(LrcParser.parse(j.optString("synced")), j.optString("plain"), j.optString("source"))
    }
}
