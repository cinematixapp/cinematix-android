package com.cinematixapp.app.ui.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ResolvedCarousel

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * دالة امتداد (Extension Function) لتسهيل عرض الأقسام الديناميكية في جميع الصفحات.
 * تدعم التحميل (Shimmers) وحقن الأقسام الخاصة (Injections) مثل Top 10.
 */
fun LazyListScope.standardDynamicSections(
    dynamicSections: List<ResolvedCarousel>,
    isDynamicLoading: Boolean,
    onItemClick: (String, String) -> Unit,
    onViewAllClick: (title: String, type: String?, category: String?, kids: Boolean, ramadan: Boolean, showBadge: Boolean, items: List<Content>, sourceType: String?, contentType: String?, selectedContentIds: List<String>) -> Unit,
    defaultType: String = "all",
    onSectionInjected: @Composable (ResolvedCarousel, Int) -> Unit = { _, _ -> }
) {
    if (isDynamicLoading) {
        if (dynamicSections.isEmpty()) {
            items(3) { StandardShimmerCarousel(title = null) }
        } else {
            // Show shimmers with actual titles while waiting for Hero
            itemsIndexed(dynamicSections) { _, section ->
                StandardShimmerCarousel(title = section.titleRes?.let { stringResource(it) } ?: section.title)
            }
        }
    } else {
        itemsIndexed(
            items = dynamicSections,
            key = { _, section -> section.id }
        ) { index, section ->
            // صف بلا عناصر بعد اكتمال البناء لا يُرسم كرف فارغ. مكانه محفوظ
            // في القائمة، فحين تصل عناصره يظهر بين جاريه لا في مكان آخر
            if (section.items.isEmpty()) return@itemsIndexed
            // العنوان يُحلّ هنا: اللامدا أدناه ليست composable فلا تقرأ الموارد
            val sectionTitle = section.titleRes?.let { stringResource(it) } ?: section.title
            DynamicSection(
                section = section,
                onItemClick = onItemClick,
                onViewAllClick = { itemsFromCarousel ->
                    onViewAllClick(
                        sectionTitle,
                        section.filterType ?: defaultType,
                        section.filterCategory ?: "none",
                        section.isKids,
                        section.isRamadan,
                        section.isLatest,
                        itemsFromCarousel,
                        section.sourceType,
                        section.contentType ?: "automatic",
                        section.selectedContentIds
                    )
                }
            )

            // تنفيذ الحقن الخاص بالصفحة (مثل Top 10 بعد أول قسم)
            onSectionInjected(section, index)
        }
    }
}

/**
 * خاصية امتداد لتحديد ما إذا كان القسم يعتبر من "الأحدث" لإظهار شارة الحلقات.
 */
val ResolvedCarousel.isLatest: Boolean
    get() = title.contains("أحدث") || 
            id.contains("latest") || 
            id.contains("recent")
