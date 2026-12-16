package com.koma.reader.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.koma.reader.data.local.AuthStore
import com.koma.reader.data.local.BookmarkDao
import com.koma.reader.data.local.ChapterDao
import com.koma.reader.data.local.KomaDatabase
import com.koma.reader.data.local.PendingProgressDao
import com.koma.reader.data.local.ReaderSettingsDao
import com.koma.reader.data.local.SeriesDao
import com.koma.reader.data.remote.AuthInterceptor
import com.koma.reader.data.remote.BaseUrlInterceptor
import com.koma.reader.data.remote.KavitaApi
import com.koma.reader.data.remote.TokenAuthenticator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    @Named("refresh")
    fun provideRefreshOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideTokenAuthenticator(
        authStore: AuthStore,
        @Named("refresh") refreshClient: OkHttpClient,
        json: Json
    ): TokenAuthenticator = TokenAuthenticator(authStore, refreshClient, json)

    @Provides
    @Singleton
    fun provideOkHttpClient(
        baseUrlInterceptor: BaseUrlInterceptor,
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(baseUrlInterceptor)
        .addInterceptor(authInterceptor)
        .authenticator(tokenAuthenticator)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl("https://placeholder.kavita.local/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideKavitaApi(retrofit: Retrofit): KavitaApi = retrofit.create(KavitaApi::class.java)

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KomaDatabase = Room.databaseBuilder(
        context,
        KomaDatabase::class.java,
        "koma_reader.db"
    ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideSeriesDao(db: KomaDatabase): SeriesDao = db.seriesDao()

    @Provides
    fun provideChapterDao(db: KomaDatabase): ChapterDao = db.chapterDao()

    @Provides
    fun provideReaderSettingsDao(db: KomaDatabase): ReaderSettingsDao = db.readerSettingsDao()

    @Provides
    fun providePendingProgressDao(db: KomaDatabase): PendingProgressDao = db.pendingProgressDao()

    @Provides
    fun provideBookmarkDao(db: KomaDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    @Singleton
    fun provideWorkManager(@ApplicationContext context: Context): WorkManager =
        WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient
    ): ImageLoader {
        val cacheDir = File(context.cacheDir, "koma_image_cache").apply { mkdirs() }
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.30)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.toOkioPath())
                    .maxSizeBytes(512L * 1024L * 1024L)
                    .build()
            }
            .crossfade(160)
            .build()
    }
}
