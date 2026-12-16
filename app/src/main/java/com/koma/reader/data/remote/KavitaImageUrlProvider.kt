package com.koma.reader.data.remote

import com.koma.reader.data.local.AuthStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KavitaImageUrlProvider @Inject constructor(
    private val authStore: AuthStore
) {
    private fun baseUrl(): String = authStore.currentSession.serverUrl.trimEnd('/')
    private fun apiKeyParam(): String {
        val key = authStore.currentSession.apiKey
        return if (key.isNotBlank()) "&apiKey=$key" else ""
    }

    fun seriesCover(seriesId: Int): String {
        val base = baseUrl()
        if (base.isBlank()) return ""
        return "$base/api/Image/series-cover?seriesId=$seriesId${apiKeyParam()}"
    }

    fun volumeCover(volumeId: Int): String {
        val base = baseUrl()
        if (base.isBlank()) return ""
        return "$base/api/Image/volume-cover?volumeId=$volumeId${apiKeyParam()}"
    }

    fun chapterCover(chapterId: Int): String {
        val base = baseUrl()
        if (base.isBlank()) return ""
        return "$base/api/Image/chapter-cover?chapterId=$chapterId${apiKeyParam()}"
    }

    fun collectionCover(collectionId: Int): String {
        val base = baseUrl()
        if (base.isBlank()) return ""
        return "$base/api/Image/collection-cover?collectionTagId=$collectionId${apiKeyParam()}"
    }

    fun readerPage(chapterId: Int, page: Int): String {
        val base = baseUrl()
        if (base.isBlank()) return ""
        return "$base/api/Reader/image?chapterId=$chapterId&page=$page&extractPdf=true${apiKeyParam()}"
    }
}
