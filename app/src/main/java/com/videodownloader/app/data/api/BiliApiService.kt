package com.videodownloader.app.data.api

import com.videodownloader.app.data.api.model.NavResponse
import com.videodownloader.app.data.api.model.PlayUrlResponse
import com.videodownloader.app.data.api.model.PgcPlayUrlResponse
import com.videodownloader.app.data.api.model.PgcSeasonResponse
import com.videodownloader.app.data.api.model.ViewResponse
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * 使用 @Url 动态传入已签名的完整 URL（WBI 签名在仓库层完成）。
 * Cookie 由 OkHttp 拦截器统一注入，这里不需要再手动传。
 */
interface BiliApiService {

    @GET
    suspend fun getNav(@Url url: String): NavResponse

    @GET
    suspend fun getView(@Url url: String): ViewResponse

    @GET
    suspend fun getPlayUrl(@Url url: String): PlayUrlResponse

    /** AV 号查询视频信息（x/web-interface/view 老接口，无需 WBI 签名） */
    @GET
    suspend fun getViewByAid(@Url url: String): ViewResponse

    /** 番剧/影视季信息（无需签名） */
    @GET
    suspend fun getPgcSeason(@Url url: String): PgcSeasonResponse

    /** 番剧播放地址（pgc/player/web/v2，无需 WBI 签名） */
    @GET
    suspend fun getPgcPlayUrl(@Url url: String): PgcPlayUrlResponse
}