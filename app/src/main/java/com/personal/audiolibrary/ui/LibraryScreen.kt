package com.personal.audiolibrary.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.personal.audiolibrary.data.AudiobookWithChapters
import com.personal.audiolibrary.data.BookStatus
import com.personal.audiolibrary.player.PlayerUiState
import java.io.File

private enum class LibraryFilter(val label: String) {
    ALL("Todos"),
    IN_PROGRESS("En progreso"),
    FINISHED("Terminados")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    books: List<AudiobookWithChapters>,
    hasRootFolder: Boolean,
    isScanning: Boolean,
    playerState: PlayerUiState,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onOpenBook: (AudiobookWithChapters) -> Unit,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit
) {
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }

    val filteredBooks = remember(books, filter) {
        when (filter) {
            LibraryFilter.ALL -> books
            LibraryFilter.IN_PROGRESS -> books.filter { it.book.status == BookStatus.IN_PROGRESS }
            LibraryFilter.FINISHED -> books.filter { it.book.status == BookStatus.FINISHED }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Audiolibrary") },
                actions = {
                    if (hasRootFolder) {
                        IconButton(onClick = onRescan, enabled = !isScanning) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reescanear")
                        }
                    }
                    IconButton(onClick = onPickFolder) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Elegir carpeta")
                    }
                }
            )
        },
        bottomBar = {
            val activeBook = playerState.activeBook
            if (activeBook != null) {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPlayer() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookCoverThumb(activeBook.coverPath, sizeDp = 44)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeBook.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val chTitle = playerState.chapters
                                .getOrNull(playerState.currentChapterIndex)?.title ?: ""
                            Text(
                                text = chTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onTogglePlayPause) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause"
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isScanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!hasRootFolder) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Elige carpeta de audiolibros", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Toca el ícono carpeta arriba",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredBooks, key = { it.book.id }) { item ->
                        BookRowCard(item = item, onClick = { onOpenBook(item) })
                    }
                }
            }
        }
    }
}

@Composable
private fun BookRowCard(
    item: AudiobookWithChapters,
    onClick: () -> Unit
) {
    val book = item.book
    val progress = remember(book, item.chapters) {
        computeOverallProgress(book, item.chapters)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCoverThumb(book.coverPath, sizeDp = 64)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (book.status == BookStatus.FINISHED) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Terminado",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                val chapterInfo = if (item.chapters.size > 1) {
                    "Cap. ${book.currentChapterIndex + 1}/${item.chapters.size}"
                } else {
                    formatDuration(book.totalDurationMs)
                }
                Text(
                    text = "$chapterInfo • ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun BookCoverThumb(coverPath: String?, sizeDp: Int) {
    val shape = RoundedCornerShape(8.dp)
    if (coverPath != null) {
        AsyncImage(
            model = File(coverPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(shape)
        )
    } else {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

private fun computeOverallProgress(
    book: com.personal.audiolibrary.data.AudiobookEntity,
    chapters: List<com.personal.audiolibrary.data.ChapterEntity>
): Float {
    if (book.status == BookStatus.FINISHED) return 1f
    if (book.totalDurationMs <= 0L || chapters.isEmpty()) return 0f

    val idx = book.currentChapterIndex.coerceIn(0, chapters.lastIndex)
    val playedBefore = if (book.isMultiFile) {
        chapters.take(idx).sumOf { it.durationMs }
    } else {
        chapters[idx].startMs
    }
    val totalPlayed = playedBefore + book.currentPositionMs
    return (totalPlayed.toFloat() / book.totalDurationMs.toFloat()).coerceIn(0f, 1f)
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
