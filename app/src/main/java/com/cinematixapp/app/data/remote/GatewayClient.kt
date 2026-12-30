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
 * رفض من البوابة، بكوده وحالته.
 *
 * الكود هو ما تقرأه الشاشة: `invalid_email` أو `weak_password` أو
 * `already_registered` تُعرض كما هي، ولا تُترجم إلى «كلمة المرور غير صحيحة».
 * الحالة (403 مثلاً) ليست دليلاً على باسورد غلط، ولا يُبنى عليها شيء.
 */
class GatewayException(
    val op: String,
    val status: Int,
    val code: String,
    val serverMessage: String
) : Exception("gateway $op: HTTP $status $code $serverMessage")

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
 * عمليتان تعملان بلا رمز، لأن صاحبهما لم يدخل بعد: إنشاء حساب، وبلاغ عن رابط
 * لا يعمل. وما عداهما لا يُرسل بلا رمز.
 */
object GatewayClient {
    /**
     * الطلبات التي تُرسل قبل وجود حساب: لا رمز لها ولا صاحب سابق، فلا يغلقها
     * حاجز الخروج. إنشاء الحساب هو الوحيد اليوم.
     */
    private val PRE_AUTH_OPS = setOf("create_account")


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
     * نداء واحد إلى البوابة. يرمي [GatewayException] بالكود والحالة عند الرفض،
     * فلا تُقرأ نتيجة فاشلة كأنها نجاح.
     */
    suspend fun call(op: String, payload: Map<String, Any?> = emptyMap()): JSONObject {
        val token = sessionToken() ?: throw GatewayException(op, 0, "no-session", "لا توجد جلسة")
        return execute(op, payload, token)
    }

    /** نداء بلا رمز، للعمليتين اللتين تسبقان الدخول: create_account و add_report. */
    suspend fun callAnon(op: String, payload: Map<String, Any?> = emptyMap()): JSONObject =
        execute(op, payload, null)

