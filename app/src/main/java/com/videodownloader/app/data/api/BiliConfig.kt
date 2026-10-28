package com.videodownloader.app.data.api

/** B 站接口相关常量统一收口，便于后续维护与更新 */
object BiliConfig {
    const val BASE_URL = "https://api.bilibili.com/"

    // 模拟浏览器 UA，降低被风控拦截的概率
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    const val REFERER = "https://www.bilibili.com/"
    const val ORIGIN = "https://www.bilibili.com"

    // fnval 位标志：16=DASH，64=HDR，128=8K，256=杜比音效，512=AV1，1024/2048=其它高级流
    // 4048 为常见的“请求全部可用流”组合值
    const val FNVAL = "4048"
}