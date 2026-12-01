package com.personal.audiolibrary.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.personal.audiolibrary.data.AudiobookDao
import com.personal.audiolibrary.data.AudiobookEntity
import com.personal.audiolibrary.data.BookStatus
import com.personal.audiolibrary.data.ChapterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

class AudiobookScanner(
    private val context: Context,
    private val dao: AudiobookDao
) {
    private val audioExtensions = setOf("mp3", "m4b", "m4a", "mp4", "ogg", "opus", "flac", "aac", "wav")
    private val mp4Extensions = setOf("m4b", "m4a", "mp4")
    private val imageNames = setOf("cover.jpg", "cover.jpeg", "cover.png", "folder.jpg", "folder.png")

    suspend fun scanRootFolder(rootUri: Uri): Int = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, rootUri) ?: return@withContext 0
        if (!rootDoc.exists() || !rootDoc.isDirectory) return@withContext 0

        val foundIds = mutableListOf<String>()
        val children = rootDoc.listFiles()

        for (child in children) {
            if (child.isDirectory) {
                scanDirectoryAsBookOrNested(child, foundIds)
            } else if (child.isFile && isAudioFile(child)) {
                processSingleFileBook(child)?.let { foundIds.add(it) }
            }
        }

        if (foundIds.isNotEmpty()) {
            dao.deleteBooksNotIn(foundIds)
        }
        foundIds.size
    }

    private suspend fun scanDirectoryAsBookOrNested(
        dir: DocumentFile,
        foundIds: MutableList<String>
    ) {
        val items = dir.listFiles()
        val audioFiles = items.filter { it.isFile && isAudioFile(it) }
        val subDirs = items.filter { it.isDirectory }

        if (audioFiles.isNotEmpty()) {
            val coverFile = items.firstOrNull {
                it.isFile && (it.name?.lowercase() in imageNames)
            }
            if (audioFiles.size == 1) {
                processSingleFileBook(audioFiles.first(), dir, coverFile)?.let {
                    foundIds.add(it)
                }
            } else {
                processMultiFileBook(dir, audioFiles, coverFile)?.let {
                    foundIds.add(it)
                }
            }
        }

        for (sub in subDirs) {
            scanDirectoryAsBookOrNested(sub, foundIds)
        }
    }

    private suspend fun processSingleFileBook(
        file: DocumentFile,
        parentDir: DocumentFile? = null,
        folderCover: DocumentFile? = null
    ): String? {
        val fileUri = file.uri
        val bookId = sha1(fileUri.toString())
        val fileName = file.name ?: "Audiolibro"
        val ext = fileName.substringAfterLast('.', "").lowercase()

        val meta = extractAudioMetadata(fileUri)
        val title = meta.album?.takeIf { it.isNotBlank() }
            ?: meta.title?.takeIf { it.isNotBlank() }
            ?: fileName.substringBeforeLast('.')
        val author = meta.author?.takeIf { it.isNotBlank() } ?: "Autor desconocido"
        val totalDurationMs = meta.durationMs

        val embeddedChapters = if (ext in mp4Extensions) {
            readMp4Chapters(fileUri, totalDurationMs)
        } else {
            emptyList()
        }

        val chapters = if (embeddedChapters.isNotEmpty()) {
            embeddedChapters.mapIndexed { idx, ch ->
                ChapterEntity(
                    bookId = bookId,
                    index = idx,
                    title = ch.title,
                    uri = fileUri.toString(),
                    startMs = ch.startMs,
                    durationMs = ch.durationMs
                )
            }
        } else {
            listOf(
                ChapterEntity(
                    bookId = bookId,
                    index = 0,
                    title = title,
                    uri = fileUri.toString(),
                    startMs = 0L,
                    durationMs = totalDurationMs
                )
            )
        }

        val coverPath = saveCoverIfNeeded(bookId, meta.coverBytes, folderCover?.uri)
        val existing = dao.getBook(bookId)

        val book = AudiobookEntity(
            id = bookId,
            title = title,
            author = author,
            folderUri = (parentDir ?: file).uri.toString(),
            coverPath = coverPath ?: existing?.coverPath,
            totalDurationMs = totalDurationMs,
            isMultiFile = false,
            hasEmbeddedChapters = embeddedChapters.isNotEmpty(),
            currentChapterIndex = existing?.currentChapterIndex?.coerceIn(0, chapters.lastIndex) ?: 0,
            currentPositionMs = existing?.currentPositionMs ?: 0L,
            playbackSpeed = existing?.playbackSpeed ?: 1.0f,
            status = existing?.status ?: BookStatus.NOT_STARTED,
            lastPlayedAt = existing?.lastPlayedAt ?: 0L,
            addedAt = existing?.addedAt ?: System.currentTimeMillis()
        )

        dao.replaceBookAndChapters(book, chapters)
        return bookId
    }

    private suspend fun processMultiFileBook(
        dir: DocumentFile,
        audioFiles: List<DocumentFile>,
        folderCover: DocumentFile?
    ): String? {
        val sortedFiles = audioFiles.sortedWith { a, b ->
            NaturalOrderComparator.compare(a.name.orEmpty(), b.name.orEmpty())
        }

        val bookId = sha1(dir.uri.toString())
        var totalDurationMs = 0L
        var bookTitle: String? = null
        var bookAuthor: String? = null
        var firstCoverBytes: ByteArray? = null

        val chapters = sortedFiles.mapIndexed { idx, file ->
            val meta = extractAudioMetadata(file.uri)
            if (bookTitle == null) bookTitle = meta.album
            if (bookAuthor == null) bookAuthor = meta.author
            if (firstCoverBytes == null) firstCoverBytes = meta.coverBytes
            totalDurationMs += meta.durationMs

            val chapterTitle = meta.title?.takeIf { it.isNotBlank() }
                ?: file.name?.substringBeforeLast('.')
                ?: "Capítulo ${idx + 1}"

            ChapterEntity(
                bookId = bookId,
                index = idx,
                title = chapterTitle,
                uri = file.uri.toString(),
                startMs = 0L,
                durationMs = meta.durationMs
            )
        }

        val finalTitle = bookTitle?.takeIf { it.isNotBlank() } ?: dir.name ?: "Audiolibro"
        val finalAuthor = bookAuthor?.takeIf { it.isNotBlank() } ?: "Autor desconocido"
        val coverPath = saveCoverIfNeeded(bookId, firstCoverBytes, folderCover?.uri)
        val existing = dao.getBook(bookId)

        val book = AudiobookEntity(
            id = bookId,
            title = finalTitle,
            author = finalAuthor,
            folderUri = dir.uri.toString(),
            coverPath = coverPath ?: existing?.coverPath,
            totalDurationMs = totalDurationMs,
            isMultiFile = true,
            hasEmbeddedChapters = false,
            currentChapterIndex = existing?.currentChapterIndex?.coerceIn(0, chapters.lastIndex) ?: 0,
            currentPositionMs = existing?.currentPositionMs ?: 0L,
            playbackSpeed = existing?.playbackSpeed ?: 1.0f,
            status = existing?.status ?: BookStatus.NOT_STARTED,
            lastPlayedAt = existing?.lastPlayedAt ?: 0L,
            addedAt = existing?.addedAt ?: System.currentTimeMillis()
        )

        dao.replaceBookAndChapters(book, chapters)
        return bookId
    }

    private fun readMp4Chapters(uri: Uri, totalDurationMs: Long): List<EmbeddedChapter> {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    Mp4ChapterParser.parseChapters(fis.channel, totalDurationMs)
                }
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private data class AudioMeta(
        val title: String?,
        val album: String?,
        val author: String?,
        val durationMs: Long,
        val coverBytes: ByteArray?
    )

    private fun extractAudioMetadata(uri: Uri): AudioMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            val author = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull() ?: 0L
            val coverBytes = retriever.embeddedPicture
            AudioMeta(title, album, author, durationMs, coverBytes)
        } catch (_: Exception) {
            AudioMeta(null, null, null, 0L, null)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveCoverIfNeeded(
        bookId: String,
        embeddedBytes: ByteArray?,
        folderCoverUri: Uri?
    ): String? {
        val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
        val target = File(coversDir, "$bookId.jpg")
        if (target.exists() && target.length() > 0L) return target.absolutePath

        if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
            target.writeBytes(embeddedBytes)
            return target.absolutePath
        }

        if (folderCoverUri != null) {
            runCatching {
                context.contentResolver.openInputStream(folderCoverUri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                if (target.exists() && target.length() > 0L) return target.absolutePath
            }
        }
        return null
    }

    private fun isAudioFile(file: DocumentFile): Boolean {
        val ext = file.name?.substringAfterLast('.', "")?.lowercase() ?: return false
        return ext in audioExtensions
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
