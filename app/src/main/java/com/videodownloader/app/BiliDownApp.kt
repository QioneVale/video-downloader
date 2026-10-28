package com.videodownloader.app

import com.videodownloader.app.download.DownloadManager
import com.chaquo.python.android.PyApplication

/**
 * Application 入口。
 * 继承 Chaquopy 的 PyApplication，以便在 App 启动时自动初始化内嵌 Python 运行时，
 * 供 yt-dlp 通用下载引擎使用。
 */
class BiliDownApp : PyApplication() {
    override fun onCreate() {
        super.onCreate()
        DownloadManager.init(this)
    }
}
