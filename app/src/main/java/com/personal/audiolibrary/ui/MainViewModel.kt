package com.personal.audiolibrary.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.audiolibrary.AudiolibraryApp
import com.personal.audiolibrary.data.AudiobookWithChapters
import com.personal.audiolibrary.data.BookStatus
import com.personal.audiolibrary.data.BookmarkEntity
import com.personal.audiolibrary.player.PlayerManager
import com.personal.audiolibrary.player.PlayerUiState
import com.personal.audiolibrary.scanner.AudiobookScanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AudiolibraryApp
    private val dao = app.database.audiobookDao()
    private val prefs = app.preferences
    private val scanner = AudiobookScanner(application, dao)
    val playerManager = PlayerManager(application, dao)

    val books: StateFlow<List<AudiobookWithChapters>> = dao.observeAllBooksWithChapters()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rootFolderUri: StateFlow<String?> = prefs.rootFolderUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val autoRewind: StateFlow<Boolean> = prefs.autoRewind
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val playerState: StateFlow<PlayerUiState> = playerManager.state

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeBookmarks: StateFlow<List<BookmarkEntity>> = playerState
        .flatMapLatest { state ->
            val bookId = state.activeBook?.id
            if (bookId != null) dao.observeBookmarks(bookId) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            prefs.autoRewind.collect { enabled ->
                playerManager.setAutoRewindEnabled(enabled)
            }
        }
    }

    fun onFolderSelected(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        runCatching {
            app.contentResolver.takePersistableUriPermission(uri, flags)
        }
        viewModelScope.launch {
            prefs.setRootFolderUri(uri.toString())
            rescan()
        }
    }

    fun rescan() {
        val uriStr = rootFolderUri.value ?: return
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                scanner.scanRootFolder(Uri.parse(uriStr))
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun openAndPlay(book: AudiobookWithChapters) {
        viewModelScope.launch {
            playerManager.loadAndPlay(book, autoPlay = true)
        }
    }

    fun addBookmark(note: String) {
        val st = playerState.value
        val book = st.activeBook ?: return
        viewModelScope.launch {
            dao.insertBookmark(
                BookmarkEntity(
                    bookId = book.id,
                    chapterIndex = st.currentChapterIndex,
                    positionMs = st.currentPositionMs,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { dao.deleteBookmark(id) }
    }

    fun jumpToBookmark(bookmark: BookmarkEntity) {
        playerManager.selectChapter(bookmark.chapterIndex)
        playerManager.seekInCurrentChapter(bookmark.positionMs)
    }

    fun toggleBookFinished(bookId: String, currentStatus: BookStatus) {
        val next = if (currentStatus == BookStatus.FINISHED) {
            BookStatus.IN_PROGRESS
        } else {
            BookStatus.FINISHED
        }
        viewModelScope.launch { dao.updateStatus(bookId, next) }
    }

    override fun onCleared() {
        playerManager.release()
        super.onCleared()
    }
}
