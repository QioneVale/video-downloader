package com.videodownloader.app.ytdlp

import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** yt-dlp 解析出的单个可选格式 */
data class YtFormat(
    val formatId: String,
    val ext: String,
    val height: Int?,
    val vcodec: String?,
    val acodec: String?,
    val note: String?,
) {
    /** 是否"音视频已合并"的单一文件（这类格式下载后无需再用 ffmpeg 合并） */
    val isMerged: Boolean
        get() = !vcodec.isNullOrBlank() && vcodec != "none" &&
            !acodec.isNullOrBlank() && acodec != "none"

    val label: String
        get() = buildString {
            append(note?.takeIf { it.isNotBlank() } ?: formatId)
            append(" · ").append(ext)
            height?.let { append(" · ${it}p") }
        }
}

/** 解析出的视频元信息 */
data class YtVideoInfo(
    val title: String,
    val uploader: String?,
    val duration: Long?,
    val thumbnail: String?,
    val formats: List<YtFormat>,
)

/** 下载进度事件 */
sealed class YtProgress {
    data class Downloading(
        val downloaded: Long,
        val total: Long,
        val speed: Double,
        val eta: Double,
    ) : YtProgress()

    data class Finished(val filename: String) : YtProgress()
}

/**
 * yt-dlp 通用下载引擎（单例）。
 *
 * 通过 Chaquopy 调用内嵌 Python 里的 ytdlp_bridge.py，从而在 Android 上复用
 * yt-dlp 的全部能力（1800+ 站点解析与下载）。
 *
 * 注意：所有调用都是同步阻塞的（在调用方线程上执行 Python），
 * 因此对外方法均标记为 suspend 并切到 Dispatchers.IO，避免卡主线程。
 */
object YtDlpEngine {

    private val module by lazy {
        Python.getInstance().getModule("ytdlp_bridge")
    }

    @Volatile
    private var listener: ((YtProgress) -> Unit)? = null

    /**
     * 传给 Python 的进度桥接对象。
     * Python 侧会调用它的 onProgress(payload) 方法回传 JSON 进度。
     */
    class ProgressBridge(private val onEvent: (String) -> Unit) {
        @Suppress("unused")
        fun onProgress(payload: String) {
            onEvent(payload)
        }
    }

    /** 注册/取消进度监听（传 null 取消）。 */
    fun setProgressListener(l: ((YtProgress) -> Unit)?) {
        listener = l
        // Python 侧 _callback 为 None 时会静默跳过，这里始终传一个桥接对象即可
        module.callAttr("set_progress_callback", ProgressBridge { payload ->
            parseProgress(payload)?.let { listener?.invoke(it) }
        })
    }

    /** 解析 URL（不下载），返回元信息。 */
    suspend fun extract(url: String): YtVideoInfo = withContext(Dispatchers.IO) {
        val raw = module.callAttr("extract", url, "").toString()
        val json = JSONObject(raw)
        if (json.has("error")) {
            throw RuntimeException(json.optString("error"))
        }

        // 播放列表/合集：第一版只取第一个条目
        val info = if (json.optString("type") == "playlist") {
            val items = json.optJSONArray("items")
            items?.optJSONObject(0) ?: throw RuntimeException("播放列表为空")
        } else {
            json
        }
        parseInfo(info)
    }

    /** 下载到 workDir，返回实际产出文件。 */
    suspend fun download(url: String, formatId: String?, workDir: File): File =
        withContext(Dispatchers.IO) {
            workDir.mkdirs()
            val raw = module
                .callAttr("download", url, formatId ?: "", workDir.absolutePath, "")
                .toString()
            val files = JSONObject(raw).optJSONArray("files")
            val path = files?.optString(0)
            val file = path?.let { File(it) }
            if (file == null || !file.exists()) {
                throw RuntimeException("下载失败：未找到输出文件")
            }
            file
        }

    // ---- 内部工具 ----

    private fun parseInfo(json: JSONObject): YtVideoInfo {
        val formats = mutableListOf<YtFormat>()
        val arr: JSONArray? = json.optJSONArray("formats")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                formats += YtFormat(
                    formatId = f.optString("format_id"),
                    ext = f.optString("ext"),
                    height = f.optIntOrNull("height"),
                    vcodec = f.optStringOrNull("vcodec"),
                    acodec = f.optStringOrNull("acodec"),
                    note = f.optStringOrNull("format_note"),
                )
            }
        }
        return YtVideoInfo(
            title = json.optString("title"),
            uploader = json.optStringOrNull("uploader"),
            duration = json.optLongOrNull("duration"),
            thumbnail = json.optStringOrNull("thumbnail"),
            formats = formats,
        )
    }

    private fun parseProgress(payload: String): YtProgress? = try {
        val json = JSONObject(payload)
        when (json.optString("status")) {
            "downloading" -> YtProgress.Downloading(
                downloaded = json.optLong("downloaded"),
                total = json.optLong("total"),
                speed = json.optDouble("speed"),
                eta = json.optDouble("eta"),
            )
            "finished" -> YtProgress.Finished(json.optString("filename"))
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key)

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (isNull(key)) null else optInt(key)

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key)) null else optLong(key)
}
