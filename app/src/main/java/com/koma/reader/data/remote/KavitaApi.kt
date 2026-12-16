package com.koma.reader.data.remote

import com.koma.reader.data.model.ChapterInfoDto
import com.koma.reader.data.model.CollectionDto
import com.koma.reader.data.model.FilterV2Dto
import com.koma.reader.data.model.LibraryDto
import com.koma.reader.data.model.LoginRequest
import com.koma.reader.data.model.MarkMultipleReadRequest
import com.koma.reader.data.model.MarkSeriesReadRequest
import com.koma.reader.data.model.ProgressDto
import com.koma.reader.data.model.ReadingListDto
import com.koma.reader.data.model.ReadingListItemDto
import com.koma.reader.data.model.RecentlyAddedItemDto
import com.koma.reader.data.model.RefreshTokenRequest
import com.koma.reader.data.model.RefreshTokenResponse
import com.koma.reader.data.model.SearchResultGroupDto
import com.koma.reader.data.model.SeriesDetailDto
import com.koma.reader.data.model.SeriesDto
import com.koma.reader.data.model.SeriesMetadataDto
import com.koma.reader.data.model.UserDto
import com.koma.reader.data.model.VolumeDto
import com.koma.reader.data.model.WantToReadRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface KavitaApi {

    @POST("api/Account/login")
    suspend fun login(@Body request: LoginRequest): UserDto

    @POST("api/Account/refresh-token")
    suspend fun refreshToken(@Body request: RefreshTokenRequest): Response<RefreshTokenResponse>

    @GET("api/Library/libraries")
    suspend fun getLibraries(): List<LibraryDto>

    @POST("api/Series/on-deck")
    suspend fun getOnDeck(
        @Query("libraryId") libraryId: Int = 0,
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): List<SeriesDto>

    @POST("api/Series/recently-updated-series")
    suspend fun getRecentlyUpdated(
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 30
    ): List<RecentlyAddedItemDto>

    @POST("api/Series/recently-added-v2")
    suspend fun getRecentlyAdded(
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 30,
        @Body filter: FilterV2Dto = FilterV2Dto()
    ): List<SeriesDto>

    @POST("api/WantToRead/v2")
    suspend fun getWantToRead(
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 30,
        @Body filter: FilterV2Dto = FilterV2Dto()
    ): List<SeriesDto>

    @POST("api/WantToRead/add-series")
    suspend fun addWantToRead(@Body request: WantToReadRequest): Response<Unit>

    @POST("api/WantToRead/remove-series")
    suspend fun removeWantToRead(@Body request: WantToReadRequest): Response<Unit>

    @GET("api/WantToRead")
    suspend fun isWantToRead(@Query("seriesId") seriesId: Int): Boolean

    @POST("api/Series/all-v2")
    suspend fun getAllSeries(
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 50,
        @Body filter: FilterV2Dto = FilterV2Dto()
    ): List<SeriesDto>

    @GET("api/Series/{seriesId}")
    suspend fun getSeries(@Path("seriesId") seriesId: Int): SeriesDto

    @GET("api/Series/series-detail")
    suspend fun getSeriesDetail(@Query("seriesId") seriesId: Int): SeriesDetailDto

    @GET("api/Series/metadata")
    suspend fun getSeriesMetadata(@Query("seriesId") seriesId: Int): SeriesMetadataDto

    @GET("api/Series/volumes")
    suspend fun getVolumes(@Query("seriesId") seriesId: Int): List<VolumeDto>

    @POST("api/Series/remove-from-on-deck")
    suspend fun removeFromOnDeck(@Query("seriesId") seriesId: Int): Response<Unit>

    @GET("api/Reader/chapter-info")
    suspend fun getChapterInfo(@Query("chapterId") chapterId: Int): ChapterInfoDto

    @GET("api/Reader/get-progress")
    suspend fun getProgress(@Query("chapterId") chapterId: Int): ProgressDto

    @POST("api/Reader/progress")
    suspend fun saveProgress(@Body progress: ProgressDto): Response<Unit>

    @POST("api/Reader/mark-read")
    suspend fun markSeriesRead(@Body request: MarkSeriesReadRequest): Response<Unit>

    @POST("api/Reader/mark-unread")
    suspend fun markSeriesUnread(@Body request: MarkSeriesReadRequest): Response<Unit>

    @POST("api/Reader/mark-multiple-read")
    suspend fun markMultipleRead(@Body request: MarkMultipleReadRequest): Response<Unit>

    @POST("api/Reader/mark-multiple-unread")
    suspend fun markMultipleUnread(@Body request: MarkMultipleReadRequest): Response<Unit>

    @GET("api/Collection")
    suspend fun getCollections(@Query("ownedOnly") ownedOnly: Boolean = false): List<CollectionDto>

    @POST("api/ReadingList/lists")
    suspend fun getReadingLists(
        @Query("includePromoted") includePromoted: Boolean = true,
        @Query("pageNumber") pageNumber: Int = 1,
        @Query("pageSize") pageSize: Int = 50
    ): List<ReadingListDto>

    @GET("api/ReadingList/items")
    suspend fun getReadingListItems(@Query("readingListId") readingListId: Int): List<ReadingListItemDto>

    @GET("api/Search/search")
    suspend fun search(
        @Query("queryString") query: String,
        @Query("includeChapterAndFiles") includeChapterAndFiles: Boolean = false
    ): SearchResultGroupDto
}
