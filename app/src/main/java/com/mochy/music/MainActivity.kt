package com.mochy.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mochy.music.data.*
import kotlinx.coroutines.launch

private val Bg = Color(0xFF101014)
private val SurfaceM = Color(0xFF19191F)
private val Pink = Color(0xFFE9A9C7)
private val Muted = Color(0xFF9999A5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { MochyTheme { MochyRoot() } } }
}

@Composable fun MochyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary=Pink, background=Bg, surface=SurfaceM, onSurface=Color.White), content=content)
}

class MochyViewModel : ViewModel() {
    private val api = MochyApi.create()
    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var trending by mutableStateOf<List<Track>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var query by mutableStateOf(""); var selected by mutableStateOf<Track?>(null)
    var lyrics by mutableStateOf<LyricsResponse?>(null); private set
    var tab by mutableStateOf("Home")
    var liked by mutableStateOf<Set<String>>(emptySet())
    var queue by mutableStateOf<List<Track>>(emptyList())
    init { loadTrending() }
    fun loadTrending() { viewModelScope.launch { loading=true; runCatching { api.trending().tracks }.onSuccess { trending=it }.onFailure { error=it.message }; loading=false } }
    fun search() { if(query.isBlank()) return; viewModelScope.launch { loading=true; error=null; runCatching { api.search(query).tracks }.onSuccess { tracks=it }.onFailure { error="Tidak dapat terhubung ke backend: ${it.message}" }; loading=false } }
    fun choose(track: Track) { selected=track; queue=(listOf(track)+queue.filterNot { it.id==track.id }); viewModelScope.launch { runCatching { api.lyrics(track.id) }.onSuccess { lyrics=it } } }
    fun toggleLike(track: Track) { liked=if(track.id in liked) liked-track.id else liked+track.id }
}

@Composable fun MochyRoot(vm: MochyViewModel = viewModel()) {
    var fullPlayer by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal=18.dp)) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("MOCHY", fontSize=27.sp, fontWeight=FontWeight.Black, color=Pink)
            Spacer(Modifier.weight(1f))
            IconButton(onClick={vm.tab="Settings"}) { Icon(Icons.Default.Tune, null, tint=Muted) }
        }
        AnimatedContent(vm.tab, label="tabs", modifier=Modifier.weight(1f)) { page ->
            when(page) {
                "Home" -> HomePage(vm)
                "Search" -> SearchPage(vm)
                "Library" -> LibraryPage(vm)
                "Settings" -> SettingsPage()
                else -> HomePage(vm)
            }
        }
        vm.selected?.let { MiniPlayer(it, { fullPlayer=true }) }
        NavigationBar(containerColor=Bg, contentColor=Color.White) {
            listOf("Home","Search","Library","Settings").forEach { item ->
                NavigationBarItem(selected=vm.tab==item, onClick={vm.tab=item},
                    icon={ Icon(when(item) { "Home"->Icons.Default.Home; "Search"->Icons.Default.Search; "Library"->Icons.Default.LibraryMusic; else->Icons.Default.Settings }, null) },
                    label={Text(item)}, colors=NavigationBarItemDefaults.colors(selectedIconColor=Pink, selectedTextColor=Pink, indicatorColor=Color(0xFF332630), unselectedIconColor=Muted, unselectedTextColor=Muted))
            }
        }
    }
    if(fullPlayer) vm.selected?.let { FullPlayer(it, vm) { fullPlayer=false } }
}

