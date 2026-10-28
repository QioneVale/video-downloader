package com.videodownloader.app.data.api

import android.content.Context
import com.videodownloader.app.data.api.model.DashStream
import com.videodownloader.app.data.api.model.PlayUrlData
import com.videodownloader.app.data.api.model.PgcEpisode
import com.videodownloader.app.data.api.model.PgcSeasonResult
import com.videodownloader.app.data.api.model.ViewData
import com.videodownloader.app.data.local.BiliCookie

/** 用户输入解析出的视频标识（支持 BV / av / ep / ss 四种） */
sealed class VideoId {
    data class Bv(val bvid: String) : VideoId()
    data class Av(val aid: Long) : VideoId()
    data class Ep(val epId: Long) : VideoId()
    data class Ss(val seasonId: Long) : VideoId()
}

/** 仓库层：负责提取 BV/AV/EP/SS、取 WBI 密钥、构造签名请求 */
class BiliRepository(private val context: Context) {

    private val api = ApiClient.api

    @Volatile
    private var wbiImgKey: String = ""
    @Volatile
    private var wbiSubKey: String = ""

    fun updateCookie(c: BiliCookie) {
        ApiClient.updateCookie(c)
    }

    /** 从用户输入（纯编号或完整链接）识别视频标识，支持 BV/av/ep/ss */
    fun extractId(input: String): VideoId? {
        val t = input.trim()
        if (t.isEmpty()) return null
        Regex("(BV[0-9A-Za-z]{10})").find(t)?.let { return VideoId.Bv(it.value) }
        Regex("(?i)av(\\d{1,15})").find(t)?.let { return VideoId.Av(it.groupValues[1].toLong()) }
        Regex("(?i)ep(\\d{1,15})").find(t)?.let { return VideoId.Ep(it.groupValues[1].toLong()) }
        Regex("(?i)ss(\\d{1,15})").find(t)?.let { return VideoId.Ss(it.groupValues[1].toLong()) }
        return null
    }

    private fun keyFromUrl(url: String?): String =
        url?.substringAfterLast('/')?.substringBefore('.') ?: ""

    /** nav 接口不需要签名，拿到 wbi_img 的 img_url/sub_url 文件名即密钥 */
    private suspend fun refreshWbiKeys() {
        if (wbiImgKey.isNotBlank() && wbiSubKey.isNotBlank()) return
        val resp = api.getNav(BiliConfig.BASE_URL + "x/web-interface/nav")
        if (resp.code == 0) {
            val img = resp.data?.wbiImg
            wbiImgKey = keyFromUrl(img?.imgUrl)
            wbiSubKey = keyFromUrl(img?.subUrl)
        }
    }

    suspend fun fetchVideoInfo(bvid: String): ViewData {
        refreshWbiKeys()
        val signed = WbiSignUtil.sign(mapOf("bvid" to bvid), wbiImgKey, wbiSubKey)
        val resp = api.getView(BiliConfig.BASE_URL + "x/web-interface/wbi/view?$signed")
        if (resp.code != 0) throw BiliApiException(resp.code, resp.message)
        return resp.data ?: throw BiliApiException(-1, "未获取到视频信息")
    }

    /** AV 号走老接口，无需 WBI 签名 */
    suspend fun fetchVideoInfoByAid(aid: Long): ViewData {
        val resp = api.getViewByAid(BiliConfig.BASE_URL + "x/web-interface/view?aid=$aid")
        if (resp.code != 0) throw BiliApiException(resp.code, resp.message)
        return resp.data ?: throw BiliApiException(-1, "未获取到视频信息")
    }

