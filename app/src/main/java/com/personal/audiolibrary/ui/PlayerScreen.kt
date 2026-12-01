package com.personal.audiolibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.audiolibrary.data.BookmarkEntity
import com.personal.audiolibrary.player.PlayerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    bookmarks: List<BookmarkEntity>,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onAddBookmark: (String) -> Unit,
    onJumpBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit
) {
    val book = state.activeBook ?: return
    val currentChapter = state.chapters.getOrNull(state.currentChapterIndex)

    var showChaptersSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reproduciendo", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddBookmarkDialog = true }) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = "Agregar marcador")
                    }
                    IconButton(onClick = { showBookmarksSheet = true }) {
                        Icon(Icons.Default.Bookmarks, contentDescription = "Marcadores")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            BookCoverThumb(book.coverPath, sizeDp = 220)

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (currentChapter != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentChapter.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                val duration = state.currentDurationMs.coerceAtLeast(1L)
                val pos = state.currentPositionMs.coerceIn(0L, duration)
                Slider(
                    value = pos.toFloat(),
                    onValueChange = { onSeekTo(it.toLong()) },
                    valueRange = 0f..duration.toFloat(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(pos), style = MaterialTheme.typography.labelSmall)
                    Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                IconButton(onClick = { onSeekBy(-15_000L) }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.Replay10, contentDescription = "-15s", modifier = Modifier.size(34.dp))
                }
                FilledIconButton(onClick = onTogglePlayPause, modifier = Modifier.size(72.dp)) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = { onSeekBy(30_000L) }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.Forward30, contentDescription = "+30s", modifier = Modifier.size(34.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                TextButton(onClick = { showSpeedDialog = true }) {
                    Icon(Icons.Default.Speed, contentDescription = null)
                    Text(" ${"%.2f".format(state.playbackSpeed)}x")
                }
                TextButton(onClick = { showTimerDialog = true }) {
                    Icon(Icons.Default.Bedtime, contentDescription = null)
                    val timerText = state.sleepTimerRemainingMs?.let { " ${formatDuration(it)}" } ?: " Timer"
                    Text(timerText)
                }
                TextButton(onClick = { showChaptersSheet = true }) {
                    Icon(Icons.Default.List, contentDescription = null)
                    Text(" Capítulos (${state.chapters.size})")
                }
            }
        }
    }

    if (showChaptersSheet) {
        ModalBottomSheet(onDismissRequest = { showChaptersSheet = false }) {
            LazyColumn {
                itemsIndexed(state.chapters) { idx, ch ->
                    val selected = idx == state.currentChapterIndex
                    ListItem(
                        headlineContent = {
                            Text(
                                text = ch.title,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        trailingContent = { Text(formatDuration(ch.durationMs)) },
                        modifier = Modifier.clickable {
                            onSelectChapter(idx)
                            showChaptersSheet = false
                        }
                    )
                }
            }
        }
    }

    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            if (bookmarks.isEmpty()) {
                Text(
                    "Sin marcadores aún",
                    modifier = Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn {
                    items(bookmarks, key = { it.id }) { bm ->
                        val chName = state.chapters.getOrNull(bm.chapterIndex)?.title ?: "Cap. ${bm.chapterIndex + 1}"
                        ListItem(
                            headlineContent = { Text(bm.note.ifBlank { chName }) },
                            supportingContent = { Text("$chName • ${formatDuration(bm.positionMs)}") },
                            trailingContent = {
                                IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Borrar")
                                }
                            },
                            modifier = Modifier.clickable {
                                onJumpBookmark(bm)
                                showBookmarksSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.8f, 1.0f, 1.15f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Velocidad") },
            text = {
                Column {
                    speeds.forEach { spd ->
                        ListItem(
                            headlineContent = { Text("${spd}x") },
                            modifier = Modifier.clickable {
                                onSetSpeed(spd)
                                showSpeedDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showTimerDialog) {
        val options = listOf(0 to "Apagar", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min")
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column {
                    options.forEach { (mins, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            modifier = Modifier.clickable {
                                onSetSleepTimer(mins)
                                showTimerDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimerDialog = false }) { Text("Cerrar") }
            }
        )
    }

    if (showAddBookmarkDialog) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBookmarkDialog = false },
            title = { Text("Nuevo marcador") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Nota opcional") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddBookmark(note)
                    showAddBookmarkDialog = false
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { showAddBookmarkDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
