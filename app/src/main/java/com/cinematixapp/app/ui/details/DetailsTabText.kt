package com.cinematixapp.app.ui.details

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R

/**
 * نص التبويب المعروض على الشاشة.
 *
 * الهوية تبقى النص العربي الذي تحمله الحالة وتقارنه الشاشات، والعرض وحده يتبع
 * اللغة: بالعربية يخرج كما هو، وبالإنجليزية يخرج من الموارد. هكذا لا ينكسر
 * الاختيار عند الترجمة، لأن ما يُقارن ليس ما يُقرأ.
 *
 * تبويب الحلقات يحمل عدده داخل النص («الحلقات (50)»)، فيُفصل العدد ويُعاد كما
 * هو بعد الكلمة المترجمة.
 */
@Composable
fun detailsTabText(label: String): String {
    val suffix = label.substringAfter(" (", "").let { if (it.isEmpty()) "" else " ($it" }
    val res = when {
        label.startsWith("الحلقات") -> R.string.details_tab_episodes
        label.startsWith("المشاهدة") -> R.string.details_tab_watch
        label.startsWith("إعلانات ترويجية") -> R.string.details_tab_trailers
        label.startsWith("التفاصيل") -> R.string.details_tab_details
        label.startsWith("المزيد من المعلومات") -> R.string.details_tab_more
        label.startsWith("أعمال مشابهة") -> R.string.details_tab_similar
        label.startsWith("ذات صلة") -> R.string.details_tab_related
        else -> 0
    }
    return if (res == 0) label else stringResource(res) + suffix
}
