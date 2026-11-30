package com.mochy.music.player

import com.mochy.music.domain.Item

enum class Repeat { OFF, ALL, ONE }

data class PlayQueue(
    val songs: List<Item> = emptyList(), val index: Int = -1,
    val shuffle: Boolean = false, val repeat: Repeat = Repeat.OFF,
    val played: Set<Int> = emptySet()
) {
    val current: Item? get() = songs.getOrNull(index)
    fun at(i: Int) = copy(index = i, played = played + i)
    /** null berarti antrean sudah habis */
    fun next(): PlayQueue? {
        if (songs.isEmpty()) return null
        if (shuffle) {
            val left = songs.indices.filter { it !in played && it != index }
            if (left.isNotEmpty()) return at(left.random())
            if (repeat != Repeat.ALL || songs.size < 2) return null
            val i = songs.indices.filter { it != index }.random()
            return copy(index = i, played = setOf(i))
        }
        if (index + 1 < songs.size) return at(index + 1)
        return if (repeat == Repeat.ALL) at(0) else null
    }
    fun previous() = if (index > 0) at(index - 1) else this
    fun add(song: Item) = if (songs.any { it.id == song.id }) this else copy(songs = songs + song)
    fun remove(i: Int): PlayQueue {
        if (i == index || i !in songs.indices) return this
        return copy(songs = songs.filterIndexed { n, _ -> n != i },
            index = if (i < index) index - 1 else index,
            played = played.filter { it != i }.map { if (it > i) it - 1 else it }.toSet())
    }
}
