package com.videodownloader.app.ytdlp

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/**
 * 把 yt-dlp 下载好的文件迁入公共存储（Movies/视频下载器）。
 * 支持任意常见视频扩展名（mp4/webm/mkv/flv 等），复用 MediaStore 分区存储规范。
 */
object YtDlpSaver {

    fun saveVideo(context: Context, source: File, title: String): String {
        val ext = source.extension.ifBlank { "mp4" }.lowercase()
        val safeTitle = title.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(150)
        val displayName = "${safeTitle}.$ext"
        val mime = mimeOf(ext)

        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, mime)
            put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/视频下载器")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(collection, values)
            ?: throw RuntimeException("无法创建媒体记录")

        resolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { it.copyTo(out) }
        } ?: throw RuntimeException("无法写入媒体文件")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        return uri.toString()
    }

    private fun mimeOf(ext: String): String = when (ext) {
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "flv" -> "video/x-flv"
        "3gp" -> "video/3gpp"
        "avi" -> "video/x-msvideo"
        "ts" -> "video/mp2t"
        else -> "video/mp4"
    }
}
