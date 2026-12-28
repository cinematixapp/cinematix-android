package com.cinematixapp.app.data

import com.cinematixapp.app.data.remote.GatewayClient
import org.json.JSONObject
import java.time.Instant

/**
 * تنفيذ [ProfilesDataSource] على البوابة، وجدولها `viewing_profiles` في Supabase.
 *
 * سبب الوجود: مخزن الملفات كان Firestore، وقراءته تُرفض الآن (الحصة، ثم إغلاق
 * مسار Firestore). فصار مصدر الملفات هو الجدول الذي يكتب فيه الموقع، والقراءة
 * والكتابة تمرّان بالبوابة التي تقرأ الحساب من الرمز — لا يرسل التطبيق uid.
 *
 * حدود هذه النسخة، مذكورة صراحة لأنها نقص لا اختيار:
 * - الخادم يقبل الاسم والصورة وكون الملف للأطفال وشريط العمر. الجنس وسنة
 *   الميلاد والتفضيلات الأربعة لا يقبلها `save_profile` بعد، فتبقى على الجهاز
 *   ويرفعها [ProfileRepository] فوق ما يعيده الخادم بدل أن تضيع.
 * - لا يوجد مخزن موقع منفصل بعد: الموقع والتطبيق يقرآن الجدول نفسه، فقائمة
 *   ملفات الموقع فارغة هنا عن قصد، وإلا ظهر كل ملف مرتين.
 */
class GatewayProfilesDataSource : ProfilesDataSource {

    override suspend fun listProfiles(uid: String): Result<List<ViewingProfile>> = try {
        Result.success(GatewayClient.listProfiles().mapNotNull { toProfile(it) })
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * لا شيء: الموقع والتطبيق على الجدول نفسه الآن، فقراءة ثانية كانت ستضاعف
     * كل ملف في المنتقي.
     */
    override suspend fun listSiteProfiles(uid: String): Result<List<ViewingProfile>> =
        Result.success(emptyList())

    override suspend fun createProfile(uid: String, profile: ViewingProfile): Result<ViewingProfile> = try {
        val out = GatewayClient.saveProfile(
            profileId = null,
            name = profile.name,
            avatarUrl = profile.avatarUrl,
            isKid = profile.isKids,
            ageBand = profile.ageRange.ifBlank { null },
            seriesGenres = profile.seriesGenres,
            filmGenres = profile.filmGenres,
            favouriteWorks = profile.favouriteWorks,
            ageRange = profile.ageRange.ifBlank { null }
        )
        val row = out.optJSONObject("profile")
        Result.success(row?.let { toProfile(it) } ?: profile)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun updateProfile(uid: String, profile: ViewingProfile): Result<Unit> = try {
        GatewayClient.saveProfile(
            profileId = profile.id,
            name = profile.name,
            avatarUrl = profile.avatarUrl,
            isKid = profile.isKids,
            ageBand = profile.ageRange.ifBlank { null },
            seriesGenres = profile.seriesGenres,
            filmGenres = profile.filmGenres,
            favouriteWorks = profile.favouriteWorks,
            ageRange = profile.ageRange.ifBlank { null }
        )
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteProfile(uid: String, profileId: String): Result<Unit> = try {
        GatewayClient.deleteProfile(profileId)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * صف الخادم إلى نموذج التطبيق. الحقول التي لا يعيدها الخادم تبقى فارغة هنا
     * ويُعاد ملؤها من النسخة المحلية في [ProfileRepository.refresh].
     */
    private fun toProfile(row: JSONObject): ViewingProfile? {
        val id = row.optString("id")
        if (id.isBlank()) return null
        return ViewingProfile(
            id = id,
            name = row.optString("name"),
            avatarUrl = row.optString("avatar_url"),
            isKids = row.optBoolean("is_kid", false),
            ageRange = row.optString("age_range"),
            seriesGenres = stringList(row.optJSONArray("series_genres")),
            filmGenres = stringList(row.optJSONArray("film_genres")),
            favouriteWorks = stringList(row.optJSONArray("favourite_works")),
            createdAt = epochMillis(row.optString("created_at"))
        )
    }

    private fun stringList(array: org.json.JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { array.optString(it).takeIf { s -> s.isNotBlank() } }
    }

    /** `created_at` يصل نصاً بصيغة ISO-8601، و`0` تعني «غير معروف» لا «1970». */
    private fun epochMillis(iso: String): Long = try {
        if (iso.isBlank()) 0L else Instant.parse(iso).toEpochMilli()
    } catch (e: Exception) {
        0L
    }
}
