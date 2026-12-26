package com.cinematixapp.app.data

/**
 * نقطة الربط الوحيدة بين الواجهة والتنفيذ.
 *
 * لتبديل قاعدة البيانات لاحقاً: اكتب تنفيذ ContentDataSource جديداً (مثلاً
 * SupabaseContentDataSource أو ApiContentDataSource) واستبدل السطر داخل default()
 * فقط. لا شيء في الشاشات أو الـ ViewModels يحتاج تعديلاً.
 */
object DataSource {

    @Volatile
    private var current: ContentDataSource? = null

    fun get(): ContentDataSource = current ?: synchronized(this) {
        current ?: default().also { current = it }
    }

    /** يُستخدم في الاختبارات أو لتبديل التنفيذ أثناء التشغيل. */
    fun set(dataSource: ContentDataSource) {
        current = dataSource
    }

    fun reset() {
        current = null
    }

    private fun default(): ContentDataSource =
        FirestoreContentDataSource(ContentRepository.getInstance()).also {
            Diagnostics.source = "FirestoreContentDataSource + Supabase catalogue"
            Diagnostics.note("source", "bound FirestoreContentDataSource; catalogue: Supabase -> Firestore payload -> content listener")
        }
}
