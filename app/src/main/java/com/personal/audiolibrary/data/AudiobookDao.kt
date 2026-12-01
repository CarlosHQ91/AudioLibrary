package com.personal.audiolibrary.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AudiobookDao {

    @Transaction
    @Query("SELECT * FROM audiobooks ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observeAllBooksWithChapters(): Flow<List<AudiobookWithChapters>>

    @Transaction
    @Query("SELECT * FROM audiobooks WHERE id = :bookId")
    fun observeBookWithChapters(bookId: String): Flow<AudiobookWithChapters?>

    @Transaction
    @Query("SELECT * FROM audiobooks WHERE id = :bookId")
    suspend fun getBookWithChapters(bookId: String): AudiobookWithChapters?

    @Query("SELECT * FROM audiobooks WHERE id = :bookId")
    suspend fun getBook(bookId: String): AudiobookEntity?

    @Query("SELECT * FROM audiobooks WHERE status = 'IN_PROGRESS' ORDER BY lastPlayedAt DESC LIMIT 1")
    fun observeLastPlayedBook(): Flow<AudiobookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: AudiobookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM chapters WHERE bookId = :bookId")
    suspend fun deleteChaptersForBook(bookId: String)

    @Transaction
    suspend fun replaceBookAndChapters(book: AudiobookEntity, chapters: List<ChapterEntity>) {
        upsertBook(book)
        deleteChaptersForBook(book.id)
        insertChapters(chapters)
    }

    @Query(
        """
        UPDATE audiobooks
        SET currentChapterIndex = :chapterIndex,
            currentPositionMs = :positionMs,
            lastPlayedAt = :lastPlayedAt,
            status = :status
        WHERE id = :bookId
        """
    )
    suspend fun updateProgress(
        bookId: String,
        chapterIndex: Int,
        positionMs: Long,
        lastPlayedAt: Long,
        status: BookStatus
    )

    @Query("UPDATE audiobooks SET playbackSpeed = :speed WHERE id = :bookId")
    suspend fun updateSpeed(bookId: String, speed: Float)

    @Query("UPDATE audiobooks SET status = :status WHERE id = :bookId")
    suspend fun updateStatus(bookId: String, status: BookStatus)

    @Query("DELETE FROM audiobooks WHERE id NOT IN (:activeIds)")
    suspend fun deleteBooksNotIn(activeIds: List<String>)

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY chapterIndex ASC, positionMs ASC")
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>>

    @Insert
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: Long)
}
