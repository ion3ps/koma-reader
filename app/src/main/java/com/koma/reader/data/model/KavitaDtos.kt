package com.koma.reader.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class ReadingDirection {
    RTL,
    LTR,
    WEBTOON
}

enum class DownloadStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class PageTransitionStyle {
    SLIDE,
    BOOK_FLIP,
    DEPTH,
    FADE,
    NONE
}

enum class TapZoneLayout {
    STANDARD,
    L_SHAPED,
    EDGE,
    DISABLED
}

enum class ReaderBackground {
    BLACK,
    DARK_GRAY,
    SEPIA,
    WHITE
}

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    val apiKey: String = ""
)

@Serializable
data class RefreshTokenRequest(
    val token: String,
    val refreshToken: String
)

@Serializable
data class RefreshTokenResponse(
    val token: String = "",
    val refreshToken: String = ""
)

@Serializable
data class UserDto(
    val username: String = "",
    val email: String = "",
    val token: String = "",
    val refreshToken: String = "",
    val apiKey: String = "",
    val kavitaVersion: String = ""
)

@Serializable
data class LibraryDto(
    val id: Int,
    val name: String = "",
    val type: Int = 0,
    val coverImage: String? = null
)

@Serializable
data class SeriesDto(
    val id: Int,
    val name: String = "",
    val originalName: String? = null,
    val localizedName: String? = null,
    val sortName: String? = null,
    val pages: Int = 0,
    val pagesRead: Int = 0,
    val libraryId: Int = 0,
    val libraryName: String? = null,
    val format: Int = 0,
    val latestReadDate: String? = null,
    val lastChapterAdded: String? = null,
    val created: String? = null,
    val userRating: Float = 0f,
    val wordCount: Long = 0L
) {
    val progressFraction: Float
        get() = if (pages > 0) (pagesRead.toFloat() / pages.toFloat()).coerceIn(0f, 1f) else 0f

    val unreadPages: Int
        get() = (pages - pagesRead).coerceAtLeast(0)
}

@Serializable
data class RecentlyAddedItemDto(
    val seriesId: Int,
    val seriesName: String = "",
    val libraryId: Int = 0,
    val libraryType: Int = 0,
    val title: String = "",
    val volumeId: Int = 0,
    val chapterId: Int = 0,
    val format: Int = 0
)

@Serializable
data class NamedTagDto(
    val id: Int = 0,
    val title: String = ""
)

@Serializable
data class PersonDto(
    val id: Int = 0,
    val name: String = "",
    val role: Int = 0
)

@Serializable
data class SeriesMetadataDto(
    val id: Int = 0,
    val seriesId: Int = 0,
    val summary: String? = null,
    val releaseYear: Int = 0,
    val publicationStatus: Int = 0,
    val genres: List<NamedTagDto> = emptyList(),
    val tags: List<NamedTagDto> = emptyList(),
    val writers: List<PersonDto> = emptyList(),
    val pencillers: List<PersonDto> = emptyList(),
    val coverArtists: List<PersonDto> = emptyList(),
    val publishers: List<PersonDto> = emptyList()
)

@Serializable
data class ChapterDto(
    val id: Int,
    val range: String = "",
    val number: String = "",
    val minNumber: Float = 0f,
    val maxNumber: Float = 0f,
    val sortOrder: Float = 0f,
    val pages: Int = 0,
    val isSpecial: Boolean = false,
    val title: String = "",
    val titleName: String? = null,
    val pagesRead: Int = 0,
    val volumeId: Int = 0,
    val volumeTitle: String? = null,
    val lastReadingProgress: String? = null,
    val coverImage: String? = null
) {
    val displayTitle: String
        get() = when {
            !titleName.isNullOrBlank() && titleName != number -> "Ch. $number — $titleName"
            title.isNotBlank() && title != number && !title.startsWith("Chapter", ignoreCase = true) -> "Ch. $number — $title"
            number.isNotBlank() && number != "-100000" -> "Chapter $number"
            range.isNotBlank() -> range
            else -> "Chapter $id"
        }

    val isRead: Boolean
        get() = pages > 0 && pagesRead >= pages
}

