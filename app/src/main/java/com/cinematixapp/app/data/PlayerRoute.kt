package com.cinematixapp.app.data

/**
 * مسار المشغّل، مبنيّاً في مكان واحد.
 *
 * كان المسار يُبنى في ثلاثة أماكن بثلاث طرق، فمرّت الحلقة مرة كمعرّف عمل:
 * `player/<episodeId>/episode?content=<episodeId>`، فيقرأ المشغّل صفّاً
 * بمعرّف حلقة ولا يجده ويقول «المصدر غير متاح». البناء هنا واحد، ومختبَر.
 */
object PlayerRoute {

    fun build(
        id: String,
        type: String,
        url: String? = null,
        isResume: Boolean = false,
        contentId: String? = null
    ): String {
        val params = ArrayList<String>(3)
        if (!url.isNullOrEmpty()) params.add("url=" + encode(url))
        if (isResume) params.add("resume=true")
        if (!contentId.isNullOrEmpty()) params.add("content=" + encode(contentId))
        val base = "player/" + encode(id) + "/" + encode(type)
        return if (params.isEmpty()) base else base + "?" + params.joinToString("&")
    }

    /**
     * ترميز المسار: ما لا يحتاج ترميزاً يبقى كما هو (المعرّفات أرقام ونقاط)،
     * وما عداه يُرمَّز بالنسبة المئوية. لا يُستخدم URLEncoder لأن الفراغ عنده
     * يصبح «+» وهو خطأ في المسار.
     */
    fun encode(value: String): String {
        val builder = StringBuilder(value.length)
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val ch = byte.toInt() and 0xFF
            val safe = (ch in 'A'.code..'Z'.code) || (ch in 'a'.code..'z'.code) ||
                (ch in '0'.code..'9'.code) || ch == '-'.code || ch == '_'.code ||
                ch == '.'.code || ch == '~'.code
            if (safe) {
                builder.append(ch.toChar())
            } else {
                builder.append('%')
                builder.append(Character.toUpperCase(Character.forDigit((ch shr 4) and 0xF, 16)))
                builder.append(Character.toUpperCase(Character.forDigit(ch and 0xF, 16)))
            }
        }
        return builder.toString()
    }
}
