package com.mochy.music.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochy.music.domain.Item
import com.mochy.music.player.Repeat

private fun time(ms: Long) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun PlayerControls(vm: MainViewModel, onToggle: () -> Unit, onSeek: (Long) -> Unit,
                   addPlaylist: (Item) -> Unit, modifier: Modifier) {
    val queue by vm.queue.collectAsStateWithLifecycle()
    val play by vm.playback.collectAsStateWithLifecycle()
    val library by vm.store.library.collectAsStateWithLifecycle()
    val song = queue.current ?: return
    var tab by remember { mutableIntStateOf(0) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    val plain = MaterialTheme.colorScheme.onBackground
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(song.image, 56.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) { OneLine(song.title, bold = true); OneLine(song.subtitle, true) }
            val liked = library.liked.any { it.id == song.id }
            IconButton({ vm.toggleLike(song) }) {
                Icon(if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Suka", tint = accent)
            }
            IconButton({ addPlaylist(song) }) { Icon(Icons.Default.PlaylistAdd, "Tambah ke playlist") }
        }
        play.error?.let { Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error) }
        Slider(drag ?: play.position.toFloat().coerceIn(0f, play.duration.toFloat()), { drag = it },
            Modifier.padding(horizontal = 16.dp), enabled = play.duration > 0,
            valueRange = 0f..play.duration.coerceAtLeast(1).toFloat(),
            onValueChangeFinished = { drag?.let { onSeek(it.toLong()) }; drag = null })
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceBetween) {
            Text(time(play.position), style = MaterialTheme.typography.bodySmall)
            Text(time(play.duration), style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            IconButton(vm::toggleShuffle) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (queue.shuffle) accent else plain) }
            IconButton(vm::previous) { Icon(Icons.Default.SkipPrevious, "Sebelumnya") }
            FilledIconButton(onToggle, Modifier.size(60.dp)) {
                Icon(if (play.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Putar/Jeda")
            }
            IconButton(vm::next) { Icon(Icons.Default.SkipNext, "Berikutnya") }
            IconButton(vm::cycleRepeat) {
                Icon(if (queue.repeat == Repeat.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    "Repeat", tint = if (queue.repeat == Repeat.OFF) plain else accent)
            }
        }
        TabRow(tab, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Lirik", "Antrean").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        if (tab == 0) LyricsView(vm, onSeek)
        else LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(queue.songs) { i, s ->
                ItemRow(if (i == queue.index) s.copy(title = "▶ " + s.title) else s, { vm.jump(i) },
                    if (i == queue.index) emptyList() else listOf("Hapus dari antrean" to { vm.removeFromQueue(i) }))
            }
        }
    }
}

@Composable
private fun LyricsView(vm: MainViewModel, onSeek: (Long) -> Unit) {
    val state by vm.lyrics.collectAsStateWithLifecycle()
    val play by vm.playback.collectAsStateWithLifecycle()
    val settings by vm.store.settings.collectAsStateWithLifecycle()
    Loaded(state, vm::loadLyrics) { lyrics ->
        if (lyrics == null) { Note("Lirik lagu ini belum tersedia."); return@Loaded }
        val active = lyrics.synced.indexOfLast { it.timeMs <= play.position }
        val list = rememberLazyListState()
        LaunchedEffect(active, settings.autoScroll) {
            if (settings.autoScroll && active >= 0) list.animateScrollToItem((active - 1).coerceAtLeast(0))
        }
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(16.dp)) {
            if (lyrics.synced.isEmpty()) item { Text(lyrics.plain, fontSize = settings.lyricSize.sp, lineHeight = (settings.lyricSize * 1.6).sp) }
            else itemsIndexed(lyrics.synced) { i, line ->
                TextButton({ onSeek(line.timeMs) }) {
                    Text(line.text, Modifier.fillMaxWidth(), fontSize = settings.lyricSize.sp,
                        fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Text("Sumber: ${lyrics.source}", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.bodySmall) }
        }
    }
}
