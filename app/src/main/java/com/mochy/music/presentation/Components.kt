package com.mochy.music.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mochy.music.core.Load
import com.mochy.music.domain.Item

@Composable
fun Art(url: String, size: Dp, round: Dp = 10.dp) = AsyncImage(
    model = url, contentDescription = null, contentScale = ContentScale.Crop,
    modifier = Modifier.size(size).clip(RoundedCornerShape(round))
        .background(MaterialTheme.colorScheme.surface)
)

@Composable
fun OneLine(text: String, secondary: Boolean = false, bold: Boolean = false) = Text(
    text, maxLines = 1, overflow = TextOverflow.Ellipsis,
    color = if (secondary) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
    style = if (secondary) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge,
    fontWeight = if (bold) FontWeight.SemiBold else null
)

@Composable
fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleLarge,
    fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 20.dp, 16.dp, 8.dp))

@Composable
fun Note(text: String, retry: (() -> Unit)? = null) = Column(Modifier.padding(16.dp)) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (retry != null) TextButton(onClick = retry) { Text("Coba lagi") }
}

@Composable
fun <T> Loaded(state: Load<T>, retry: (() -> Unit)? = null, content: @Composable (T) -> Unit) {
    when (state) {
        Load.Idle -> Unit
        Load.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
        is Load.Fail -> Note(state.message, retry)
        is Load.Ok -> content(state.data)
    }
}

@Composable
fun ItemRow(item: Item, onClick: () -> Unit, menu: List<Pair<String, () -> Unit>> = emptyList()) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp, 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Art(item.image, 52.dp, if (item.type == "artist") 26.dp else 8.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            OneLine(item.title)
            OneLine(listOf(item.subtitle, item.album).filter { it.isNotEmpty() }.joinToString(" · "), true)
        }
        if (menu.isNotEmpty()) Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "Menu") }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                menu.forEach { (label, action) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
                }
            }
        }
    }
}
