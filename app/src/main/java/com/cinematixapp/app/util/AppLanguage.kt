package com.cinematixapp.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * لغة التطبيق: اختيار المستخدم أولاً، وإلا العربية دائماً. لغة الجهاز لا تُقرأ.
 *
 * الاختيار محفوظ في SharedPreferences بلا مكتبة جديدة، ويُطبَّق بطريقتين:
 * على أندرويد 13 وما بعده عبر LocaleManager (لغة للتطبيق وحده)، وتحته عبر
 * تبديل إعدادات السياق في attachBaseContext ثم إعادة إنشاء النشاط.
 */
object AppLanguage {

    const val ARABIC = "ar"
    const val ENGLISH = "en"

    private const val PREFS = "app_language"
    private const val KEY = "tag"

    /** ما اختاره المستخدم، أو null إن لم يختر بعد. */
    fun chosen(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)

    /**
     * اللغة الفعّالة: اختياره، وإلا العربية. لغة الجهاز لا تقرّر شيئاً: تطبيق عربي
     * على جهاز إنجليزي يفتح بالعربية، والمفتاح في الإعدادات هو الشيء الوحيد الذي يغيّرها.
     */
    fun effective(context: Context): String {
        chosen(context)?.let { return it }
        return ARABIC
    }

    /** يحفظ الاختيار ويطبّقه فوراً. */
    fun set(context: Context, tag: String) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, tag).apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = context.getSystemService(LocaleManager::class.java)
            manager?.applicationLocales = LocaleList.forLanguageTags(tag)
        }

        // اللغة تُطبَّق على العملية في اللحظة نفسها: set يعمل على الخيط الرئيسي،
        // فمن يقرأ Locale.getDefault() بعد التبديل (شاشة الإشعارات) يرى الجديدة
        applyDefaultLocale(context)
    }

    /**
     * يضبط لغة العملية مرة واحدة، على الخيط الرئيسي عند الإقلاع.
     *
     * كان wrap يفعلها، فصار كل نداء من كوروتين يكتب لغة العملية من خيط خلفي.
     * wrap الآن يبني سياقاً فقط، ولا يمسّ حالة العملية.
     */
    fun applyDefaultLocale(context: Context) {
        Locale.setDefault(Locale.forLanguageTag(effective(context)))
    }

    /** يلفّ سياق النشاط بلغة التطبيق، ليقرأها كل مورد قبل أول رسم. */
    fun wrap(base: Context): Context {
        val locale = Locale.forLanguageTag(effective(base))
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /** الاسم المعروض للغة الحالية. */
    fun label(context: Context): String =
        if (effective(context) == ENGLISH) "English" else "العربية"
}
