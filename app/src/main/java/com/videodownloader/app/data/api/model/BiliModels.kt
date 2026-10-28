package com.videodownloader.app.data.api.model

import com.google.gson.annotations.SerializedName

// ---- nav 接口（用于取 wbi_img 密钥）----
data class NavResponse(
    val code: Int,
    val message: String?,
    val data: NavData?,
)

data class NavData(
    @SerializedName("wbi_img") val wbiImg: WbiImg?,
)

data class WbiImg(
    @SerializedName("img_url") val imgUrl: String?,
    @SerializedName("sub_url") val subUrl: String?,
)

// ---- view 接口（视频基本信息、分P）----
data class ViewResponse(
    val code: Int,
    val message: String?,
    val data: ViewData?,
)

data class ViewData(
    val bvid: String?,
    val title: String?,
    val pic: String?,
    val duration: Long?,
    val cid: Long?,
    val pages: List<Page>?,
)

data class Page(
    val cid: Long?,
    val page: Int?,
    val part: String?,
    val duration: Long?,
)

// ---- playurl 接口（DASH 音视频流）----
data class PlayUrlResponse(
    val code: Int,
    val message: String?,
    val data: PlayUrlData?,
)

data class PlayUrlData(
    val quality: Int?,
    val format: String?,
    val dash: Dash?,
    @SerializedName("support_formats") val supportFormats: List<SupportFormat>?,
    @SerializedName("accept_quality") val acceptQuality: List<Int>?,
)

data class Dash(
    val duration: Long?,
    val video: List<DashStream>?,
    val audio: List<DashStream>?,
    /** 杜比全景声音轨（仅部分视频/大会员） */
    val dolby: DolbyAudio?,
    /** Hi-Res 无损音轨（仅部分视频/大会员） */
    val flac: FlacAudio?,
)

data class DolbyAudio(
    val audio: List<DashStream>?,
)

data class FlacAudio(
    val audio: DashStream?,
)

data class DashStream(
    val id: Int?,
    // 兼容两种字段命名：新版 camelCase，老版 snake_case
    @SerializedName(value = "baseUrl", alternate = ["base_url"]) val baseUrl: String?,
    @SerializedName(value = "backupUrl", alternate = ["backup_url"]) val backupUrl: List<String>?,
    val codecs: String?,
    val bandwidth: Long?,
    val width: Int?,
    val height: Int?,
    @SerializedName("frameRate") val frameRate: String?,
    @SerializedName("mimeType") val mimeType: String?,
)

data class SupportFormat(
    val quality: Int?,
    val format: String?,
    @SerializedName("new_description") val newDescription: String?,
    @SerializedName("display_desc") val displayDesc: String?,
    val superscript: String?,
)

// ---- pgc/view/web/season（番剧/影视信息）----
data class PgcSeasonResponse(
    val code: Int,
    val message: String?,
    val result: PgcSeasonResult?,
)

data class PgcSeasonResult(
    val title: String?,
    @SerializedName("season_id") val seasonId: Long?,
    val episodes: List<PgcEpisode>?,
)

data class PgcEpisode(
    val id: Long?,
    val cid: Long?,
    /** 集数短标题（如 "1"） */
    val title: String?,
    @SerializedName("long_title") val longTitle: String?,
    val bvid: String?,
) {
    val displayTitle: String
        get() = if (!longTitle.isNullOrBlank()) "${title.orEmpty()} $longTitle".trim() else title.orEmpty()
}

// ---- pgc/player/web/v2/playurl（番剧播放地址；无需 WBI 签名）----
data class PgcPlayUrlResponse(
    val code: Int,
    val message: String?,
    val result: PgcPlayInfo?,
)

data class PgcPlayInfo(
    val quality: Int?,
    @SerializedName("video_info") val videoInfo: PlayUrlData?,
)