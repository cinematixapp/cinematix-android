package com.cinematixapp.app.ui.player

/**
 * رؤوس الطلبات التي يتوقعها سيرفر البث.
 *
 * تعريف واحد يستخدمه المشغل والتحميل معاً، بدلاً من نسختين تفترقان مع الوقت.
 */
fun playbackHeaders(existing: Map<String, String>? = null): Map<String, String> {
    val headers = mutableMapOf<String, String>()

    if (existing != null) {
        headers.putAll(existing)
    }

    headers.remove("user-agent")
    headers["User-Agent"] = "TDMuaNEW999"

    headers["Sec-Fetch-Dest"] = "video"
    headers["Sec-Fetch-Mode"] = "no-cors"
    headers["Sec-Fetch-Site"] = "cross-site"

    headers.remove("Referer")
    headers.remove("referer")
    headers["Referer"] = ""

    headers["Accept-Encoding"] = "identity"

    return headers
}
