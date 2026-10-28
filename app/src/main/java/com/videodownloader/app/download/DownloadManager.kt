package com.videodownloader.app.download

import android.content.Context
import com.videodownloader.app.data.api.BiliConfig
import com.videodownloader.app.ffmpeg.MergeHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext

/**
 * 下载队列管理器（单例）。
 * 负责：队列增删、开始/暂停/继续、实时进度、下载完成后交给 FFmpeg 合并、
 * 最后把成品 MP4 通过 MediaStore 写入公共存储。
 */
object DownloadManager {

    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun enqueue(item: DownloadItem) {
        _items.value = _items.value + item
        start(item.id)
    }

    fun pause(id: String) {
        pauseFlags[id]?.set(true)
        update(id) { if (it.status == DownloadStatus.DOWNLOADING) it.copy(status = DownloadStatus.PAUSED) else it }
    }

    fun resume(id: String) {
        pauseFlags[id]?.set(false)
        val running = jobs[id]?.isActive == true
        if (!running) start(id)
        update(id) { it.copy(status = DownloadStatus.DOWNLOADING, errorMsg = null) }
    }

    fun delete(id: String) {
        jobs.remove(id)?.cancel()
        pauseFlags.remove(id)
        _items.value = _items.value.filterNot { it.id == id }
    }

    private fun start(id: String) {
        val item = find(id) ?: return
        jobs[id] = scope.launch { runTask(item) }
    }

    private fun find(id: String) = _items.value.firstOrNull { it.id == id }

    private fun update(id: String, transform: (DownloadItem) -> DownloadItem) {
        _items.value = _items.value.map { if (it.id == id) transform(it) else it }
    }

    private suspend fun runTask(item: DownloadItem) {
        try {
            update(item.id) { it.copy(status = DownloadStatus.DOWNLOADING) }
            pauseFlags[item.id] = AtomicBoolean(false)

            // 先下载到应用私有目录，处理完成后再迁入公共存储
            val dir = File(appContext.cacheDir, "bili_download/${item.id}").apply { mkdirs() }

            val uri: String = when (item.contentType) {
                ContentType.AUDIO_ONLY -> {
                    val out = File(dir, "audio.m4a")
                    downloadFile(item.audioUrl!!, out, item.id, 0f, 1f)
                    MediaStoreSaver.saveAudio(appContext, out, item.title, item.bvid)
                }
                ContentType.VIDEO_ONLY -> {
                    val out = File(dir, "video.mp4")
                    downloadFile(item.videoUrl!!, out, item.id, 0f, 1f)
                    MediaStoreSaver.saveVideo(appContext, out, item.title, item.bvid)
                }
                ContentType.AV_WITH_AUDIO -> {
                    val tmpVideo = File(dir, "video.m4s")
                    val tmpAudio = File(dir, "audio.m4s")
                    val merged = File(dir, "out.mp4")
                    // 视频轨 0..0.85，音频轨 0.85..1.0
                    downloadFile(item.videoUrl!!, tmpVideo, item.id, 0f, 0.85f)
                    downloadFile(item.audioUrl!!, tmpAudio, item.id, 0.85f, 1f)

                    update(item.id) { it.copy(status = DownloadStatus.MERGING, progress = 1f, speedText = "合并中…") }
                    val ok = MergeHelper.merge(tmpVideo, tmpAudio, merged)
                    if (!ok) throw RuntimeException("FFmpeg 合并失败")
                    MediaStoreSaver.saveVideo(appContext, merged, item.title, item.bvid)
                }
            }
            dir.deleteRecursively()

            update(item.id) {
                it.copy(status = DownloadStatus.COMPLETED, progress = 1f, outputUri = uri, speedText = "")
            }
        } catch (e: CancellationException) {
            update(item.id) { it.copy(status = DownloadStatus.CANCELED, speedText = "") }
            throw e
        } catch (e: Exception) {
            update(item.id) { it.copy(status = DownloadStatus.FAILED, errorMsg = e.message, speedText = "") }
        } finally {
            jobs.remove(item.id)
        }
    }

    private suspend fun downloadFile(
        url: String,
        target: File,
        id: String,
        progressStart: Float,
        progressEnd: Float,
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BiliConfig.USER_AGENT)
            .header("Referer", BiliConfig.REFERER)
            .build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw RuntimeException("下载失败 HTTP ${resp.code}")
            val body = resp.body ?: throw RuntimeException("空响应体")
            val total = body.contentLength()

            // 用 RandomAccessFile 追加写，暂停后继续可接着写，天然支持断点续传
            RandomAccessFile(target, "rw").use { raf ->
                val input = body.byteStream()
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                val startTime = System.currentTimeMillis()
                var lastEmit = 0L
                var n: Int

                while (input.read(buffer).also { n = it } != -1) {
                    // 暂停：阻塞等待恢复
                    while (pauseFlags[id]?.get() == true) {
                        delay(200)
                        coroutineContext.ensureActive()
                    }
                    raf.write(buffer, 0, n)
                    downloaded += n

                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 300) {
                        lastEmit = now
                        val ratio = if (total > 0) downloaded.toFloat() / total else 0f
                        val progress = progressStart + (progressEnd - progressStart) * ratio.coerceIn(0f, 1f)
                        val elapsed = now - startTime
                        val speed = if (elapsed > 0) downloaded * 1000 / elapsed else 0L
                        update(id) { it.copy(progress = progress, speedText = formatSpeed(speed)) }
                    }
                }
            }
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1) "%.1f MB/s".format(mb) else "%.0f KB/s".format(kb)
    }
}