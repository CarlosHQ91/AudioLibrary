package com.personal.audiolibrary.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.personal.audiolibrary.data.AudiobookDao
import com.personal.audiolibrary.data.AudiobookEntity
import com.personal.audiolibrary.data.AudiobookWithChapters
import com.personal.audiolibrary.data.BookStatus
import com.personal.audiolibrary.data.ChapterEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val activeBook: AudiobookEntity? = null,
    val chapters: List<ChapterEntity> = emptyList(),
    val currentChapterIndex: Int = 0,
    val currentPositionMs: Long = 0L,
    val currentDurationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null
)

class PlayerManager(
    private val context: Context,
    private val dao: AudiobookDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastPausedAtMs: Long = 0L
    private var autoRewindEnabled: Boolean = true

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    suspend fun ensureConnected(): MediaController {
        controller?.let { if (it.isConnected) return it }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val created = MediaController.Builder(context, token).buildAsync().await()
        created.addListener(playerListener)
        controller = created
        return created
    }

    fun setAutoRewindEnabled(enabled: Boolean) {
        autoRewindEnabled = enabled
    }

    suspend fun loadAndPlay(bookWithChapters: AudiobookWithChapters, autoPlay: Boolean = true) {
        val mediaController = ensureConnected()
        val book = bookWithChapters.book
        val chapters = bookWithChapters.chapters.sortedBy { it.index }
        if (chapters.isEmpty()) return

        val mediaItems = if (book.isMultiFile) {
            chapters.map { ch ->
                buildMediaItem(Uri.parse(ch.uri), ch.title, book.author, book.coverPath)
            }
        } else {
            listOf(buildMediaItem(Uri.parse(chapters.first().uri), book.title, book.author, book.coverPath))
        }

        val chapterIndex = book.currentChapterIndex.coerceIn(0, chapters.lastIndex)
        val savedPos = book.currentPositionMs.coerceAtLeast(0L)

        _state.value = _state.value.copy(
            activeBook = book,
            chapters = chapters,
            currentChapterIndex = chapterIndex,
            currentPositionMs = savedPos,
            currentDurationMs = chapters[chapterIndex].durationMs,
            playbackSpeed = book.playbackSpeed
        )

        if (book.isMultiFile) {
            mediaController.setMediaItems(mediaItems, chapterIndex, savedPos)
        } else {
            val chapterStart = chapters[chapterIndex].startMs
            mediaController.setMediaItems(mediaItems, 0, chapterStart + savedPos)
        }

        mediaController.setPlaybackSpeed(book.playbackSpeed)
        mediaController.prepare()
        if (autoPlay) {
            mediaController.play()
        }
        startProgressLoop()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else {
            if (autoRewindEnabled && lastPausedAtMs > 0L) {
                val pausedDuration = System.currentTimeMillis() - lastPausedAtMs
                if (pausedDuration > 60_000L) {
                    val rewindTarget = (mediaController.currentPosition - 5_000L).coerceAtLeast(0L)
                    mediaController.seekTo(rewindTarget)
                }
            }
            mediaController.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val mediaController = controller ?: return
        val target = (mediaController.currentPosition + deltaMs).coerceAtLeast(0L)
        mediaController.seekTo(target)
        syncProgressNow()
    }

    fun seekInCurrentChapter(positionInChapterMs: Long) {
        val mediaController = controller ?: return
        val book = _state.value.activeBook ?: return
        val chapters = _state.value.chapters
        val idx = _state.value.currentChapterIndex.coerceIn(0, chapters.lastIndex)
        val target = if (book.isMultiFile) {
            positionInChapterMs
        } else {
            chapters[idx].startMs + positionInChapterMs
        }
        mediaController.seekTo(target.coerceAtLeast(0L))
        syncProgressNow()
    }

    fun selectChapter(chapterIndex: Int) {
        val mediaController = controller ?: return
        val book = _state.value.activeBook ?: return
        val chapters = _state.value.chapters
        val targetIdx = chapterIndex.coerceIn(0, chapters.lastIndex)

        if (book.isMultiFile) {
            mediaController.seekTo(targetIdx, 0L)
        } else {
            mediaController.seekTo(chapters[targetIdx].startMs)
        }
        syncProgressNow()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 3.0f)
        controller?.setPlaybackSpeed(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        val bookId = _state.value.activeBook?.id ?: return
        scope.launch { dao.updateSpeed(bookId, clamped) }
    }

    @OptIn(UnstableApi::class)
    fun setSkipSilence(enabled: Boolean) {
        // MediaController delegates to ExoPlayer when running in-process or via custom command;
        // if backed by ExoPlayer directly, skipSilenceEnabled can be toggled on the player instance.
        (controller as? ExoPlayer)?.skipSilenceEnabled = enabled
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.value = _state.value.copy(sleepTimerRemainingMs = null)
            controller?.volume = 1.0f
            return
        }
        val totalMs = minutes * 60_000L
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                _state.value = _state.value.copy(sleepTimerRemainingMs = remaining)
                if (remaining <= 5_000L) {
                    controller?.volume = (remaining / 5_000f).coerceIn(0.1f, 1.0f)
                }
                delay(1_000L)
                remaining -= 1_000L
            }
            controller?.pause()
            controller?.volume = 1.0f
            _state.value = _state.value.copy(sleepTimerRemainingMs = null)
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var ticks = 0
            while (isActive) {
                updateUiStateFromPlayer()
                ticks++
                if (ticks % 5 == 0 && controller?.isPlaying == true) {
                    persistCurrentProgress()
                }
                delay(1_000L)
            }
        }
    }

    private fun syncProgressNow() {
        updateUiStateFromPlayer()
        scope.launch { persistCurrentProgress() }
    }

    private fun updateUiStateFromPlayer() {
        val mediaController = controller ?: return
        val book = _state.value.activeBook ?: return
        val chapters = _state.value.chapters
        if (chapters.isEmpty()) return

        val (chapterIdx, posInChapter, chapterDuration) = if (book.isMultiFile) {
            val idx = mediaController.currentMediaItemIndex.coerceIn(0, chapters.lastIndex)
            val dur = mediaController.duration.takeIf { it > 0 } ?: chapters[idx].durationMs
            Triple(idx, mediaController.currentPosition.coerceAtLeast(0L), dur)
        } else {
            val globalPos = mediaController.currentPosition.coerceAtLeast(0L)
            val idx = chapters.indexOfLast { it.startMs <= globalPos }.coerceAtLeast(0)
            val ch = chapters[idx]
            val relPos = (globalPos - ch.startMs).coerceAtLeast(0L)
            val dur = ch.durationMs.takeIf { it > 0 } ?: mediaController.duration.coerceAtLeast(0L)
            Triple(idx, relPos, dur)
        }

        _state.value = _state.value.copy(
            currentChapterIndex = chapterIdx,
            currentPositionMs = posInChapter,
            currentDurationMs = chapterDuration,
            isPlaying = mediaController.isPlaying
        )
    }

    private suspend fun persistCurrentProgress(finished: Boolean = false) {
        val st = _state.value
        val book = st.activeBook ?: return
        val status = if (finished) BookStatus.FINISHED else BookStatus.IN_PROGRESS
        dao.updateProgress(
            bookId = book.id,
            chapterIndex = st.currentChapterIndex,
            positionMs = st.currentPositionMs,
            lastPlayedAt = System.currentTimeMillis(),
            status = status
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                lastPausedAtMs = System.currentTimeMillis()
                syncProgressNow()
            }
            updateUiStateFromPlayer()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                scope.launch { persistCurrentProgress(finished = true) }
            }
            updateUiStateFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncProgressNow()
        }
    }

    private fun buildMediaItem(
        uri: Uri,
        title: String,
        author: String,
        coverPath: String?
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(author)
            .apply {
                if (coverPath != null) {
                    setArtworkUri(Uri.parse("file://$coverPath"))
                }
            }
            .build()

        return MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        controller?.release()
        controller = null
    }
}
