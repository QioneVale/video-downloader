package com.videodownloader.app.data.local

import android.content.Context

/**
 * Cookie 仅保存在本机 SharedPreferences（应用私有目录），
 * 不会也不会被任何第三方服务器上传。
 */
object CookieStore {
    private const val PREFS = "bili_cookie"

    private const val KEY_SESSDATA = "SESSDATA"
    private const val KEY_BILI_JCT = "bili_jct"
    private const val KEY_BUVID3 = "buvid3"
    private const val KEY_BUVID4 = "buvid4"

    fun read(context: Context): BiliCookie {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return BiliCookie(
            sessData = sp.getString(KEY_SESSDATA, "").orEmpty(),
            biliJct = sp.getString(KEY_BILI_JCT, "").orEmpty(),
            buvid3 = sp.getString(KEY_BUVID3, "").orEmpty(),
            buvid4 = sp.getString(KEY_BUVID4, "").orEmpty(),
        )
    }

    fun save(context: Context, c: BiliCookie) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SESSDATA, c.sessData.trim())
            .putString(KEY_BILI_JCT, c.biliJct.trim())
            .putString(KEY_BUVID3, c.buvid3.trim())
            .putString(KEY_BUVID4, c.buvid4.trim())
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun toHeader(c: BiliCookie): String {
        val parts = mutableListOf<String>()
        if (c.sessData.isNotBlank()) parts += "SESSDATA=${c.sessData}"
        if (c.biliJct.isNotBlank()) parts += "bili_jct=${c.biliJct}"
        if (c.buvid3.isNotBlank()) parts += "buvid3=${c.buvid3}"
        if (c.buvid4.isNotBlank()) parts += "buvid4=${c.buvid4}"
        return parts.joinToString("; ")
    }
}

data class BiliCookie(
    val sessData: String = "",
    val biliJct: String = "",
    val buvid3: String = "",
    val buvid4: String = "",
) {
    val hasSession: Boolean get() = sessData.isNotBlank()
}