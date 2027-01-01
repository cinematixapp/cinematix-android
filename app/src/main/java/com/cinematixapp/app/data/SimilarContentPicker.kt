package com.cinematixapp.app.data

import com.cinematixapp.app.utils.SearchUtils

/**
 * اختيار «الأعمال المشابهة» من كتالوج محمَّل، بقاعدة واحدة قابلة للاختبار.
 *
 * كان الاختيار مكتوباً داخل قراءة الشبكة، فلا يمكن اختباره إلا بكتالوج كامل.
 * هنا: مدخلات صريحة (الكتالوج، العمل الحالي، التصنيفات)، ومخرج قائمة. لا
 * توقيت ولا كاش ولا حالة شاشة.
 */
object SimilarContentPicker {

    /**
     * الأعمال التي تشترك مع العمل الحالي في تصنيف أو نوع.
     *
     * التصنيفات تُطبَّع قبل المقارنة («أفلام أنيميشن» و«افلام انميشن» و«أفلام
     * أنميشن» شيء واحد)، والعمل نفسه لا يُعاد، والمخفي لا يظهر.
     */
    fun pick(
        source: List<Content>,
        currentId: String,
        categories: List<String>,
        limit: Int,
        isAdmin: Boolean,
        kidsOnly: Boolean = false
    ): List<Content> {
        if (categories.isEmpty()) return emptyList()
        val wanted = categories.map { SearchUtils.normalize(it) }.toSet()
        return source.asSequence()
            .filter { item ->
                item.safeId != currentId &&
                    item.shouldDisplay(isAdmin) &&
                    (!kidsOnly || item.isKidsSafe()) &&
                    (item.displayCategories + item.displayGenres).any { SearchUtils.normalize(it) in wanted }
            }
            .take(limit)
            .toList()
    }
}
