package com.mochy.music.lyrics

import com.mochy.music.domain.LyricLine

object LrcParser {
    private val line = Regex("""^\[(\d+):(\d+(?:\.\d+)?)](.*)$""")
    fun parse(lrc: String): List<LyricLine> = lrc.lines().mapNotNull {
        line.find(it.trim())?.destructured?.let { (m, s, text) ->
            LyricLine(m.toLong() * 60_000 + (s.toDouble() * 1000).toLong(), text.trim().ifEmpty { "♪" })
        }
    }.sortedBy { it.timeMs }
}
