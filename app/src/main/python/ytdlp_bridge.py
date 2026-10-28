# -*- coding: utf-8 -*-
"""yt-dlp 通用下载桥接脚本（供 Kotlin 通过 Chaquopy 调用）。

职责：
1. extract(url)  —— 只解析不下载，返回标题/缩略图/时长/可选格式列表
2. download(url, format_id, out_dir) —— 真正下载，并通过 progress_hooks 把进度回传给 Kotlin

说明：本脚本跑在 Chaquopy 内嵌的 CPython 3.11 里，yt-dlp 作为纯 Python 包
被一起打进 APK，无需设备额外安装任何东西。
"""

import json
import threading

import yt_dlp

# ---- 进度回调（由 Kotlin 侧注入一个带 onProgress(str) 方法的对象）----
_callback = None
_callback_lock = threading.Lock()


def set_progress_callback(cb):
    """Kotlin 传入一个含 onProgress(str) 方法的对象，供进度回传。"""
    global _callback
    with _callback_lock:
        _callback = cb


def _emit(status, **data):
    with _callback_lock:
        cb = _callback
    if cb is None:
        return
    payload = json.dumps({"status": status, **data}, ensure_ascii=False, default=str)
    try:
        cb.onProgress(payload)
    except Exception:
        # 回调异常不应中断下载
        pass


def _progress_hook(d):
    status = d.get("status")
    if status == "downloading":
        _emit(
            "downloading",
            downloaded=d.get("downloaded_bytes") or 0,
            total=d.get("total_bytes") or d.get("total_bytes_estimate") or 0,
            speed=d.get("speed") or 0,
            eta=d.get("eta") or 0,
            filename=d.get("filename") or "",
        )
    elif status == "finished":
        _emit("finished", filename=d.get("filename") or "")


def _base_opts(cookies_file):
    opts = {
        "noprogress": True,
        "quiet": True,
        "no_warnings": True,
        "ignoreerrors": True,
    }
    if cookies_file:
        opts["cookiefile"] = cookies_file
    return opts


def _slim(info):
    """从 yt-dlp 的完整信息字典里挑出 UI 需要的字段，避免跨语言传超大对象。"""
    return {
        "id": info.get("id"),
        "title": info.get("title"),
        "uploader": info.get("uploader"),
        "duration": info.get("duration"),
        "thumbnail": info.get("thumbnail"),
        "webpage_url": info.get("webpage_url"),
        "formats": [
            {
                "format_id": f.get("format_id"),
                "ext": f.get("ext"),
                "height": f.get("height"),
                "width": f.get("width"),
                "vcodec": f.get("vcodec"),
                "acodec": f.get("acodec"),
                "filesize": f.get("filesize"),
                "format_note": f.get("format_note"),
            }
            for f in info.get("formats", [])
        ],
    }


def extract(url, cookies_file=""):
    """只解析元数据（不下载），返回 JSON 字符串。"""
    opts = _base_opts(cookies_file)
    opts["skip_download"] = True
    opts["noplaylist"] = False
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=False)

    if info is None:
        return json.dumps({"error": "解析失败"}, ensure_ascii=False)

    # 播放列表/合集：返回条目列表
    if info.get("_type") == "playlist":
        entries = [e for e in (info.get("entries") or []) if e]
        items = [_slim(e) for e in entries]
        return json.dumps(
            {"type": "playlist", "title": info.get("title"), "items": items},
            ensure_ascii=False,
            default=str,
        )

    return json.dumps(_slim(info), ensure_ascii=False, default=str)


def download(url, format_id, out_dir, cookies_file=""):
    """下载到 out_dir，返回 JSON：{"files": [实际文件路径, ...]}。"""
    opts = _base_opts(cookies_file)
    opts["format"] = format_id or "best"
    # 限制标题长度，避免文件名过长；restrictfilenames 做文件名安全化
    opts["outtmpl"] = out_dir + "/%(title).80s.%(ext)s"
    opts["progress_hooks"] = [_progress_hook]
    opts["noplaylist"] = True
    opts["restrictfilenames"] = True

    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=True)

    files = []
    if info:
        for rd in info.get("requested_downloads") or []:
            fp = rd.get("filepath")
            if fp:
                files.append(fp)
        # 某些提取器不填 requested_downloads，退回 _filename
        if not files and info.get("_filename"):
            files.append(info["_filename"])

    return json.dumps({"files": files}, ensure_ascii=False, default=str)
