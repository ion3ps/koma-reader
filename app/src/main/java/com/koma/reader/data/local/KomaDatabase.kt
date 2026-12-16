package com.koma.reader.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.koma.reader.data.model.DownloadStatus
import com.koma.reader.data.model.ReadingDirection

class KomaTypeConverters {
    @TypeConverter
    fun fromDownloadStatus(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toDownloadStatus(raw: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(raw) }.getOrDefault(DownloadStatus.NOT_DOWNLOADED)

    @TypeConverter
    fun fromReadingDirection(direction: ReadingDirection?): String? = direction?.name

    @TypeConverter
    fun toReadingDirection(raw: String?): ReadingDirection? =
        raw?.let { runCatching { ReadingDirection.valueOf(it) }.getOrNull() }
}

@Database(
    entities = [
        CachedSeriesEntity::class,
        CachedChapterEntity::class,
        SeriesReaderSettingsEntity::class,
        PendingProgressEntity::class,
        PageBookmarkEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(KomaTypeConverters::class)
abstract class KomaDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao
    abstract fun chapterDao(): ChapterDao
    abstract fun readerSettingsDao(): ReaderSettingsDao
    abstract fun pendingProgressDao(): PendingProgressDao
    abstract fun bookmarkDao(): BookmarkDao
}
