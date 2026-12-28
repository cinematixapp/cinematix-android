package com.cinematixapp.app.data

/**
 * ملف مشاهدة واحد داخل حساب واحد: الحساب هو الأب، والملف هو الذي يحمل الاسم
 * والصورة والجنس ومن هو طفل.
 *
 * تنبيه صريح: هذا لا علاقة له بجدول `profiles` في Supabase. ذاك مفتاحه uid
 * الحساب ويحمل رمز FCM وحده (انظر syncFcmToken في ContentRepository). الملفات
 * هنا تُكتب في `users_data/{uid}/profiles/{id}` في Firestore.
 */
data class ViewingProfile(
    val id: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val gender: String = "",
    val birthYear: String = "",
    val birthMonth: String = "",
    val isKids: Boolean = false,
    /**
     * تفضيلات خطوات الإعداد الأول: تُحفظ في وثيقة الملف كما يُحفظ `gender`،
     * فتبقى مع الحساب على أي جهاز ولا تضيع بإعادة التثبيت.
     */
    val ageRange: String = "",
    val seriesGenres: List<String> = emptyList(),
    val filmGenres: List<String> = emptyList(),
    /**
     * الأعمال التي اختارها في الخطوة الرابعة (ملصقات الأفلام والبرامج).
     * تُحفظ بمعرّفات الأعمال لا بأسماء الفئات، فتبقى صالحة لو تغيّر ترتيب
     * الكتالوج أو أسماؤه.
     */
    val favouriteWorks: List<String> = emptyList(),
    val createdAt: Long = 0L
) {
    companion object {
        /**
         * حد الاسم في قواعد Firestore المنشورة (name.size() <= 30). العدّ في
         * Kotlin بوحدات UTF-16 وفي القواعد بعدد الحروف، فطول Kotlin أكبر أو
         * يساوي دائماً: التحقق هنا لا يمرّر اسماً ترفضه القاعدة.
         */
        const val MAX_NAME = 30

        /**
         * بادئة معرّف ملف قرأناه من مخزن الموقع ولم نستوعبه في مخزن التطبيق.
         * الملف يُعرض ويُختار، لكن لا يُعاد تسميته ولا يُحذف من هنا: أصله في
         * مكان آخر، والتغيير المحلي وحده يعود كما كان مع أول تحديث.
         */
        const val SITE_PREFIX = "web_"
    }

    val isSiteProfile: Boolean get() = id.startsWith(SITE_PREFIX)
}