@Composable fun HomePage(vm:MochyViewModel) {
    LazyColumn(verticalArrangement=Arrangement.spacedBy(15.dp), contentPadding=PaddingValues(bottom=12.dp)) {
        item { Text("Good evening", color=Muted); Text("Find your rhythm.", fontSize=27.sp, fontWeight=FontWeight.Bold) }
        item { Section("Trending now") }
        if(vm.loading && vm.trending.isEmpty()) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color=Pink) }
        items(vm.trending) { TrackRow(it) { vm.choose(it) } }
        item { Section("Recently played") }
        item { EmptyCard("Your listening history will appear here after playback.") }
        item { Section("Made for you") }
        item { EmptyCard("Personalized recommendations appear when your backend provider is configured.") }
        vm.error?.let { item { Text(it, color=Pink, fontSize=12.sp) } }
    }
}
@Composable fun SearchPage(vm:MochyViewModel) {
    Column {
        Text("Search", fontSize=27.sp, fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(vm.query, {vm.query=it}, Modifier.fillMaxWidth(), singleLine=true,
            placeholder={Text("Songs, artists, albums")}, leadingIcon={Icon(Icons.Default.Search,null)},
            trailingIcon={IconButton(onClick={vm.search}) {Icon(Icons.Default.ArrowForward,null)}}, shape=RoundedCornerShape(16.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Songs","Artists","Albums").forEach { AssistChip(onClick={vm.search}, label={Text(it)}) } }
        if(vm.loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color=Pink)
        vm.error?.let { Text(it, color=Pink, fontSize=12.sp) }
        LazyColumn { items(vm.tracks) { TrackRow(it) { vm.choose(it) } } }
    }
}
@Composable fun LibraryPage(vm:MochyViewModel) {
    Column {
        Text("Your library", fontSize=27.sp, fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text("Liked songs", color=Pink, fontWeight=FontWeight.SemiBold)
        val saved = vm.queue.filter { it.id in vm.liked }
        if(saved.isEmpty()) EmptyCard("Tap the heart in the player to save tracks.")
        saved.forEach { TrackRow(it) { vm.choose(it) } }
        Spacer(Modifier.height(16.dp)); Text("Play queue", color=Pink, fontWeight=FontWeight.SemiBold)
        vm.queue.forEach { TrackRow(it) { vm.choose(it) } }
    }
}
@Composable fun SettingsPage() {
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Settings", fontSize=27.sp, fontWeight=FontWeight.Bold)
        listOf("Appearance · Dark", "Playback · Media session", "Lyrics · Synced when provider supports it", "Audio quality · Provider dependent", "Cache management", "About MOCHY · 1.1.0").forEach { EmptyCard(it) }
    }
}
@Composable fun TrackRow(t:Track,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(Color(0xFF332B36),RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){Icon(Icons.Default.MusicNote,null,tint=Pink)}
        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold,maxLines=1);Text(t.artist,color=Muted,fontSize=12.sp,maxLines=1)}
        Icon(Icons.Default.PlayCircle,null,tint=Pink)
    }
}
@Composable fun MiniPlayer(t:Track,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical=8.dp).background(Color(0xFF29232B),RoundedCornerShape(16.dp)).clickable { onClick() }.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Icon(Icons.Default.Album,null,tint=Pink); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)){Text(t.title,maxLines=1,fontWeight=FontWeight.SemiBold);Text(t.artist,color=Muted,fontSize=11.sp)}
        Icon(Icons.Default.PlayArrow,null,tint=Pink)
    }
}
@Composable fun FullPlayer(t:Track,vm:MochyViewModel,onClose:()->Unit) {
    Surface(Modifier.fillMaxSize(), color=Bg) {
        Column(Modifier.fillMaxSize().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()){IconButton(onClick=onClose){Icon(Icons.Default.KeyboardArrowDown,null)}; Spacer(Modifier.weight(1f));Text("NOW PLAYING",color=Muted,fontSize=11.sp)}
            Spacer(Modifier.height(36.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(0xFF332B36),RoundedCornerShape(28.dp)),contentAlignment=Alignment.Center){Icon(Icons.Default.Album,null,tint=Pink,modifier=Modifier.size(100.dp))}
            Spacer(Modifier.height(28.dp)); Text(t.title,fontSize=24.sp,fontWeight=FontWeight.Bold);Text(t.artist,color=Muted)
            Spacer(Modifier.height(24.dp)); Text("Lyrics",color=Pink,fontWeight=FontWeight.Bold)
            val l=vm.lyrics
            if(l?.lines?.isNotEmpty()==true) l.lines.take(7).forEach { Text(it.text,color=Color.White,modifier=Modifier.padding(5.dp)) }
            else Text(l?.plainLyrics ?: "Lyrics are not available for this track.",color=Muted)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(28.dp)){
                IconButton(onClick={}){Icon(Icons.Default.SkipPrevious,null)}
                IconButton(onClick={}){Icon(Icons.Default.PlayArrow,null,tint=Pink,modifier=Modifier.size(48.dp))}
                IconButton(onClick={}){Icon(Icons.Default.SkipNext,null)}
            }
            TextButton(onClick={vm.toggleLike(t)}) { Text(if(t.id in vm.liked) "♥ Liked" else "♡ Like",color=Pink) }
        }
    }
}
@Composable fun Section(s:String){Text(s,fontSize=19.sp,fontWeight=FontWeight.Bold)}
@Composable fun EmptyCard(s:String){Text(s,Modifier.fillMaxWidth().background(SurfaceM,RoundedCornerShape(15.dp)).padding(16.dp),color=Muted,fontSize=13.sp)}
