package com.cinematixapp.app.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.cinematixapp.app.R

/**
 * تسميات التصنيفات: الخادم يكتبها بالعربية دائماً، والتطبيق يعرضها بلغة التطبيق.
 *
 * القيمة المخزّنة تبقى عربية: كل مقارنة وفلترة وطلب يقرأ العربية كما هي، وهذا الملف
 * يعمل عند الرسم فقط. عربي: الكلمة كما جاءت من الخادم، بلا أي تغيير. إنجليزي: التسمية
 * الإنجليزية إن كانت للكلمة تسمية، وإلا الكلمة العربية نفسها (لا تُحذف ولا تختفي).
 *
 * المفاتيح تبدأ من genre_catf_* الموجودة لأشرطة البداية حيث تطابق المفردات، والباقي
 * cat_word_* جديد. القائمة من مفردات الكتالوج الحقيقي (الأنواع والتصنيفات الظاهرة بعد
 * استثناء أسماء المنصات والتصنيفات المخفية)، لا من قائمة مخترعة.
 */
object CategoryLabels {

    private val RES: Map<String, Int> = mapOf(
        // مفردات لها مفتاح من أشرطة البداية
        "دراما" to R.string.genre_catf_drama,
        "كوميديا" to R.string.genre_catf_comedy,
        "عائلي" to R.string.genre_catf_family,
        "مغامرة" to R.string.genre_catf_adventure,
        "جريمة" to R.string.genre_catf_crime,
        "حركة" to R.string.genre_catf_action,
        "رسوم متحركة" to R.string.genre_catf_cartoon,
        "إثارة" to R.string.genre_catf_thriller,
        "خيال علمي" to R.string.genre_catf_scifi,
        "رومنسية" to R.string.genre_catf_romance,
        "غموض" to R.string.genre_catf_mystery,
        "فانتازيا" to R.string.genre_catf_fantasy,
        // مفردات كانت بلا تسمية إنجليزية
        "أطفال" to R.string.cat_word_kids,
        "أكشن" to R.string.cat_word_action,
        "أوبرا صابونية" to R.string.cat_word_soap,
        "اجتماعي" to R.string.cat_word_social,
        "تاريخ" to R.string.cat_word_history,
        "تاريخي" to R.string.cat_word_historical,
        "تشويق" to R.string.cat_word_suspense,
        "حرب" to R.string.cat_word_war,
        "حرب وسياسة" to R.string.cat_word_war_politics,
        "حربي" to R.string.cat_word_war_adjective,
        "حركة ومغامرة" to R.string.cat_word_action_adventure,
        "خيال علمي وفانتازيا" to R.string.cat_word_scifi_fantasy,
        "رعب" to R.string.cat_word_horror,
        "رومانسي" to R.string.cat_word_romantic,
        "غربي" to R.string.cat_word_western,
        "فيلم تلفازي" to R.string.cat_word_tv_movie,
        "مصري" to R.string.cat_word_egyptian,
        "موسيقى" to R.string.cat_word_music,
        "موسيقي" to R.string.cat_word_musical,
        "ويسترن" to R.string.cat_word_western_alt,
        // الإملاء بلا همزة: الكتالوج الحالي يكتبها بالهمزة، ومن يكتبها بغيرها لا يخرج بالعربية
        "اكشن" to R.string.cat_word_action,
        // أسماء التصنيفات الستة في شاشة الحساب (اختيار التصنيفات المفضّلة)
        "مسلسلات تركية" to R.string.genre_cat_series_turkish,
        "مسلسلات مصرية" to R.string.genre_cat_series_egyptian,
        "مسلسلات أجنبية" to R.string.genre_cat_series_foreign,
        "مسلسلات خليجية" to R.string.genre_cat_series_gulf,
        "أفلام عربية" to R.string.genre_catf_arabic,
        "أفلام أجنبية" to R.string.genre_catf_foreign
    )

    /** فواصل تُحفظ كما هي عندما تصل التصنيفات نصاً واحداً مجموعاً من الخادم. */
    // | • , · / والفاصلة العربية ، والشرطة الطويلة — والمتوسطة – : نص مجموع من الخادم
    // قد يستعمل أيها، وما لا يعرفه هذا التعبير يبقى كما هو فلا تُترجم كلماته.
    private val SEPARATORS = Regex("([|•,·/،—–])")

    private fun english(context: Context): Boolean =
        AppLanguage.effective(context) == AppLanguage.ENGLISH

    fun resourceId(stored: String): Int? = RES[stored.trim()]

    /** الكلمة الواحدة: عربي كما هي، إنجليزي التسمية أو الكلمة العربية. */
    fun label(context: Context, stored: String): String {
        if (!english(context)) return stored
        val id = RES[stored.trim()] ?: return stored
        return context.getString(id)
    }

    fun labels(context: Context, stored: List<String>): List<String> =
        if (!english(context)) stored else stored.map { label(context, it) }

    /** نص مجموع من الخادم ("أكشن | دراما"): كل كلمة تُترجم، والفاصل والمسافات تبقى. */
    fun labelJoined(context: Context, stored: String): String {
        if (!english(context)) return stored
        return stored.split(SEPARATORS).joinToString("") { part ->
            val core = part.trim()
            val id = RES[core]
            if (id == null) part else {
                val lead = part.takeWhile { it.isWhitespace() }
                val trail = part.takeLastWhile { it.isWhitespace() }
                lead + context.getString(id) + trail
            }
        }
    }
}

@Composable
fun categoryLabel(stored: String): String {
    val context = LocalContext.current
    return remember(stored, context) { CategoryLabels.label(context, stored) }
}

@Composable
fun categoryLabels(stored: List<String>): List<String> {
    val context = LocalContext.current
    return remember(stored, context) { CategoryLabels.labels(context, stored) }
}

@Composable
fun categoryLabelJoined(stored: String): String {
    val context = LocalContext.current
    return remember(stored, context) { CategoryLabels.labelJoined(context, stored) }
}
