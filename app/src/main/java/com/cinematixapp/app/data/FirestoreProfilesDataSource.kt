package com.cinematixapp.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date

/**
 * تنفيذ [ProfilesDataSource] على Firestore، على المسار
 * `users_data/{uid}/profiles/{pid}`.
 *
 * تنبيه: هذا ليس جدول `profiles` في Supabase (ذاك رمز FCM ومفتاحه uid الحساب).
 *
 * قواعد Firestore المنشورة تشترط في **كل** إنشاء وتعديل — لا في الإنشاء وحده —
 * أن تحمل الوثيقة `name` نصاً غير فارغ حتى 30 حرفاً، و`isKids` منطقياً،
 * و`createdAt` طابعاً زمنياً. لذلك كل كتابة هنا تكتب الوثيقة كاملة بلا
 * `merge`: التعديل الجزئي يُرفض في الإنتاج، لا يُهمَل بصمت.
 */
class FirestoreProfilesDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ProfilesDataSource {

    private companion object {
        /** سقف كتابة واحدة: بعدها تُعدّ فاشلة بدل أن تعلّق الواجهة */
        const val WRITE_TIMEOUT_MS = 10_000L
    }

    private fun profilesCollection(uid: String) =
        firestore.collection("users_data").document(uid).collection("profiles")

