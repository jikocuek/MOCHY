package com.mochy.music.data

import com.mochy.music.domain.Item
import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.toItem() = Item(
    optString("type"), optString("id"), optString("title"),
    optString("subtitle"), optString("image"), optString("album")
)
fun Item.toJson(): JSONObject = JSONObject().put("type", type).put("id", id).put("title", title)
    .put("subtitle", subtitle).put("image", image).put("album", album)
fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else List(length()) { getJSONObject(it) }
fun JSONArray?.items(): List<Item> = objects().map { it.toItem() }
fun List<Item>.toJsonArray() = JSONArray(map { it.toJson() })