    private suspend fun execute(
        op: String,
        payload: Map<String, Any?>,
        token: String?
    ): JSONObject = withContext(Dispatchers.IO) {
        // كل نداء إلى البوابة يمرّ من هنا. جهاز أُغلق عليه الحساب وجلسته نجت
        // كان يرسل رمزها ويكتب باسم صاحبها السابق؛ يُرفض هنا بدل ذلك.
        //
        // إلا إنشاء الحساب: ذلك الطلب لا يحمل رمزاً ولا صاحباً سابقاً، وهو أول
        // خطوة لمن خرج للتوّ. إغلاقه جعل «إنشاء حساب» يفشل على كل جهاز خرج منه
        // أحد، وبرسالة تقول إن الاتصال هو المشكلة - وهو ما حدث الليلة.
        if (op !in PRE_AUTH_OPS && com.cinematixapp.app.data.AccountSession.isBlocked()) {
            throw GatewayException(op = op, status = 401, code = "signed_out",
                serverMessage = "the device is signed out")
        }
        val body = JSONObject().apply {
            put("op", op)
            for ((key, value) in payload) {
                if (value != null) put(key, value)
            }
        }
        val request = Request.Builder()
            .url(BASE_URL)
            .apply { if (!token.isNullOrBlank()) addHeader("Authorization", "Bearer $token") }
            .post(body.toString().toRequestBody(mediaType))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val json = try {
                    JSONObject(text)
                } catch (e: Exception) {
                    null
                }
                val error = json?.optJSONObject("error")
                throw GatewayException(
                    op = op,
                    status = response.code,
                    code = error?.optString("code").orEmpty(),
                    serverMessage = error?.optString("message").orEmpty().ifBlank { text.take(300) }
                )
            }
            if (text.isBlank()) JSONObject() else JSONObject(text)
        }
    }

    // ------------------------------------------------------------------
    // الحساب: إنشاء قبل الدخول
    // ------------------------------------------------------------------

    /**
     * إنشاء حساب. تسجيل الحسابات مغلق في Supabase، فالحساب يُنشأ هنا بمفتاح
     * الخدمة على الخادم، ثم يدخل صاحبه بنفس البريد وكلمة المرور.
     *
     * `ageBand` يصلح لأن يُبنى به الهاندل وقت الإنشاء وحده: الهاندل لا يتغيّر
     * بعدها. `displayName` يصبح اسم الحساب وأول ملف.
     */
    suspend fun createAccount(
        email: String,
        password: String,
        displayName: String? = null,
        ageBand: String? = null
    ): JSONObject = callAnon(
        "create_account",
        buildMap {
            put("email", email.trim().lowercase())
            put("password", password)
            if (!displayName.isNullOrBlank()) put("displayName", displayName)
            if (!ageBand.isNullOrBlank()) put("ageBand", ageBand)
        }
    )

    // ------------------------------------------------------------------
    // الملفات: ثلاث عمليات، وكلها تُرجع ما يقرأه مخزن الملفات على الجهاز
    // ------------------------------------------------------------------

    /** ملفات الحساب كما يراها الخادم. بلا payload: الهوية من الرمز. */
    suspend fun listProfiles(): List<JSONObject> {
        val out = call("list_profiles")
        val rows = out.optJSONArray("profiles") ?: out.optJSONArray("rows") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    }

    /**
     * إنشاء ملف أو تعديله. `profileId` فارغ يعني ملفاً جديداً.
     *
     * الخادم يقبل الاسم والصورة وكونه ملف أطفال، وشريط العمر لبناء الهاندل.
     * الجنس وسنة الميلاد والتفضيلات تُحفظ على الجهاز حتى يقبلها الخادم.
     */
    suspend fun saveProfile(
        profileId: String?,
        name: String,
        avatarUrl: String? = null,
        isKid: Boolean? = null,
        ageBand: String? = null,
        seriesGenres: List<String>? = null,
        filmGenres: List<String>? = null,
        favouriteWorks: List<String>? = null,
        ageRange: String? = null
    ): JSONObject = call(
        "save_profile",
        buildMap {
            if (!profileId.isNullOrBlank()) put("profileId", profileId)
            put("name", name)
            if (!avatarUrl.isNullOrBlank()) put("avatarUrl", avatarUrl)
            if (isKid != null) put("isKid", isKid)
            if (!ageBand.isNullOrBlank()) put("ageBand", ageBand)
            // التفضيلات الأربعة: الخادم يقبلها الآن ويحفظها على الملف. تُرسل
            // كقوائم فارغة أيضاً، لأن الإرسال الفارغ يعني «امسح الاختيار»
            // بينما عدم الإرسال يعني «لا تمسّه» — والشاشة تعرف أي الحالين
            if (seriesGenres != null) put("seriesGenres", org.json.JSONArray(seriesGenres))
            if (filmGenres != null) put("filmGenres", org.json.JSONArray(filmGenres))
            if (favouriteWorks != null) put("favouriteWorks", org.json.JSONArray(favouriteWorks))
            if (ageRange != null) put("ageRange", ageRange)
        }
    )

    suspend fun deleteProfile(id: String) = call("delete_profile", mapOf("id" to id))

    // ------------------------------------------------------------------
    // التعليقات والطلبات والبلاغات
    // ------------------------------------------------------------------

    /** حذف تعليق. الملكية في الاستعلام على الخادم: المعرّف وحده لا يكفي. */
    suspend fun deleteComment(commentId: String) = call(
        "delete_comment",
        mapOf("id" to commentId)
    )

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

    /**
     * بلاغ عن تعليق شخص آخر. يُرسل معرّف التعليق ومعرّف السبب فقط: البوابة تقرأ
     * صاحب التعليق والعمل الذي يقع تحته من الصفّ نفسه، فالعميل لا يستطيع أن
     * يبلّغ عن تعليق باسم عمل آخر ولا أن يكتب كلاماً يظهر للمشرف.
     */
    suspend fun reportComment(commentId: String, reason: String) = call(
        "report_comment",
        mapOf("commentId" to commentId, "reason" to reason)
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
     * الرمز إن وُجد، وتترك البلاغ مجهولاً إن لم يوجد. لذلك يعمل هذا النداء
     * للزائر أيضاً، وهو الشيء الوحيد الذي يُكتب بلا حساب.
     */
    suspend fun addReport(
        contentId: String,
        contentTitle: String,
        contentType: String,
        reportType: String,
        description: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        profileId: String? = null
    ): JSONObject {
        val payload = buildMap<String, Any?> {
            put("contentId", contentId)
            put("contentTitle", contentTitle)
            put("contentType", contentType)
            put("reportType", reportType)
            put("description", description)
            if (seasonNumber != null) put("seasonNumber", seasonNumber)
            if (episodeNumber != null) put("episodeNumber", episodeNumber)
            if (!profileId.isNullOrBlank()) put("profileId", profileId)
        }
        val token = sessionToken()
        return if (token == null) callAnon("add_report", payload) else execute("add_report", payload, token)
    }
}