    suspend fun fetchPlayUrl(bvid: String, cid: Long): PlayUrlData {
        refreshWbiKeys()
        val params = mapOf(
            "bvid" to bvid,
            "cid" to cid.toString(),
            "fnval" to BiliConfig.FNVAL,
            "fnver" to "0",
            "fourk" to "1",
        )
        val signed = WbiSignUtil.sign(params, wbiImgKey, wbiSubKey)
        val resp = api.getPlayUrl(BiliConfig.BASE_URL + "x/player/wbi/playurl?$signed")
        if (resp.code != 0) throw BiliApiException(resp.code, resp.message)
        return resp.data ?: throw BiliApiException(-1, "未获取到播放地址")
    }

    /** 番剧季信息（ep 或 ss 均可查询；无需签名） */
    suspend fun fetchPgcSeason(epId: Long? = null, seasonId: Long? = null): PgcSeasonResult {
        val query = when {
            epId != null -> "ep_id=$epId"
            seasonId != null -> "season_id=$seasonId"
            else -> throw BiliApiException(-1, "缺少番剧参数")
        }
        val resp = api.getPgcSeason(BiliConfig.BASE_URL + "pgc/view/web/season?$query")
        if (resp.code != 0) throw BiliApiException(resp.code, resp.message)
        return resp.result ?: throw BiliApiException(-1, "未获取到番剧信息")
    }

    /** 番剧播放地址（pgc/player/web/v2；无需 WBI 签名） */
    suspend fun fetchPgcPlayUrl(epId: Long, cid: Long): PlayUrlData {
        val url = BiliConfig.BASE_URL +
            "pgc/player/web/v2/playurl?ep_id=$epId&cid=$cid" +
            "&fnval=${BiliConfig.FNVAL}&fnver=0&fourk=1"
        val resp = api.getPgcPlayUrl(url)
        if (resp.code != 0) throw BiliApiException(resp.code, resp.message)
        val data = resp.result?.videoInfo ?: throw BiliApiException(-1, "未获取到番剧播放地址")
        return data
    }

    companion object {
        // B 站画质码 -> 可读名称
        fun qualityName(quality: Int): String = when (quality) {
            127 -> "8K 超高清"
            126 -> "杜比视界"
            125 -> "HDR 真彩"
            120 -> "4K 超清"
            116 -> "1080P 60帧"
            112 -> "1080P 高码率"
            80 -> "1080P 高清"
            74 -> "720P 60帧"
            64 -> "720P 高清"
            32 -> "480P 清晰"
            16 -> "360P 流畅"
            6 -> "240P 极速"
            else -> "$quality"
        }

        // 音频流音质码 -> 可读名称
        fun audioName(id: Int?): String = when (id) {
            30251 -> "Hi-Res 无损"
            30250, 30255 -> "杜比全景声"
            30280 -> "192K 高品质"
            30232 -> "132K 中品质"
            30216 -> "64K 普通"
            else -> id?.toString() ?: "未知"
        }

        /** 汇总普通/杜比/Hi-Res 全部音轨，按音质从高到低排序（供音质选择列表用） */
        fun allAudio(dash: com.videodownloader.app.data.api.model.Dash?): List<DashStream> {
            val list = mutableListOf<DashStream>()
            list += dash?.audio ?: emptyList()
            list += dash?.dolby?.audio ?: emptyList()
            dash?.flac?.audio?.let { list += it }
            return list
                .filter { !it.baseUrl.isNullOrBlank() }
                .sortedByDescending { audioPriority(it.id) }
        }

        /** 音频流按音质从高到低排序（供音质选择列表用） */
        fun sortedAudio(streams: List<DashStream>?): List<DashStream> =
            (streams ?: emptyList())
                .filter { !it.baseUrl.isNullOrBlank() }
                .sortedByDescending { audioPriority(it.id) }

        private fun audioPriority(id: Int?): Int = when (id) {
            30251 -> 60
            30250, 30255 -> 50
            30280 -> 40
            30232 -> 30
            30216 -> 20
            else -> 10
        }

        /** 兼容旧调用：取最高音质 */
        fun bestAudio(streams: List<DashStream>?): DashStream? = sortedAudio(streams).firstOrNull()
    }
}

class BiliApiException(val code: Int, override val message: String?) : Exception(message)
