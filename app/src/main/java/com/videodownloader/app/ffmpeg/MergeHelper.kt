package com.videodownloader.app.ffmpeg

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/**
 * 使用 FFmpeg-Kit 在本地无损合并 DASH 音视频轨。
 *
 * 首选「流拷贝 -c copy」：不重编码，秒级完成、零画质损失，
 * H.264 / H.265 / AV1 视频 + AAC 音频均可无损封装进 MP4，天然保证音画同步。
 *
 * 若流拷贝失败（个别编码不兼容），自动回退到原生 mpeg4 重编码兜底
 * （使用 LGPL 全量包自带的 FFmpeg 原生编码器，避免依赖 GPL 的 libx264）。
 */
object MergeHelper {

    /** 无损合并（H.264/H.265 均适用） */
    private fun mergeArgs(video: File, audio: File, output: File): Array<String> = arrayOf(
        "-y",
        "-i", video.absolutePath,
        "-i", audio.absolutePath,
        "-map", "0:v:0",
        "-map", "1:a:0",
        "-c", "copy",
        "-movflags", "+faststart",
        "-avoid_negative_ts", "make_zero",
        "-max_muxing_queue_size", "1024",
        output.absolutePath,
    )

    /** 兜底重编码（统一压成 MPEG-4 Part2 + AAC，LGPL 原生编码器，保证兼容性） */
    private fun reEncodeArgs(video: File, audio: File, output: File): Array<String> = arrayOf(
        "-y",
        "-i", video.absolutePath,
        "-i", audio.absolutePath,
        "-map", "0:v:0",
        "-map", "1:a:0",
        "-c:v", "mpeg4",
        "-q:v", "5",
        "-c:a", "aac",
        "-b:a", "192k",
        "-movflags", "+faststart",
        "-avoid_negative_ts", "make_zero",
        "-max_muxing_queue_size", "1024",
        output.absolutePath,
    )

    /** 同步执行，返回是否成功。调用方需在 IO 线程中执行。 */
    fun merge(video: File, audio: File, output: File): Boolean {
        val session = FFmpegKit.executeWithArguments(mergeArgs(video, audio, output))
        if (ReturnCode.isSuccess(session.returnCode)) return true

        // 流拷贝失败 -> 重编码兜底
        if (output.exists()) output.delete()
        val fallback = FFmpegKit.executeWithArguments(reEncodeArgs(video, audio, output))
        return ReturnCode.isSuccess(fallback.returnCode)
    }
}