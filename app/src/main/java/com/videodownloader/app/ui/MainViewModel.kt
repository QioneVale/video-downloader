package com.videodownloader.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.videodownloader.app.data.api.BiliRepository
import com.videodownloader.app.data.api.VideoId
import com.videodownloader.app.data.api.model.DashStream
import com.videodownloader.app.data.api.model.PlayUrlData
import com.videodownloader.app.data.local.BiliCookie
import com.videodownloader.app.data.local.CookieStore
import com.videodownloader.app.download.ContentType
import com.videodownloader.app.download.DownloadItem
import com.videodownloader.app.download.DownloadManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 统一的「子集」：普通视频的分 P / 番剧的话数 */
data class EpisodeOption(val cid: Long, val label: String, val epId: Long? = null)

/** 清晰度选项 */
data class QualityOption(val quality: Int, val label: String)

/** 音质选项 */
data class AudioOption(val id: Int?, val label: String, val url: String)

/** 视频编码选项（avc1 / hev1 / av01 …） */
data class CodecOption(val codec: String, val label: String)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    data class UiState(
        val input: String = "",
        val isLoading: Boolean = false,
        val error: String? = null,
        val title: String = "",
        val hint: String = "",
        /** 普通视频的 bvid（AV 查询后回填），换 P 时要用 */
        val bvid: String = "",
        // 解析结果
        val videoId: VideoId? = null,
        val episodes: List<EpisodeOption> = emptyList(),
        val selectedEpisode: EpisodeOption? = null,
        // 流与选项
        val play: PlayUrlData? = null,
        val qualities: List<QualityOption> = emptyList(),
        val selectedQuality: QualityOption? = null,
        val audios: List<AudioOption> = emptyList(),
        val selectedAudio: AudioOption? = null,
        val codecs: List<CodecOption> = emptyList(),
        val selectedCodec: CodecOption? = null,
        val contentType: ContentType = ContentType.AV_WITH_AUDIO,
        // 视频信息弹窗
        val showSheet: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val repo = BiliRepository(application)

    init {
        // 启动时把本地 Cookie 注入网络层
        repo.updateCookie(CookieStore.read(getApplication()))
    }

    fun onInputChange(v: String) {
        _state.value = _state.value.copy(input = v, error = null)
    }

    /** 解析（BV/AV/EP/SS 自动识别），成功后弹出「视频信息」面板 */
    fun parse() {
        val id = repo.extractId(_state.value.input) ?: run {
            _state.value = _state.value.copy(error = "无法识别，请输入 BV/AV/EP/SS 号或对应链接")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null, showSheet = false)
            try {
                when (id) {
                    is VideoId.Bv -> loadNormal(info = repo.fetchVideoInfo(id.bvid), videoId = id)
                    is VideoId.Av -> loadNormal(info = repo.fetchVideoInfoByAid(id.aid), videoId = id)
                    is VideoId.Ep -> loadBangumi(epId = id.epId, seasonId = null)
                    is VideoId.Ss -> loadBangumi(epId = null, seasonId = id.seasonId)
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    /** 普通视频：view → 选第一个 P → playurl */
    private suspend fun loadNormal(info: com.videodownloader.app.data.api.model.ViewData, videoId: VideoId) {
        val pages = info.pages.orEmpty()
            .filter { it.cid != null }
            .map { EpisodeOption(cid = it.cid!!, label = it.part ?: "P${it.page ?: 1}") }
            .ifEmpty { throw IllegalStateException("未获取到分P信息") }
        val first = pages.first()
        val play = repo.fetchPlayUrl(info.bvid ?: "", first.cid)
        applyPlayData(
            videoId = videoId,
            title = info.title ?: "未知标题",
            hint = "",
            episodes = pages,
            selected = first,
            play = play,
        )
    }

    /** 番剧：season → 第一话 → pgc playurl */
    private suspend fun loadBangumi(epId: Long?, seasonId: Long?) {
        val season = repo.fetchPgcSeason(epId = epId, seasonId = seasonId)
        val episodes = season.episodes.orEmpty()
            .filter { it.cid != null && it.id != null }
            .map { EpisodeOption(cid = it.cid!!, label = it.displayTitle.ifBlank { "第${it.id}话" }, epId = it.id) }
            .ifEmpty { throw IllegalStateException("未获取到番剧集数") }
        val first = episodes.first()
        val play = repo.fetchPgcPlayUrl(first.epId!!, first.cid)
        applyPlayData(
            videoId = VideoId.Ep(first.epId!!),
            title = season.title ?: "未知番剧",
            hint = "此视频未经允许禁止转载",
            episodes = episodes,
            selected = first,
            play = play,
        )
    }

    /** 把 playurl 的 DASH 数据整理成 UI 可选的清晰度/音质/编码 */
    private fun applyPlayData(
        videoId: VideoId,
        title: String,
        hint: String,
        episodes: List<EpisodeOption>,
        selected: EpisodeOption,
        play: PlayUrlData,
    ) {
        val videos = play.dash?.video.orEmpty().filter { !it.baseUrl.isNullOrBlank() }
        if (videos.isEmpty()) {
            _state.value = _state.value.copy(
                isLoading = false,
                error = "未获取到 DASH 视频流，请检查 Cookie 是否有效（高画质需登录/大会员）",
            )
            return
        }
        val qualities = videos.distinctBy { it.id }
            .sortedByDescending { it.id ?: 0 }
            .map { QualityOption(it.id ?: 0, BiliRepository.qualityName(it.id ?: 0)) }

        val audios = BiliRepository.allAudio(play.dash)
            .map { AudioOption(it.id, BiliRepository.audioName(it.id), it.baseUrl!!) }
            .distinctBy { it.id }

        _state.value = _state.value.copy(
            isLoading = false,
            title = title,
            hint = hint,
            videoId = videoId,
            bvid = (videoId as? VideoId.Bv)?.bvid ?: _state.value.bvid,
            episodes = episodes,
            selectedEpisode = selected,
            play = play,
            qualities = qualities,
            audios = audios,
            selectedAudio = audios.firstOrNull(),
            showSheet = true,
            error = null,
        )
        // 选中最高清晰度，并联动编码
        qualities.firstOrNull()?.let { selectQuality(it) }
    }

    /** 切换子集（换 P / 换话）后重新拉取播放地址 */
    fun selectEpisode(ep: EpisodeOption) {
        val s = _state.value
        if (ep.cid == s.selectedEpisode?.cid) return
        val videoId = s.videoId ?: return
        _state.value = s.copy(selectedEpisode = ep, isLoading = true, showSheet = true)
        viewModelScope.launch {
            try {
                val play = when (videoId) {
                    is VideoId.Ep -> repo.fetchPgcPlayUrl(ep.epId ?: videoId.epId, ep.cid)
                    else -> repo.fetchPlayUrl(_state.value.bvid, ep.cid)
                }
                // 重新整理选项但保留当前清晰度选择
                val videos = play.dash?.video.orEmpty().filter { !it.baseUrl.isNullOrBlank() }
                val qualities = videos.distinctBy { it.id }
                    .sortedByDescending { it.id ?: 0 }
                    .map { QualityOption(it.id ?: 0, BiliRepository.qualityName(it.id ?: 0)) }
                val audios = BiliRepository.allAudio(play.dash)
                    .map { AudioOption(it.id, BiliRepository.audioName(it.id), it.baseUrl!!) }
                    .distinctBy { it.id }
                val keptQuality = s.selectedQuality?.let { q -> qualities.firstOrNull { it.quality == q.quality } }
                    ?: qualities.firstOrNull()
                _state.value = _state.value.copy(
                    isLoading = false, play = play,
                    qualities = qualities, audios = audios,
                    selectedAudio = audios.firstOrNull(),
                    selectedQuality = keptQuality,
                )
                keptQuality?.let { selectQuality(it) }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    /** 选清晰度 → 联动该画质下可用的编码 */
    fun selectQuality(q: QualityOption) {
        val s = _state.value
        val videos = s.play?.dash?.video.orEmpty().filter { !it.baseUrl.isNullOrBlank() }
        val codecs = videos.filter { it.id == q.quality }
            .mapNotNull { it.codecs?.substringBefore('.')?.lowercase() }
            .distinct()
            .map { c -> CodecOption(c, codecName(c)) }
            .ifEmpty { listOf(CodecOption("", "默认")) }
        _state.value = s.copy(
            selectedQuality = q,
            codecs = codecs,
            selectedCodec = codecs.firstOrNull { it.codec == "avc1" } ?: codecs.first(),
        )
    }

    fun selectAudio(a: AudioOption) {
        _state.value = _state.value.copy(selectedAudio = a)
    }

    fun selectCodec(c: CodecOption) {
        _state.value = _state.value.copy(selectedCodec = c)
    }

    fun selectContentType(t: ContentType) {
        _state.value = _state.value.copy(contentType = t)
    }

    fun dismissSheet() {
        _state.value = _state.value.copy(showSheet = false)
    }

    /** 加入缓存：按当前选项生成下载任务 */
    fun addToCache() {
        val s = _state.value
        val play = s.play ?: return
        val ep = s.selectedEpisode ?: return
        val videos = play.dash?.video.orEmpty().filter { !it.baseUrl.isNullOrBlank() }

        val videoStream: DashStream? = when (s.contentType) {
            ContentType.AUDIO_ONLY -> null
            else -> {
                val q = s.selectedQuality?.quality
                val codec = s.selectedCodec?.codec
                videos.firstOrNull { it.id == q && codec != null && it.codecs?.lowercase()?.startsWith(codec) == true }
                    ?: videos.firstOrNull { it.id == q }
                    ?: videos.firstOrNull()
            }
        }
        val audioStream: AudioOption? = when (s.contentType) {
            ContentType.VIDEO_ONLY -> null
            else -> s.selectedAudio
        }
        if (videoStream == null && audioStream == null) {
            _state.value = s.copy(error = "未选中任何可下载的流")
            return
        }
        if (s.contentType == ContentType.AV_WITH_AUDIO && (videoStream == null || audioStream == null)) {
            _state.value = s.copy(error = "该类型需要同时有视频和音频流")
            return
        }

        val idTag = s.videoId.let {
            when (it) {
                is VideoId.Bv -> it.bvid
                is VideoId.Av -> "av${it.aid}"
                is VideoId.Ep -> "ep${it.epId}"
                is VideoId.Ss -> "ss${it.seasonId}"
                null -> "unknown"
            }
        }
        val epLabel = ep.label.take(30)
        DownloadManager.enqueue(
            DownloadItem(
                id = "${idTag}_${ep.cid}_${s.contentType}_${System.currentTimeMillis()}",
                bvid = idTag,
                cid = ep.cid,
                title = if (s.episodes.size > 1) "${s.title}·$epLabel" else s.title,
                quality = buildString {
                    append(videoStream?.let { BiliRepository.qualityName(it.id ?: 0) } ?: "")
                    if (s.contentType == ContentType.AUDIO_ONLY) append(s.selectedAudio?.label ?: "音频")
                    if (s.contentType == ContentType.VIDEO_ONLY) append("（无声）")
                },
                videoUrl = videoStream?.baseUrl,
                audioUrl = audioStream?.url,
                contentType = s.contentType,
            )
        )
        _state.value = s.copy(showSheet = false, error = null)
    }

    fun loadCookie(): BiliCookie = CookieStore.read(getApplication())

    fun saveCookie(c: BiliCookie) {
        CookieStore.save(getApplication(), c)
        repo.updateCookie(c)
    }

    fun clearCookie() {
        CookieStore.clear(getApplication())
        repo.updateCookie(BiliCookie())
    }

    private fun codecName(c: String): String = when (c) {
        "avc1" -> "avc1（H.264 兼容）"
        "hev1", "hvc1" -> "hev1（H.265 高压）"
        "av01" -> "av01（AV1）"
        else -> c
    }
}
