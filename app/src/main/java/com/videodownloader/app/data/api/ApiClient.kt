package com.videodownloader.app.data.api

import com.videodownloader.app.data.local.BiliCookie
import com.videodownloader.app.data.local.CookieStore
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** 网络客户端：模拟浏览器头 + Cookie 注入 + 轻量限速 + 重试 */
object ApiClient {

    @Volatile
    private var cookie: BiliCookie = BiliCookie()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(BrowserHeaderInterceptor())
            .addInterceptor(RetryInterceptor())
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BiliConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val api: BiliApiService by lazy { retrofit.create(BiliApiService::class.java) }

    fun updateCookie(c: BiliCookie) {
        cookie = c
    }

    /** 模拟浏览器请求头 + Cookie + 轻量限速（相邻请求间隔 >= 300ms） */
    private class BrowserHeaderInterceptor : Interceptor {

        @Volatile
        private var lastRequestAt = 0L

        override fun intercept(chain: Interceptor.Chain): Response {
            val now = System.currentTimeMillis()
            val wait = 300L - (now - lastRequestAt)
            if (wait > 0) Thread.sleep(wait)
            lastRequestAt = System.currentTimeMillis()

            val builder = chain.request().newBuilder()
                .header("User-Agent", BiliConfig.USER_AGENT)
                .header("Referer", BiliConfig.REFERER)
                .header("Origin", BiliConfig.ORIGIN)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9")

            val ck = CookieStore.toHeader(cookie)
            if (ck.isNotBlank()) builder.header("Cookie", ck)

            return chain.proceed(builder.build())
        }
    }

    /**
     * 处理 B 站风控：412（请求被拦截）、429（限流）、5xx 时退避重试。
     */
    private class RetryInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            var response: Response? = null
            var tryCount = 0
            while (tryCount < 3) {
                response?.close()
                response = chain.proceed(chain.request())
                val code = response.code
                if (code == 412 || code == 429 || code >= 500) {
                    tryCount++
                    Thread.sleep(500L * (1 shl tryCount)) // 500ms / 1s / 2s
                    continue
                }
                break
            }
            return response!!
        }
    }
}