package com.videodownloader.app.data.api

import java.net.URLEncoder
import java.security.MessageDigest
import java.util.TreeMap

/**
 * B 站 WBI 签名工具（纯函数，无网络依赖）。
 *
 * 算法流程：
 *  1. 从 `/x/web-interface/nav` 取得 `data.wbi_img.img_url` 与 `sub_url`；
 *  2. 取两者文件名（去掉扩展名）拼接为原始 key；
 *  3. 按固定下标表 [MIXIN_KEY_ENC_TAB] 抽取 32 位得到 mixin_key；
 *  4. 参数按字母序排序，拼上 wts 时间戳；
 *  5. w_rid = md5(排序后 query 串 + mixin_key)；
 *  6. 最终 URL 附带 wts 与 w_rid。
 *
 * 注意：MIXIN_KEY_ENC_TAB 及抽取规则需与 B 站当前版本保持一致，
 * 若签名失效（返回 -403/风控拦截），优先检查该表是否需要更新。
 */
object WbiSignUtil {

    // 从原始 mixin_key 中抽取 32 位的固定下标表
    private val MIXIN_KEY_ENC_TAB = intArrayOf(
        46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
        27, 43, 19, 26, 13, 22, 42, 48, 36, 12, 54, 2, 44, 44, 63, 51,
        56, 40, 7, 29, 9, 60, 5, 20, 37, 16, 62, 28, 59, 1, 24, 41,
        57, 31, 30, 34, 61, 25, 49, 55, 52, 11, 33, 21, 38, 6, 17, 0
    )

    /** 根据 img_key 与 sub_key 计算 32 位 mixin_key */
    fun mixinKey(imgKey: String, subKey: String): String {
        val orig = imgKey + subKey
        val sb = StringBuilder(32)
        for (i in 0 until 32) {
            val idx = MIXIN_KEY_ENC_TAB[i]
            if (idx >= 0 && idx < orig.length) sb.append(orig[idx])
        }
        return sb.toString()
    }

    /**
     * 将参数签名，返回可直接拼接到 URL 后的 query 串（已包含 wts 与 w_rid）。
     */
    fun sign(params: Map<String, String>, imgKey: String, subKey: String): String {
        val map = TreeMap<String, String>()
        params.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v }
        map["wts"] = (System.currentTimeMillis() / 1000).toString()

        val query = map.entries.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }
        val wRid = md5(query + mixinKey(imgKey, subKey))
        return "$query&w_rid=${enc(wRid)}"
    }

    private fun md5(input: String): String {
        val bytes = MessageDigest.getInstance("MD5")
            .digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(Character.forDigit((b.toInt() shr 4) and 0x0f, 16))
            sb.append(Character.forDigit(b.toInt() and 0x0f, 16))
        }
        return sb.toString()
    }

    private fun enc(s: String): String =
        URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}