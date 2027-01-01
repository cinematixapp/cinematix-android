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
                    // التصنيفات الخام، لا المعروضة: displayCategories تحذف
                    // تصنيفات من الواجهة (نتفليكس، أنيميشن…) وكانت هي نفسها
                    // المستخدمة في المطابقة، فكل فيلم تصنيفاته كلها محذوفة من
                    // العرض لم يطابق شيئاً أبداً — لذلك كانت «ذات صلة» فارغة
                    // في الأفلام دائماً
                    (item.categories + item.genres).any { SearchUtils.normalize(it) in wanted }
            }
            // كم تصنيفاً يشترك فعلاً: الأقرب أولاً، فيبقى الأقرب داخل الحد
            .map { item ->
                val overlap = (item.categories + item.genres)
                    .map { SearchUtils.normalize(it) }
                    .filter { it in wanted }
                    .distinct()
                    .size
                item to overlap
            }
            // الترتيب جزء من الجواب: الأكثر اشتراكاً أولاً، والمعرّف يفصل بين
            // المتساويين. نفس العمل بنفس الكتالوج يعطي نفس القائمة بنفس الترتيب
            // مهما كان ترتيب ما وصل من الكتالوج
            .sortedWith(compareByDescending<Pair<Content, Int>> { it.second }.thenBy { it.first.safeId })
            .take(limit)
            .map { it.first }
            .toList()
    }
}