    override suspend fun listProfiles(uid: String): Result<List<ViewingProfile>> = try {
        val snapshot = profilesCollection(uid).get().await()
        val list = snapshot.documents.map { document ->
            ViewingProfile(
                id = document.id,
                name = document.getString("name") ?: "",
                avatarUrl = document.getString("avatarUrl") ?: "",
                gender = document.getString("gender") ?: "",
                birthYear = document.getString("birthYear") ?: "",
                birthMonth = document.getString("birthMonth") ?: "",
                isKids = document.getBoolean("isKids") ?: false,
                ageRange = document.getString("ageRange") ?: "",
                // DocumentSnapshot في أندرويد لا يعرف getStringList (تلك في
                // JS وAdmin SDK)؛ تُقرأ القائمة كما تُقرأ بقية الحقول المرنة
                seriesGenres = (document.get("seriesGenres") as? List<*>)
                    ?.filterIsInstance<String>() ?: emptyList(),
                filmGenres = (document.get("filmGenres") as? List<*>)
                    ?.filterIsInstance<String>() ?: emptyList(),
                favouriteWorks = (document.get("favouriteWorks") as? List<*>)
                    ?.filterIsInstance<String>() ?: emptyList(),
                createdAt = (document.get("createdAt") as? Timestamp)?.toDate()?.time ?: 0L
            )
        }.sortedBy { it.createdAt }
        Result.success(list)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * الموقع يخزّن ملفاته في `users/{uid}` داخل حقل `profiles` كمصفوفة
     * عناصرها `{ name, avatar, isKid, watchHistory, myList }` — أي مخزن آخر
     * تماماً عن `users_data/{uid}/profiles` الذي يكتب فيه التطبيق.
     *
     * تُقرأ هنا للعرض والاستيعاب فقط، ولا يُكتب فيها شيء: كتابة التطبيق في
     * مصفوفة الموقع كانت ستغيّر شكل بيانات الموقع نفسه.
     */
    override suspend fun listSiteProfiles(uid: String): Result<List<ViewingProfile>> = try {
        val snapshot = firestore.collection("users").document(uid).get().await()
        val raw = snapshot.get("profiles") as? List<*>
        val list = raw.orEmpty().mapIndexedNotNull { index, entry ->
            val map = entry as? Map<*, *> ?: return@mapIndexedNotNull null
            val name = (map["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return@mapIndexedNotNull null
            ViewingProfile(
                id = ViewingProfile.SITE_PREFIX + index,
                name = name.take(ViewingProfile.MAX_NAME),
                avatarUrl = (map["avatar"] as? String)
                    ?: (map["avatarUrl"] as? String)
                    ?: "",
                isKids = (map["isKid"] as? Boolean) ?: (map["isKids"] as? Boolean) ?: false,
                createdAt = 0L
            )
        }
        Result.success(list)
    } catch (e: FirebaseFirestoreException) {
        // الرفض يُترجم إلى نوع محايد تعرفه الطبقة الأعلى؛ أما انقطاع الشبكة
        // فيبقى فشلاً عادياً لا يُزعج المستخدم برسالة
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            Result.failure(SiteProfilesUnavailableException())
        } else {
            Result.failure(e)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun createProfile(uid: String, profile: ViewingProfile): Result<ViewingProfile> = try {
        val reference = profilesCollection(uid).document()
        val created = profile.copy(id = reference.id)
        // await() لا ينتهي بلا شبكة، فيبقى دوّار الحفظ يدور بلا نهاية
        withTimeoutOrNull(WRITE_TIMEOUT_MS) { reference.set(toDocument(created)).await() }
            ?: throw IllegalStateException("profile write timed out")
        Result.success(created)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateProfile(uid: String, profile: ViewingProfile): Result<Unit> = try {
        if (profile.id.isEmpty()) throw IllegalArgumentException("profile-id-missing")
        val reference = profilesCollection(uid).document(profile.id)
        // كتابة كاملة بلا merge: القاعدة ترفض أي تعديل ينقصه أحد الحقول الثلاثة.
        // الشكل هنا سبعة حقول كما كان قبل التفضيلات، فلا تُسقط فئةٌ جديدة حفظ
        // الملف كله إن كانت القاعدة تضيّق الحقول المسموحة
        withTimeoutOrNull(WRITE_TIMEOUT_MS) {
            reference.set(toDocument(profile)).await()
        } ?: throw IllegalStateException("profile update timed out")
        // التفضيلات كتابة ثانية منفصلة: فشلها لا يُفشل حفظ الملف، وهي محفوظة
        // على الجهاز في كل الأحوال
        val preferences = preferencesDocument(profile)
        if (preferences.isNotEmpty()) {
            // لا تُفشل هذه الكتابة حفظ الملف أبداً. التعليق كان يقول ذلك والكود لم
            // يفعله: withTimeoutOrNull لا يمسك الاستثناء، فرفضُ مفتاح واحد — مثل
            // favouriteWorks حين تضيّق القاعدة المفاتيح المسموحة — كان يُسقط الحفظ
            // كله ويظهر سطراً أحمر على الشاشة. الفشل هنا يُبتلع ويبقى الاختيار
            // محفوظاً على الجهاز.
            try {
                withTimeoutOrNull(WRITE_TIMEOUT_MS) {
                    reference.update(preferences).await()
                }
            } catch (e: Exception) {
                // مقصود: التفضيلات ليست شرطاً لحفظ الملف
            }
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteProfile(uid: String, profileId: String): Result<Unit> = try {
        if (profileId.isEmpty()) throw IllegalArgumentException("profile-id-missing")
        withTimeoutOrNull(WRITE_TIMEOUT_MS) {
            profilesCollection(uid).document(profileId).delete().await()
        } ?: throw IllegalStateException("profile delete timed out")
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** كل كتابة تحمل الحقول السبعة كاملة، ومنها الثلاثة التي تفرضها القاعدة. */
    private fun toDocument(profile: ViewingProfile): Map<String, Any> {
        val created = if (profile.createdAt > 0L) profile.createdAt else System.currentTimeMillis()
        val document = mutableMapOf<String, Any>(
            "name" to profile.name,
            "avatarUrl" to profile.avatarUrl,
            "gender" to profile.gender,
            "birthYear" to profile.birthYear,
            "birthMonth" to profile.birthMonth,
            "isKids" to profile.isKids,
            "createdAt" to Timestamp(Date(created))
        )
        return document
    }

    /** حقول التفضيلات وحدها، تُكتب في كتابة منفصلة بعد الشكل الأساسي. */
    private fun preferencesDocument(profile: ViewingProfile): Map<String, Any> {
        val preferences = mutableMapOf<String, Any>()
        if (profile.ageRange.isNotBlank()) preferences["ageRange"] = profile.ageRange
        if (profile.seriesGenres.isNotEmpty()) preferences["seriesGenres"] = profile.seriesGenres
        if (profile.filmGenres.isNotEmpty()) preferences["filmGenres"] = profile.filmGenres
        if (profile.favouriteWorks.isNotEmpty()) preferences["favouriteWorks"] = profile.favouriteWorks
        return preferences
    }
}
