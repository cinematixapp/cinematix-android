package com.cinematixapp.app.data

/**
 * قراءة وكتابة ملفات المشاهدة، خلف واجهة واحدة بأنواع محايدة: لا Firestore ولا
 * أي اسم جدول يتسرّب إلى الواجهة. تبديل قاعدة البيانات يعني ملفاً واحداً وربطاً
 * واحداً، كما في بقية طبقة البيانات.
 */
interface ProfilesDataSource {

    suspend fun listProfiles(uid: String): Result<List<ViewingProfile>>

    /**
     * ملفات الموقع لنفس الحساب. الموقع يكتبها في مخزن آخر (مصفوفة داخل وثيقة
     * المستخدم)، فهذه قراءة مستقلة تعيد شكلاً محايداً كبقية الواجهة.
     */
    suspend fun listSiteProfiles(uid: String): Result<List<ViewingProfile>>

    suspend fun createProfile(uid: String, profile: ViewingProfile): Result<ViewingProfile>

    suspend fun updateProfile(uid: String, profile: ViewingProfile): Result<Unit>

    suspend fun deleteProfile(uid: String, profileId: String): Result<Unit>
}