@Serializable
data class VolumeDto(
    val id: Int,
    val minNumber: Float = 0f,
    val maxNumber: Float = 0f,
    val name: String = "",
    val number: Int = 0,
    val pages: Int = 0,
    val pagesRead: Int = 0,
    val seriesId: Int = 0,
    val chapters: List<ChapterDto> = emptyList()
) {
    val isLooseLeaf: Boolean
        get() = number == -100000 || minNumber == -100000f

    val displayName: String
        get() = when {
            isLooseLeaf -> "Chapters"
            name.isNotBlank() -> "Volume $name"
            else -> "Volume $number"
        }
}

@Serializable
data class SeriesDetailDto(
    val specials: List<ChapterDto> = emptyList(),
    val chapters: List<ChapterDto> = emptyList(),
    val volumes: List<VolumeDto> = emptyList(),
    val storylineChapters: List<ChapterDto> = emptyList(),
    val unreadCount: Int = 0,
    val totalCount: Int = 0
)

@Serializable
data class ChapterInfoDto(
    val chapterNumber: String = "",
    val volumeNumber: String = "",
    val volumeId: Int = 0,
    val seriesName: String = "",
    val seriesId: Int = 0,
    val libraryId: Int = 0,
    val libraryType: Int = 0,
    val chapterTitle: String = "",
    val pages: Int = 0,
    val fileName: String = "",
    val isSpecial: Boolean = false,
    val seriesFormat: Int = 0
)

@Serializable
data class ProgressDto(
    val volumeId: Int,
    val chapterId: Int,
    val pageNum: Int,
    val seriesId: Int,
    val libraryId: Int,
    val bookScrollId: String? = null
)

@Serializable
data class MarkSeriesReadRequest(
    val seriesId: Int
)

@Serializable
data class MarkMultipleReadRequest(
    val seriesId: Int,
    val volumeIds: List<Int> = emptyList(),
    val chapterIds: List<Int> = emptyList()
)

@Serializable
data class WantToReadRequest(
    val seriesIds: List<Int>
)

@Serializable
data class FilterStatementDto(
    val comparison: Int = 0,
    val field: Int = 0,
    val value: String = ""
)

@Serializable
data class SortOptionsDto(
    val sortField: Int = 1,
    val isAscending: Boolean = true
)

@Serializable
data class FilterV2Dto(
    val id: Int? = null,
    val name: String? = null,
    val statements: List<FilterStatementDto> = emptyList(),
    val combination: Int = 1,
    val sortOptions: SortOptionsDto = SortOptionsDto(),
    val limitTo: Int = 0
)

@Serializable
data class CollectionDto(
    val id: Int,
    val title: String = "",
    val summary: String? = null,
    val promoted: Boolean = false,
    val coverImage: String? = null
)

@Serializable
data class ReadingListDto(
    val id: Int,
    val title: String = "",
    val summary: String? = null,
    val promoted: Boolean = false,
    val itemCount: Int = 0
)

@Serializable
data class ReadingListItemDto(
    val id: Int,
    val order: Int = 0,
    val chapterId: Int = 0,
    val seriesId: Int = 0,
    val seriesName: String = "",
    val volumeId: Int = 0,
    val chapterNumber: String = "",
    val title: String = "",
    val pagesRead: Int = 0,
    val pagesTotal: Int = 0
)

@Serializable
data class SearchSeriesDto(
    val seriesId: Int,
    val name: String = "",
    val originalName: String? = null,
    val localizedName: String? = null,
    val libraryId: Int = 0,
    val libraryName: String? = null,
    val format: Int = 0
)

@Serializable
data class SearchResultGroupDto(
    val libraries: List<LibraryDto> = emptyList(),
    val series: List<SearchSeriesDto> = emptyList(),
    val collections: List<CollectionDto> = emptyList(),
    val readingLists: List<ReadingListDto> = emptyList()
)
