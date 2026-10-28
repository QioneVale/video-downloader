package com.videodownloader.app.ytdlp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * 「全网下载」页的 ViewModel：调用 YtDlpEngine 解析与下载任意站点视频。
 */
class YtDlpViewModel(application: Application) : AndroidViewModel(application) {

    data class UiState(
        val input: String = "",
        val isLoading: Boolean = false,
        val error: String? = null,
        val info: YtVideoInfo? = null,
        val selectedFormat: YtFormat? = null,
        val progress: Float = 0f,
        val speedText: String = "",
        /** 当前阶段文案：解析/下载中/完成/失败 */
        val status: String = "",
        val outputUri: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        YtDlpEngine.setProgressListener { event ->
            when (event) {
                is YtProgress.Downloading -> {
                    val ratio = if (event.total > 0) {
                        event.downloaded.toFloat() / event.total
                    } else {
                        0f
                    }
                    _state.value = _state.value.copy(
                        progress = ratio.coerceIn(0f, 1f),
                        speedText = formatSpeed(event.speed),
                        status = "下载中",
                    )
                }
                is YtProgress.Finished -> {
                    _state.value = _state.value.copy(status = "处理中")
                }
            }
        }
    }

    fun onInputChange(v: String) {
        _state.value = _state.value.copy(input = v)
    }

    fun parse() {
        val url = _state.value.input.trim()
        if (url.isEmpty()) {
            _state.value = _state.value.copy(error = "请输入视频链接")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isLoading = true, error = null, info = null, outputUri = null, status = "解析中"
            )
            try {
                val info = YtDlpEngine.extract(url)
                // 默认选「已合并且画质最高」的格式，避免下载后还需 ffmpeg 合并
                val default = info.formats
                    .filter { it.isMerged }
                    .maxByOrNull { it.height ?: 0 }
                    ?: info.formats.firstOrNull()
                _state.value = _state.value.copy(
                    isLoading = false,
                    info = info,
                    selectedFormat = default,
                    status = "",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, status = "", error = e.message)
            }
        }
    }

    fun selectFormat(f: YtFormat) {
        _state.value = _state.value.copy(selectedFormat = f)
    }

    fun download() {
        val s = _state.value
        val url = s.input.trim()
        val info = s.info ?: return
        if (url.isEmpty()) return

        viewModelScope.launch {
            _state.value = _state.value.copy(error = null, progress = 0f, status = "下载中", outputUri = null)
            try {
                val dir = File(getApplication<Application>().cacheDir, "ytdlp_download")
                val file = YtDlpEngine.download(url, s.selectedFormat?.formatId, dir)
                val uri = YtDlpSaver.saveVideo(getApplication(), file, info.title)
                _state.value = _state.value.copy(
                    status = "完成",
                    progress = 1f,
                    speedText = "",
                    outputUri = uri,
                )
                dir.deleteRecursively()
            } catch (e: Exception) {
                _state.value = _state.value.copy(status = "失败", error = e.message)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        YtDlpEngine.setProgressListener(null)
    }

    private fun formatSpeed(bytesPerSec: Double): String {
        if (bytesPerSec <= 0) return ""
        val kb = bytesPerSec / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1) "%.1f MB/s".format(mb) else "%.0f KB/s".format(kb)
    }
}
