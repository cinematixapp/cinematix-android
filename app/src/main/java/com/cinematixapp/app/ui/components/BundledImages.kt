package com.cinematixapp.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.cinematixapp.app.R

/**
 * صور الواجهة محزومة داخل التطبيق، لا تُجلب من خادم شاهد.
 *
 * السبب: الصور الرمزية وصور الفئات كانت روابط إلى `shahid.mbc.net`. أي حجب
 * لربط الصور أو تغيير في مساراتهم كان يعيد نفس العطل الذي أُصلح للتوّ — دوائر
 * فارغة — وكانت الصور تُعرض من خادمهم في كل تشغيل. صارت الآن ملفات في
 * `res/drawable-nodpi` بصيغة webp (وهي الصيغة المستخدمة أصلاً في التطبيق)،
 * فلا شيء يعتمد على شبكتهم، ولا شيء من رسمهم يُطلب وقت التشغيل.
 *
 * المعرّف المخزَّن في الملف يبقى نصاً (`res:avatar_male_4`) لأن `avatarUrl`
 * حقل نصي في وثيقة الملف: رقم `R.drawable.*` يتغيّر مع كل بناء ولا يصلح
 * للحفظ، والنص يصلح على كل جهاز وعلى أي إصدار.
 */
object BundledImages {

    const val PREFIX = "res:"

    private val legacyAvatarPattern =
        Regex("""avatar-v3/(Male|Female)/(Male|Female)-([A-Za-z0-9]+)/""")

    private val table: Map<String, Int> = mapOf(
        "avatar_female_15" to R.drawable.avatar_female_15,
        "avatar_female_19" to R.drawable.avatar_female_19,
        "avatar_female_2" to R.drawable.avatar_female_2,
        "avatar_female_21" to R.drawable.avatar_female_21,
        "avatar_female_5" to R.drawable.avatar_female_5,
        "avatar_female_7a" to R.drawable.avatar_female_7a,
        "avatar_female_8" to R.drawable.avatar_female_8,
        "avatar_female_9" to R.drawable.avatar_female_9,
        "avatar_male_11" to R.drawable.avatar_male_11,
        "avatar_male_16" to R.drawable.avatar_male_16,
        "avatar_male_17" to R.drawable.avatar_male_17,
        "avatar_male_2" to R.drawable.avatar_male_2,
        "avatar_male_3" to R.drawable.avatar_male_3,
        "avatar_male_4" to R.drawable.avatar_male_4,
        "avatar_male_5" to R.drawable.avatar_male_5,
        "avatar_male_6" to R.drawable.avatar_male_6,
        "discover_action" to R.drawable.discover_action,
        "discover_arabic" to R.drawable.discover_arabic,
        "discover_bollywood" to R.drawable.discover_bollywood,
        "discover_comedy" to R.drawable.discover_comedy,
        "discover_coming_soon" to R.drawable.discover_coming_soon,
        "discover_crime" to R.drawable.discover_crime,
        "discover_drama" to R.drawable.discover_drama,
        "discover_egyptian" to R.drawable.discover_egyptian,
        "discover_family" to R.drawable.discover_family,
        "discover_horror" to R.drawable.discover_horror,
        "discover_kids" to R.drawable.discover_kids,
        "discover_korean" to R.drawable.discover_korean,
        "discover_programs" to R.drawable.discover_programs,
        "discover_ramadan" to R.drawable.discover_ramadan,
        "discover_romantic" to R.drawable.discover_romantic,
        "discover_sci_fi" to R.drawable.discover_sci_fi,
        "discover_theatre" to R.drawable.discover_theatre,
        "discover_turkish" to R.drawable.discover_turkish,
        "discover_turkish_dubbed" to R.drawable.discover_turkish_dubbed,
        "discover_western" to R.drawable.discover_western,
        "genre_films_arabic" to R.drawable.genre_films_arabic,
        "genre_films_foreign" to R.drawable.genre_films_foreign,
        "genre_series_egyptian" to R.drawable.genre_series_egyptian,
        "genre_series_foreign" to R.drawable.genre_series_foreign,
        "genre_series_gulf" to R.drawable.genre_series_gulf,
        "genre_series_turkish" to R.drawable.genre_series_turkish,
        // ملصقات فئات شاشة الاختيار: ملصق عمل حقيقي من الكتالوج لكل فئة، محزوم في التطبيق.
        "pick_series_egyptian" to R.drawable.pick_series_egyptian,
        "pick_series_arabic" to R.drawable.pick_series_arabic,
        "pick_series_foreign" to R.drawable.pick_series_foreign,
        "pick_series_turkish" to R.drawable.pick_series_turkish,
        "pick_series_asian" to R.drawable.pick_series_asian,
        "pick_series_gulf" to R.drawable.genre_series_gulf,
        "pick_films_arabic" to R.drawable.pick_films_arabic,
        "pick_films_foreign" to R.drawable.pick_films_foreign,
        "pick_films_hollywood" to R.drawable.pick_films_hollywood,
        "pick_films_turkish" to R.drawable.pick_films_turkish,
        "pick_films_animation" to R.drawable.pick_films_animation,
        "pick_films_asian" to R.drawable.pick_films_asian,

        // فئات شاشة الاختيار: اسم الملف يدل على الفئة لا على العمل الذي بداخلها،
        // فتبديل صورةٍ لاحقاً ملفٌ مكان ملف بلا أي تغيير في المنطق
        "cat_series_turkish" to R.drawable.cat_series_turkish,
        "cat_series_egyptian" to R.drawable.cat_series_egyptian,
        "cat_series_foreign" to R.drawable.cat_series_foreign,
        "cat_series_arabic" to R.drawable.cat_series_arabic,
        "cat_series_gulf" to R.drawable.cat_series_gulf,
        "cat_series_asian" to R.drawable.cat_series_asian,
        "cat_series_action" to R.drawable.cat_series_action,
        "cat_series_animation" to R.drawable.cat_series_animation,
        "cat_films_arabic" to R.drawable.cat_films_arabic,
        "cat_films_foreign" to R.drawable.cat_films_foreign,
        "cat_films_hollywood" to R.drawable.cat_films_hollywood,
        "cat_films_turkish" to R.drawable.cat_films_turkish,
        "cat_films_animation" to R.drawable.cat_films_animation,
        "cat_films_asian" to R.drawable.cat_films_asian,
        "cat_comedy" to R.drawable.cat_comedy,
        "cat_crime" to R.drawable.cat_crime,
        "cat_programs" to R.drawable.cat_programs,
        "catf_arabic" to R.drawable.catf_arabic,
        "catf_foreign" to R.drawable.catf_foreign,
        "catf_animation" to R.drawable.catf_animation,
        "catf_indian" to R.drawable.catf_indian,
        "catf_turkish" to R.drawable.catf_turkish,
        "catf_programs" to R.drawable.catf_programs,
        "catf_drama" to R.drawable.catf_drama,
        "catf_comedy" to R.drawable.catf_comedy,
        "catf_family" to R.drawable.catf_family,
        "catf_adventure" to R.drawable.catf_adventure,
        "catf_crime" to R.drawable.catf_crime,
        "catf_action" to R.drawable.catf_action,
        "catf_cartoon" to R.drawable.catf_cartoon,
        "catf_thriller" to R.drawable.catf_thriller,
        "catf_scifi" to R.drawable.catf_scifi,
        "catf_romance" to R.drawable.catf_romance,
        "catf_mystery" to R.drawable.catf_mystery,
        "catf_fantasy" to R.drawable.catf_fantasy,
    )

