package com.personal.audiolibrary.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromStatus(status: BookStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): BookStatus =
        BookStatus.entries.firstOrNull { it.name == value } ?: BookStatus.NOT_STARTED
}

@Database(
    entities = [AudiobookEntity::class, ChapterEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AudiobookDatabase : RoomDatabase() {
    abstract fun audiobookDao(): AudiobookDao

    companion object {
        @Volatile
        private var instance: AudiobookDatabase? = null

        fun getInstance(context: Context): AudiobookDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AudiobookDatabase::class.java,
                    "audiolibrary.db"
                ).build().also { instance = it }
            }
        }
    }
}
