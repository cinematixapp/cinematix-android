package com.cinematixapp.app.data

import android.net.Uri

/**
 * غلاف واحد لكل صورة بعيدة: يحوّل رابط الصورة إلى wsrv.nl بعرض مناسب للعرض.
 *
 * الصور في الكتالوج تُخزَّن وتُحفظ كما هي؛ هذا الغلاف للعرض فقط، ولا يغيّر
 * أي رابط محفوظ في Firestore ولا في بيانات التنزيلات.
 *
 * قواعد الأمان:
 *  - لا نلفّ رابطاً ملفوفاً سابقاً (wsrv أو weserv) حتى لا نلفّ مرتين.
 *  - لا نلفّ تخزيننا الخاص (Firebase Storage ونطاقاتنا).
 *  - لا نلمس data: و blob: و content: و file: والمسارات النسبية.
 */
object ImageUrls {

    /** أقل عرض مفيد: أصغر من ذلك لا يستحق طلباً منفصلاً. */
    const val MIN_WIDTH = 100

    /** أكبر عرض على أي هاتف أو جهاز لوحي؛ فوقه هدر بلا فائدة. */
    const val MAX_WIDTH = 1600

    /** عرض احتياطي حين لا يعرف Coil مقاس الشريحة (طلب بلا قيود). */
    const val DEFAULT_WIDTH = 720

    /** نقارب العرض إلى مضاعفات 100: عدد أقل من النسخ في كاش wsrv وكاش الجهاز،
     *  وتسخين مسبق بعرض 400 يطابق بطاقة عرضها 330 بكسل. */
    private const val STEP = 100

    /** 90: لا يُنعّم الرسم. أقل من ذلك يظهر على لقطات الشاشة والنصوص داخلها. */
    private const val QUALITY = 90

    private const val HOST = "wsrv.nl"

    /**
     * عروض التسخين المسبق. التسخين يكتب في كاش القرص تحت الرابط الملفوف،
     * فيجب أن يكون عرضه هو نفسه الذي ستطلبه الشريحة، وإلا نزّلنا الصورة مرتين.
     * 400 يطابق بطاقة الملصق (110–130dp)، و800 بطاقة الخلفية، و1200 الهيرو
     * (عرض الشاشة الكامل مقارباً إلى 100)، و720 الشعار الذي يُطلب بمقاسه الأصلي.
     */
    const val WIDTH_POSTER = 400
    const val WIDTH_BACKDROP = 800
    const val WIDTH_HERO = 1200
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
     * يعيد رابط wsrv للصورة، أو null إذا كان الرابط لا يُلفّ (محلي، أو ملفوف
     * سابقاً، أو من تخزيننا). الغلاف نفسه لا يفشل: كل فشل يُعيد null.
     */
    fun wrap(url: String?, widthPx: Int): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null

        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        // data:, blob:, content:, file:, والمسارات النسبية: تبقى كما هي
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.lowercase() ?: return null
        if (host == HOST || host == "images.weserv.nl") return null
        if (OWN_HOSTS.any { host == it || host.endsWith(".$it") }) return null

        val width = normalizeWidth(widthPx)
        return "https://$HOST/?url=${Uri.encode(raw)}&w=$width&output=webp&q=$QUALITY&we"
    }

    /** عرض الطلب: مقارب لأعلى إلى مضاعفات 100 ومحصور بين الحدين. */
    fun normalizeWidth(widthPx: Int): Int {
        val base = if (widthPx <= 0) DEFAULT_WIDTH else widthPx
        val rounded = ((base + STEP - 1) / STEP) * STEP
        return rounded.coerceIn(MIN_WIDTH, MAX_WIDTH)
    }
}
