package com.koma.reader.data.download

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val rootDir: File
        get() = File(context.filesDir, "downloads").apply { if (!exists()) mkdirs() }

    fun chapterDir(seriesId: Int, chapterId: Int): File =
        File(File(rootDir, seriesId.toString()), chapterId.toString())

    fun pageFile(seriesId: Int, chapterId: Int, page: Int): File =
        File(chapterDir(seriesId, chapterId), "page_${page.toString().padStart(4, '0')}.img")

    fun completeMarker(seriesId: Int, chapterId: Int): File =
        File(chapterDir(seriesId, chapterId), ".complete")

    fun isChapterDownloaded(seriesId: Int, chapterId: Int): Boolean =
        completeMarker(seriesId, chapterId).exists()

    fun getLocalPageIfExists(seriesId: Int, chapterId: Int, page: Int): File? {
        val file = pageFile(seriesId, chapterId, page)
        return if (file.exists() && file.length() > 0L) file else null
    }

    fun deleteChapter(seriesId: Int, chapterId: Int): Boolean {
        val dir = chapterDir(seriesId, chapterId)
        val deleted = if (dir.exists()) dir.deleteRecursively() else true
        val seriesDir = File(rootDir, seriesId.toString())
        if (seriesDir.exists() && seriesDir.listFiles().isNullOrEmpty()) {
            seriesDir.delete()
        }
        return deleted
    }

    fun deleteSeries(seriesId: Int): Boolean {
        val seriesDir = File(rootDir, seriesId.toString())
        return if (seriesDir.exists()) seriesDir.deleteRecursively() else true
    }

    fun computeChapterSizeBytes(seriesId: Int, chapterId: Int): Long {
        val dir = chapterDir(seriesId, chapterId)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
