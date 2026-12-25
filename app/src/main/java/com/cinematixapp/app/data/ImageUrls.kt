package com.cinematixapp.app.data

import android.net.Uri

/**
 * قرار واحد لكل صورة بعيدة: أي رابط نطلب فعلاً عند هذا العرض؟
 *
 *  - TMDB: مقاس جاهز في المسار، بلا وكيل. image.tmdb.org يقدّم w185/w342/w500…
 *    بترميز webp جيد، وإعادة ترميزه عبر wsrv كانت تُضخّم الحجم (47,804 بايت
 *    مقابل 26,482 لنفس الصورة) وتضيف رحلة شبكة.
 *  - بقية النطاقات: wsrv بعرض الشريحة، بجودة 75.
 *  - ما لا يُلمس: رابط ملفوف سابقاً، تخزيننا، data:/blob:/content:/file:،
 *    والمسارات النسبية.
 *
 * لا يغيّر هذا أي رابط محفوظ: القرار وقت الطلب فقط.
 */
object ImageUrls {

    /** أقل عرض مفيد: أصغر من ذلك لا يستحق طلباً منفصلاً. */
    const val MIN_WIDTH = 100

    /** أكبر عرض على أي هاتف أو جهاز لوحي؛ فوقه هدر بلا فائدة. */
    const val MAX_WIDTH = 1600

    /** عرض احتياطي حين لا يعرف Coil مقاس الشريحة (طلب بلا قيود). */
    const val DEFAULT_WIDTH = 720

    /** نقارب العرض إلى مضاعفات 100: عدد أقل من النسخ في كاش wsrv وكاش الجهاز. */
    private const val STEP = 100

    /**
     * 75 لا 90. على نفس الصورة: q=90 أعطى 63,902 بايت وq=75 أعطى 30,446،
     * فالجودة العالية كانت تُضخّم الصورة بدل أن تُصغّرها.
     */
    private const val QUALITY = 75

    private const val HOST = "wsrv.nl"
    private const val TMDB_HOST = "image.tmdb.org"

    /**
     * دلاء TMDB في المسار، مرتبة، ونختار أصغرها الذي لا يقل عن المطلوب.
     * للملصقات والخلفيات (jpg) وللشعارات (png/svg) قائمتان مختلفتان: w780 دلو
     * ملصق لا شعار، وطلبه لشعار يردّ 404 فيصل الشعار متأخراً بعد محاولة فاشلة.
     */
    private val TMDB_POSTER_BUCKETS = listOf(45, 92, 154, 185, 300, 342, 500, 780, 1280)
    private val TMDB_LOGO_BUCKETS = listOf(45, 92, 154, 185, 300, 500)

    /** 720 الشعار في الهيرو: يُطلب بمقاسه الأصلي (Size.ORIGINAL)، وهذا سقفه. */
    const val WIDTH_LOGO = DEFAULT_WIDTH

    /** نطاقاتنا وتخزيننا: لا تُمرَّر عبر خدمة خارجية. */
    private val OWN_HOSTS = listOf(
        "firebasestorage.googleapis.com",
        "storage.googleapis.com",
        "firebasestorage.app",
        "cinematix.watch",
        "cinematix-app.vercel.app"
    )

    /**
     * الرابط الذي يجب طلبه لهذه الصورة عند هذا العرض، أو null لتركه كما هو.
     *
     * [allowProxy] يتحكم بوكيل wsrv وحده: مقاس TMDB يُطبَّق دائماً لأنه لا يمرّ
     * بخدمة خارجية ولا يمكن أن يجعل الصورة أسوأ. إطفاء الوكيل لا يُلغي تحسيناً
     * مجانياً.
     */
    /**
     * مفتاح الكاش لهذه الصورة عند هذه الشريحة: الرابط الذي نطلبه **والوكيل
     * مفعّل**، لا الرابط الذي نُقل فعلاً.
     *
     * مفتاح Coil كان الرابط النهائي، فيتغيّر بتغيّر النقل لا الصورة: القاطع
     * يُطفئ الوكيل عشر دقائق فيصير للصورة مفتاح ثانٍ، ومحاولة الإعادة تجلب
     * الرابط الأصلي فتُخزَّن تحت مفتاح ثالث. وكل عودة إلى البطاقة تُخفق في
     * الكاش فتُنزّل من جديد. بهذا المفتاح تبقى الصورة نسخة واحدة أيّاً كان
     * الطريق الذي وصلت منه.
     */
    fun cacheKey(url: String?, widthPx: Int): String {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return resolve(raw, widthPx, allowProxy = true) ?: raw
    }

    fun resolve(url: String?, widthPx: Int, allowProxy: Boolean = true): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null

        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        // data:, blob:, content:, file:, والمسارات النسبية: تبقى كما هي
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.lowercase() ?: return null
        if (host == HOST || host == "images.weserv.nl") return null
        if (OWN_HOSTS.any { host == it || host.endsWith(".$it") }) return null

        if (host == TMDB_HOST) return tmdbBucket(raw, uri, widthPx)
        if (!allowProxy) return null
        return wrap(raw, widthPx)
    }

    /** هل هذا الرابط غلاف wsrv؟ السقف والقاطع ينطبقان عليه وحده. */
    fun isProxyUrl(url: String): Boolean = url.startsWith("https://$HOST/")

    /** عرض الطلب من wsrv: مقارب لأعلى إلى مضاعفات 100 ومحصور بين الحدين. */
    fun normalizeWidth(widthPx: Int): Int {
        val base = if (widthPx <= 0) DEFAULT_WIDTH else widthPx
        val rounded = ((base + STEP - 1) / STEP) * STEP
        return rounded.coerceIn(MIN_WIDTH, MAX_WIDTH)
    }

    /**
     * مقاس TMDB: نستبدل مقطع المسار الثالث (w500 أو original) بأصغر دلو لا يقل
     * عن العرض المطلوب. TMDB يولّد كل الدلاء من الأصل، فلا خطر تكبير صورة صغيرة.
     */
    private fun tmdbBucket(raw: String, uri: Uri, widthPx: Int): String? {
        val segments = uri.pathSegments
        if (segments.size < 4 || segments[0] != "t" || segments[1] != "p") return null

        val current = segments[2]
        val wanted = if (widthPx <= 0) DEFAULT_WIDTH else widthPx
        // الامتداد يحدد عائلة المقاسات؛ وغير المعروف يعامل معاملة الملصق
        val extension = segments.last().substringAfterLast('.', "").lowercase()
        val buckets = if (extension == "png" || extension == "svg") {
            TMDB_LOGO_BUCKETS
        } else {
            TMDB_POSTER_BUCKETS
        }
        val bucket = buckets.firstOrNull { it >= wanted }
        val segment = if (bucket == null) "original" else "w$bucket"
        if (segment == current) return null

        val prefix = "/t/p/$current/"
        val index = raw.indexOf(prefix)
        if (index < 0) return null
        return raw.substring(0, index) + "/t/p/$segment/" + raw.substring(index + prefix.length)
    }

    /** غلاف wsrv للنطاقات الأخرى. */
    private fun wrap(raw: String, widthPx: Int): String {
        val width = normalizeWidth(widthPx)
        return "https://$HOST/?url=${Uri.encode(raw)}&w=$width&output=webp&q=$QUALITY&we"
    }
}
