package com.koma.reader.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.koma.reader.data.model.DownloadStatus
import com.koma.reader.data.model.ReadingDirection

@Entity(tableName = "cached_series")
data class CachedSeriesEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val libraryId: Int,
    val libraryName: String?,
    val pages: Int,
    val pagesRead: Int,
    val summary: String? = null,
    val releaseYear: Int = 0,
    val genresCsv: String = "",
    val writersCsv: String = "",
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_chapters",
    indices = [Index(value = ["seriesId"]), Index(value = ["downloadStatus"])]
)
data class CachedChapterEntity(
    @PrimaryKey val id: Int,
    val seriesId: Int,
    val volumeId: Int,
    val volumeName: String,
    val volumeNumber: Float,
    val number: String,
    val title: String,
    val sortOrder: Float,
    val pages: Int,
    val pagesRead: Int,
    val isSpecial: Boolean,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadedPages: Int = 0,
    val sizeBytes: Long = 0L,
    val pinnedOffline: Boolean = false
)

@Entity(tableName = "series_reader_settings")
data class SeriesReaderSettingsEntity(
    @PrimaryKey val seriesId: Int,
    val readingDirection: ReadingDirection? = null,
    val autoCropMargins: Boolean? = null,
    val dualPageWhenUnfolded: Boolean? = null,
    val spreadOffset: Boolean = false,
    val webtoonMaxWidthFraction: Float? = null
)

@Entity(tableName = "pending_progress")
data class PendingProgressEntity(
    @PrimaryKey val chapterId: Int,
    val seriesId: Int,
    val volumeId: Int,
    val libraryId: Int,
    val pageNum: Int,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "page_bookmarks",
    indices = [Index(value = ["seriesId"]), Index(value = ["chapterId", "pageIndex"], unique = true)]
)
data class PageBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val seriesId: Int,
    val chapterId: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)
