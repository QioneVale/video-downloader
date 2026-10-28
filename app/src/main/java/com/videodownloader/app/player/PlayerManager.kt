package com.videodownloader.app.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer

/**
 * Media3 ExoPlayer 封装。
 * - 默认使用 MediaCodec 硬解（无需额外配置，系统优先走硬件解码器）；
 * - 通过 DefaultLoadControl 调大缓冲，保证高清大文件播放流畅不卡顿；
 * - 播放本地 content:// / file:// URI。
 */
object PlayerManager {

    fun create(context: Context, uri: String): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* 最小缓冲 */ 32_000,
                /* 最大缓冲 */ 64_000,
                /* 播放前缓冲 */ 1_500,
                /* 重新缓冲 */ 5_000,
            )
            .build()

        return ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
    }

    fun release(player: ExoPlayer) {
        player.release()
    }
}