package com.personal.audiolibrary

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.audiolibrary.ui.LibraryScreen
import com.personal.audiolibrary.ui.MainViewModel
import com.personal.audiolibrary.ui.PlayerScreen
import com.personal.audiolibrary.ui.theme.AudiolibraryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AudiolibraryTheme {
                val vm: MainViewModel = viewModel()
                val books by vm.books.collectAsState()
                val rootFolderUri by vm.rootFolderUri.collectAsState()
                val isScanning by vm.isScanning.collectAsState()
                val playerState by vm.playerState.collectAsState()
                val bookmarks by vm.activeBookmarks.collectAsState()

                var showPlayer by remember { mutableStateOf(false) }

                val folderPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { uri ->
                    if (uri != null) {
                        vm.onFolderSelected(uri)
                    }
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {}

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                if (showPlayer && playerState.activeBook != null) {
                    PlayerScreen(
                        state = playerState,
                        bookmarks = bookmarks,
                        onBack = { showPlayer = false },
                        onTogglePlayPause = { vm.playerManager.togglePlayPause() },
                        onSeekBy = { vm.playerManager.seekBy(it) },
                        onSeekTo = { vm.playerManager.seekInCurrentChapter(it) },
                        onSelectChapter = { vm.playerManager.selectChapter(it) },
                        onSetSpeed = { vm.playerManager.setSpeed(it) },
                        onSetSleepTimer = { vm.playerManager.startSleepTimer(it) },
                        onAddBookmark = { vm.addBookmark(it) },
                        onJumpBookmark = { vm.jumpToBookmark(it) },
                        onDeleteBookmark = { vm.deleteBookmark(it) }
                    )
                } else {
                    LibraryScreen(
                        books = books,
                        hasRootFolder = rootFolderUri != null,
                        isScanning = isScanning,
                        playerState = playerState,
                        onPickFolder = { folderPicker.launch(null) },
                        onRescan = { vm.rescan() },
                        onOpenBook = { book ->
                            vm.openAndPlay(book)
                            showPlayer = true
                        },
                        onOpenPlayer = { showPlayer = true },
                        onTogglePlayPause = { vm.playerManager.togglePlayPause() }
                    )
                }
            }
        }
    }
}
