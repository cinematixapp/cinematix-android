package com.cinematixapp.app.ui.account

/**
 * الصور الرمزية للملفات، مصدرها الوحيد هنا.
 *
 * سبب وجود الملف: الصور كانت تُطلب بـ`type=avif`، وشاهد يخدمها فعلاً
 * `image/avif`، والمكتبة المستخدمة لعرض الصور في التطبيق (Coil 2.7) لا تفكّ
 * AVIF — فكانت الصورة تفشل وتظهر مكانها دائرة فارغة. الطلب الآن `type=png`
 * من نفس المسار، والرابط يعيد `image/png` فعلاً.
 *
 * الصور نفسها صور شاهد، فتبقى مطابقة لما اعتاده المستخدم.
 */
object ProfileAvatars {

    private const val QUERY = "?height=550&width=550&croppingPoint=&version=1&type=png"

    private fun male(id: String) =
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-$id/original/Male-$id.png$QUERY"

    private fun female(id: String) =
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-$id/original/Female-$id.png$QUERY"

    val male: List<String> = listOf(
        male("4"),
        male("3"),
        male("2"),
        male("6"),
        male("5"),
        male("11"),
        male("16"),
        male("17")
    )

    val female: List<String> = listOf(
        female("7a"),
        female("5"),
        female("9"),
        female("8"),
        female("19"),
        female("21"),
        female("15"),
        female("2")
    )

    val all: List<String> get() = male + female

    /** ملف بلا اختيار لا يبقى بلا صورة: أول صورة هي الافتراضية. */
    val default: String get() = male.first()

    /**
     * روابط قديمة محفوظة بـavif (ملف أُنشئ قبل هذا الإصدار) تُعاد صياغتها
     * لـpng عند العرض، فلا يبقى ملف قديم بلا صورة.
     */
    fun displayable(url: String): String =
        if (url.contains("shahid.mbc.net/mediaObject/avatar-v3/") && url.contains("type=avif")) {
            url.replace("type=avif", "type=png")
        } else {
            url
        }
}
