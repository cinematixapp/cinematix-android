package com.cinematixapp.app.data.remote

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * مسار التشغيل نفسه الذي يمشي عليه الموقع.
 *
 * لماذا: التطبيق كان يقرأ `server.url` من بيانات العمل ويشغّله كما هو، فيرى نفس
 * الروابط الميتة التي يراها الموقع ولا يرى أي منطق من منطق النقطة. الآن يُسأل
 * `/api/play` عن قائمة السيرفرات لمعرّف العمل، ويُشغَّل
 * `/api/play?content=…&sid=…` الذي يعيد التوجيه إلى الملف. الفائدة: إصلاح رابط
 * على السيرفر يصل إلى التطبيق بلا نسخة جديدة.
 *
 * القاعدة: القرار يُتخذ مرة واحدة قبل بناء المشغل. مهلة قصيرة، وقائمة فارغة
 * تُعامل كفشل، وأي فشل يعيد الرابط القديم `server.url` — لا شاشة فارغة.
 */
object PlayEndpoint {

    private const val SITE = "https://cinematixnow.vercel.app"

    // مهلة قصيرة: الرابط القديم موجود ويعمل، فلا معنى لانتظار طويل قبل الرجوع إليه
    private const val LIST_TIMEOUT_MS = 2_500L

    private const val TAG = "PlayEndpoint"

    /** سيرفر كما تعيده النقطة: `sid` هو ما يُشغَّل به، و`embed` يعني إطار ويب لا ملف. */
    data class Entry(
        val sid: String,
        val name: String,
        val embed: Boolean,
        val available: Boolean,
        val isActive: Boolean,
        val hls: Boolean
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(LIST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(LIST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(LIST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    /** رابط التشغيل لسيرفر واحد: يعيد التوجيه إلى الملف، والمشغل يتبعه. */
    fun playUrl(contentId: String, sid: String, season: Int?, episode: Int?): String {
        val builder = StringBuilder(SITE)
            .append("/api/play?content=").append(Uri.encode(contentId))
            .append("&sid=").append(Uri.encode(sid))
        if (season != null && season > 0) builder.append("&season=").append(season)
        if (episode != null && episode > 0) builder.append("&ep=").append(episode)
        // جلسة الجهاز: الخادم يرفض التشغيل على جلسة أُنهيت. تُرسل حين تُعرف،
        // وغيابها لا يمنع شيئاً — بناء قديم لا يعرف الجلسات يعمل كما هو
        // فقط حين توجد جلسة: معرّف يُنشأ عند القراءة كان يُرسل قبل الدخول
        // أصلاً، والخادم لا يعرف صفاً له — والسماح هو الصواب، لكن إرسال
        // معرّف لا وجود له في كل تشغيل أول ليس نظافة
        appContext?.takeIf { GatewayClient.hasSession() }?.let { ctx ->
            runCatching { com.cinematixapp.app.data.SessionRegistry.sessionId(ctx) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { builder.append("&session=").append(Uri.encode(it)) }
        }
        return builder.toString()
    }

    /** سياق التطبيق لقراءة معرّف الجلسة؛ يُضبط مرة عند الإقلاع. */
    @Volatile
    private var appContext: android.content.Context? = null

    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
    }

    /**
     * قائمة السيرفرات. `null` تعني فشلاً — شبكة أو مهلة أو جسم غير مفهوم أو
     * قائمة فارغة — وكلها تُعامل معاملة واحدة عند المستدعي: الرجوع للرابط القديم.
     */
    suspend fun list(contentId: String, season: Int?, episode: Int?): List<Entry>? =
        withContext(Dispatchers.IO) {
            if (contentId.isBlank()) return@withContext null
            val builder = StringBuilder(SITE)
                .append("/api/play?content=").append(Uri.encode(contentId))
            if (season != null && season > 0) builder.append("&season=").append(season)
            if (episode != null && episode > 0) builder.append("&ep=").append(episode)
            try {
                val request = Request.Builder()
                    .url(builder.toString())
                    .header("Accept", "application/json")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "list http=${response.code}")
                        return@use null
                    }
                    val body = response.body?.string().orEmpty()
                    val servers = JSONObject(body).optJSONArray("servers") ?: JSONArray()
                    val entries = ArrayList<Entry>(servers.length())
                    for (i in 0 until servers.length()) {
                        val item = servers.optJSONObject(i) ?: continue
                        val sid = item.optString("sid")
                        if (sid.isBlank()) continue
                        entries.add(
                            Entry(
                                sid = sid,
                                name = item.optString("name"),
                                embed = item.optBoolean("embed", false),
                                available = item.optBoolean("available", true),
                                isActive = item.optBoolean("isActive", true),
                                hls = item.optBoolean("hls", false)
                            )
                        )
                    }
                    if (entries.isEmpty()) null else entries
                }
            } catch (e: Exception) {
                Log.w(TAG, "list failed: ${e.javaClass.simpleName}: ${e.message}")
                null
            }
        }

    /**
     * الرابط الذي يُسلَّم للمشغل: من النقطة إن أمكن، وإلا الرابط القديم كما هو.
     * الاختيار بالسيرفر الذي اختاره المستخدم (بالاسم)، فإن لم يوجد فالمرشح الأول
     * الصالح للتشغيل. سيرفر `embed` لا يُسلَّم لمشغل فيديو أبداً.
     */
    suspend fun resolve(
        contentId: String,
        serverName: String?,
        fallbackUrl: String,
        season: Int?,
        episode: Int?
    ): String {
        if (contentId.isBlank()) return fallbackUrl
        val entries = list(contentId, season, episode) ?: return fallbackUrl
        val playable = entries.filter { !it.embed && it.available && it.isActive }
        if (playable.isEmpty()) {
            Log.i(TAG, "no playable server in list; keeping the stored url")
            return fallbackUrl
        }
        val wanted = serverName?.trim().orEmpty()
        val chosen = if (wanted.isNotEmpty()) {
            playable.firstOrNull { it.name.trim().equals(wanted, ignoreCase = true) }
                ?: playable.firstOrNull { it.name.contains(wanted, ignoreCase = true) || wanted.contains(it.name, ignoreCase = true) }
                ?: playable.first()
        } else {
            playable.first()
        }
        return playUrl(contentId, chosen.sid, season, episode)
    }
}