    /**
     * معرّف الرسم لأي قيمة محفوظة: معرّف نصي، أو رابط شاهد قديم.
     *
     * التحويل من الرابط القديم يحدث هنا، في مسار الرسم نفسه، لأن الملفات التي
     * أُنشئت قبل الحزم تحمل رابطاً كاملاً إلى خادم شاهد؛ بدون هذا التحويل كانت
     * ستُجلب منه في كل رسم وتصير فارغة يوم يحجبونه — وهو نفس العطل الذي جاء
     * الحزم لإنهائه.
     */
    fun drawableOf(value: String?): Int? {
        if (value.isNullOrBlank()) return null
        val key = when {
            value.startsWith(PREFIX) -> value.removePrefix(PREFIX)
            else -> legacyAvatarKey(value) ?: return null
        }
        return table[key]
    }

    /** `.../avatar-v3/Male/Male-4/...` ← `avatar_male_4` */
    private fun legacyAvatarKey(value: String): String? {
        val match = legacyAvatarPattern.find(value) ?: return null
        val kind = if (match.groupValues[1] == "Male") "male" else "female"
        return "avatar_" + kind + "_" + match.groupValues[3].lowercase()
    }

    fun token(name: String): String = PREFIX + name
}

/**
 * يرسم الصورة المحزومة إن كان المعرّف محزوماً، وإلا يجلب الرابط كما كان.
 * مسار الجلب يبقى للملفات التي أُنشئت قبل الحزم ولأي رابط خارجي آخر.
 */
@Composable
fun BundledImage(
    value: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val id = BundledImages.drawableOf(value)
    if (id != null) {
        Image(
            painter = painterResource(id),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else if (!value.isNullOrBlank()) {
        AsyncImage(
            model = value,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}
