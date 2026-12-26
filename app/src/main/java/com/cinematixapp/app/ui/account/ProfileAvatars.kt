package com.cinematixapp.app.ui.account

import com.cinematixapp.app.ui.components.BundledImages

/**
 * الصور الرمزية للملفات، مصدرها الوحيد هنا.
 *
 * الصور **محزومة في التطبيق** (`res/drawable-nodpi/avatar_*.webp`) لا تُجلب من
 * خادم شاهد: كانت تُطلب سابقاً بـ`type=avif`، وشاهد يخدمها `image/avif`، وCoil
 * 2.7 لا يفكّ AVIF فظهرت دوائر فارغة. والحزم يمنع تكرار العطل نفسه لو حجبوا
 * ربط الصور أو غيّروا مساراتها، ويمنع أن تُعرض صورهم من خادمهم في كل تشغيل.
 *
 * ما يُحفظ في `avatarUrl` معرّف نصي (`res:avatar_male_4`) لا رقم مورد: الرقم
 * يتغيّر مع كل بناء، والنص يعمل على أي جهاز وأي إصدار. والملفات التي أُنشئت
 * قبل هذا الإصدار تحمل رابط شاهد كاملاً، ويُحوَّل عند العرض إلى المعرّف المحزوم
 * (`displayable`)، فلا يبقى ملف قديم بلا صورة.
 */
object ProfileAvatars {

    private fun avatar(name: String): String = BundledImages.token(name)

    val male: List<String> = listOf(
        avatar("avatar_male_4"),
        avatar("avatar_male_3"),
        avatar("avatar_male_2"),
        avatar("avatar_male_6"),
        avatar("avatar_male_5"),
        avatar("avatar_male_11"),
        avatar("avatar_male_16"),
        avatar("avatar_male_17")
    )

    val female: List<String> = listOf(
        avatar("avatar_female_7a"),
        avatar("avatar_female_5"),
        avatar("avatar_female_9"),
        avatar("avatar_female_8"),
        avatar("avatar_female_19"),
        avatar("avatar_female_21"),
        avatar("avatar_female_15"),
        avatar("avatar_female_2")
    )

    val all: List<String> get() = male + female

    /** ملف بلا اختيار لا يبقى بلا صورة: أول صورة هي الافتراضية. */
    val default: String get() = male.first()

    private val legacyPattern =
        Regex("""avatar-v3/(Male|Female)/(Male|Female)-([A-Za-z0-9]+)/""")

    /**
     * معرّف العرض: رابط شاهد القديم يتحوّل إلى المعرّف المحزوم، وأي رابط آخر
     * يبقى كما هو (يُجلب كالسابق).
     */
    fun displayable(value: String): String {
        if (value.startsWith(BundledImages.PREFIX)) return value
        val match = legacyPattern.find(value) ?: return value
        val kind = if (match.groupValues[1] == "Male") "male" else "female"
        return BundledImages.token("avatar_" + kind + "_" + match.groupValues[3].lowercase())
    }

    fun drawableOf(value: String): Int? = BundledImages.drawableOf(displayable(value))
}
