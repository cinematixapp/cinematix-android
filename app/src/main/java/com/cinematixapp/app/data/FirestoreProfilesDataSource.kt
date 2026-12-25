package com.cinematixapp.app.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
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
                createdAt = (document.get("createdAt") as? Timestamp)?.toDate()?.time ?: 0L
            )
        }.sortedBy { it.createdAt }
        Result.success(list)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun createProfile(uid: String, profile: ViewingProfile): Result<ViewingProfile> = try {
        val reference = profilesCollection(uid).document()
        val created = profile.copy(id = reference.id)
        reference.set(toDocument(created)).await()
        Result.success(created)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateProfile(uid: String, profile: ViewingProfile): Result<Unit> = try {
        if (profile.id.isEmpty()) throw IllegalArgumentException("profile-id-missing")
        // كتابة كاملة بلا merge: القاعدة ترفض أي تعديل ينقصه أحد الحقول الثلاثة
        profilesCollection(uid).document(profile.id).set(toDocument(profile)).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteProfile(uid: String, profileId: String): Result<Unit> = try {
        if (profileId.isEmpty()) throw IllegalArgumentException("profile-id-missing")
        profilesCollection(uid).document(profileId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** كل كتابة تحمل الحقول السبعة كاملة، ومنها الثلاثة التي تفرضها القاعدة. */
    private fun toDocument(profile: ViewingProfile): Map<String, Any> {
        val created = if (profile.createdAt > 0L) profile.createdAt else System.currentTimeMillis()
        return mapOf(
            "name" to profile.name,
            "avatarUrl" to profile.avatarUrl,
            "gender" to profile.gender,
            "birthYear" to profile.birthYear,
            "birthMonth" to profile.birthMonth,
            "isKids" to profile.isKids,
            "createdAt" to Timestamp(Date(created))
        )
    }
}
