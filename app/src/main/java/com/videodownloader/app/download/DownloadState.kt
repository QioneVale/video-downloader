package com.videodownloader.app.download

/** 下载任务状态 */
enum class DownloadStatus {
    PENDING,      // 排队中
    DOWNLOADING,  // 下载中
    PAUSED,       // 已暂停
    MERGING,      // FFmpeg 合并中
    COMPLETED,    // 完成
    FAILED,       // 失败
    CANCELED      // 已取消/删除
}

/** 缓存内容类型（对齐 BILIBILIAS 的「音视频/仅音频/仅视频」） */
enum class ContentType {
    AV_WITH_AUDIO,  // 音视频（双轨下载 + ffmpeg 合并）
    AUDIO_ONLY,     // 仅音频（单轨，保存为 m4a）
    VIDEO_ONLY,     // 仅视频（单轨，无声）
}

/** 单个下载任务 */
data class DownloadItem(
    val id: String,
    val bvid: String,
    val cid: Long,
    val title: String,
    val quality: String,
    val videoUrl: String?,
    val audioUrl: String?,
    val contentType: ContentType = ContentType.AV_WITH_AUDIO,
    var status: DownloadStatus = DownloadStatus.PENDING,
    /** 总进度 0f..1f（双轨时：视频轨 0..0.85，音频轨 0.85..1.0） */
    var progress: Float = 0f,
    var speedText: String = "",
    /** 合并后移动到的公共存储 content:// URI */
    var outputUri: String? = null,
    var errorMsg: String? = null,
)
