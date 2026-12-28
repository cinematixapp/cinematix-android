package com.cinematixapp.app.data.remote

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * البوابة: المدخل الوحيد للكتابة التي تحمل هوية حساب.
 *
 * القاعدة التي بُنيت عليها: التطبيق لا يرسل uid ولا بريداً ولا اسماً. يرسل رمز
 * جلسته، والباقي يُقرأ من الرمز على الخادم. هذا ما يمنع أن يكتب أحد باسم غيره،
 * ويمنع أن يصبح معرّف الحساب شيئاً يستطيع العميل اختياره.
 *
 * الرمز: رمز جلسة Supabase إن وُجدت، وإلا رمز Firebase. البوابة تقبل النوعين
 * خلال الانتقال، فمن ما زال على جلسة Firebase يعمل كما هو حتى يسجّل الدخول مرة
 * أخرى بـ Supabase.
 *
 * كل عملية هنا اسمها وpayload محددان في عقد البوابة؛ لا يُبنى الجسم يدوياً في
 * الشاشات، حتى لا يختلف نداء عن آخر في الحقول التي يرسلها.
 */
object GatewayClient {

    private const val BASE_URL = "https://cinematixnow.vercel.app/api/admin"
    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient()

    /** رمز الجلسة: Supabase أولاً، ثم Firebase. null يعني لا جلسة أصلاً. */
    suspend fun sessionToken(): String? {
        SupabaseClient.accessTokenOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
        return try {
            FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
        } catch (e: Exception) {
            null
        }
    }

    suspend fun hasSession(): Boolean = sessionToken() != null

    /**
     * نداء واحد إلى البوابة. يرمي استثناءً بالكود والنص عند الرفض، فلا تُقرأ
     * نتيجة فاشلة كأنها نجاح.
     */
    suspend fun call(op: String, payload: Map<String, Any?> = emptyMap()): JSONObject =
        withContext(Dispatchers.IO) {
            val token = sessionToken() ?: throw IllegalStateException("no-session")
            val body = JSONObject().apply {
                put("op", op)
                for ((key, value) in payload) {
                    if (value != null) put(key, value)
                }
            }
            val request = Request.Builder()
                .url(BASE_URL)
                .addHeader("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(mediaType))
                .build()
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("gateway $op: HTTP ${response.code} ${text.take(300)}")
                }
                if (text.isBlank()) JSONObject() else JSONObject(text)
            }
        }

    // ------------------------------------------------------------------
    // الملفات: ثلاث عمليات، وكلها تُرجع ما يقرأه مخزن الملفات على الجهاز
    // ------------------------------------------------------------------

    /** ملفات الحساب كما يراها الخادم. بلا payload: الهوية من الرمز. */
    suspend fun listProfiles(): List<JSONObject> {
        val out = call("list_profiles")
        val rows = out.optJSONArray("profiles") ?: out.optJSONArray("rows") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    }

    suspend fun saveProfile(
        profileId: String?,
        name: String,
        avatarUrl: String? = null,
        isKid: Boolean? = null
    ): JSONObject = call(
        "save_profile",
        buildMap {
            if (!profileId.isNullOrBlank()) put("profileId", profileId)
            put("name", name)
            if (!avatarUrl.isNullOrBlank()) put("avatarUrl", avatarUrl)
            if (isKid != null) put("isKid", isKid)
        }
    )

    suspend fun deleteProfile(id: String) = call("delete_profile", mapOf("id" to id))

    // ------------------------------------------------------------------
    // التعليقات والطلبات والبلاغات
    // ------------------------------------------------------------------

    suspend fun addComment(
        contentId: String,
        text: String,
        profileId: String,
        contentTitle: String,
        parentId: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) = call(
        "add_comment",
        buildMap {
            put("contentId", contentId)
            put("text", text)
            put("profileId", profileId)
            put("contentTitle", contentTitle)
            if (!parentId.isNullOrBlank()) put("parentId", parentId)
            if (seasonNumber != null) put("seasonNumber", seasonNumber)
            if (episodeNumber != null) put("episodeNumber", episodeNumber)
        }
    )

    suspend fun addRequest(
        title: String,
        profileId: String,
        contentId: String? = null,
        note: String? = null
    ) = call(
        "add_request",
        buildMap {
            put("title", title)
            put("profileId", profileId)
            if (!contentId.isNullOrBlank()) put("contentId", contentId)
            if (!note.isNullOrBlank()) put("note", note)
        }
    )

    /**
     * بلاغ رابط لا يعمل. لا يُرسل userId ولا anonymous: البوابة تقرأ الهوية من
     * الرمز إن وُجد، وتترك البلاغ مجهولاً إن لم يوجد.
     */
    suspend fun addReport(
        contentId: String,
        contentTitle: String,
        contentType: String,
        reportType: String,
        description: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) = call(
        "add_report",
        buildMap {
            put("contentId", contentId)
            put("contentTitle", contentTitle)
            put("contentType", contentType)
            put("reportType", reportType)
            put("description", description)
            if (seasonNumber != null) put("seasonNumber", seasonNumber)
            if (episodeNumber != null) put("episodeNumber", episodeNumber)
        }
    )
}
