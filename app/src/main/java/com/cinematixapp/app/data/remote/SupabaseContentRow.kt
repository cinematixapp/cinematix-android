package com.cinematixapp.app.data.remote

import android.net.Uri
import android.util.Log
import com.cinematixapp.app.BuildConfig
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.Server
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * صفّ العمل من Supabase: الحلقات والسيرفرات كما هي في `content.data`.
 *
 * لماذا: لوحة الإدارة تكتب المحتوى في Supabase وحدها (`api/_save-content.js`،
 * ولا نسخة إلى Firestore). والتطبيق كان يقرأ حلقات العمل من وثيقة Firestore،
 * فكل حلقة تُضاف أو تُعدَّل في اللوحة بعد هذا التحويل لا تصل إلى التطبيق،
 * وبلا رسالة. القراءة هنا من نفس الجدول الذي تُكتب فيه.
 *
 * الفشل يعيد null، والمستدعي يعود إلى المسار القديم: لا شيء يُبتلع.
 */
object SupabaseContentRow {

    private const val TAG = "SupabaseContentRow"
    private const val CONNECT_TIMEOUT_MS = 6_000L
    private const val READ_TIMEOUT_MS = 10_000L

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    /** حلقات العمل كلها، موزّعة على مواسمها. null يعني تعذّر القراءة. */
    suspend fun fetchEpisodes(contentId: String): List<Episode>? = withContext(Dispatchers.IO) {
        if (contentId.isBlank() || !isConfigured()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/content?id=eq.${Uri.encode(contentId)}&select=data")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "content row http=${response.code}")
                    return@use null
                }
                val body = response.body?.string().orEmpty()
                val rows = JSONArray(body)
                if (rows.length() == 0) return@use null
                val data = rows.optJSONObject(0)?.optJSONObject("data") ?: return@use null
                val seasons = data.optJSONArray("seasons") ?: return@use null
                val episodes = ArrayList<Episode>()
                for (s in 0 until seasons.length()) {
                    val season = seasons.optJSONObject(s) ?: continue
                    val seasonNumber = season.optInt("seasonNumber", s + 1)
                    val list = season.optJSONArray("episodes") ?: continue
                    for (e in 0 until list.length()) {
                        val item = list.optJSONObject(e) ?: continue
                        episodes.add(
                            Episode(
                                id = item.opt("id"),
                                seriesId = contentId,
                                title = item.optString("title"),
                                description = item.optString("description"),
                                seasonNumber = seasonNumber,
                                poster = item.optString("thumbnail"),
                                thumbnail = item.optString("thumbnail"),
                                duration = item.opt("duration"),
                                servers = serversOf(item.optJSONArray("servers")),
                                isScheduled = item.optBoolean("isScheduled", false),
                                isLastEpisode = item.optBoolean("isLastEpisode", false)
                            )
                        )
                    }
                }
                if (episodes.isEmpty()) null else episodes
            }
        } catch (e: Exception) {
            Log.w(TAG, "content row failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    private fun serversOf(array: JSONArray?): List<Server> {
        if (array == null || array.length() == 0) return emptyList()
        val servers = ArrayList<Server>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url")
            if (url.isBlank()) continue
            servers.add(
                Server(
                    id = item.opt("id"),
                    isActive = item.optBoolean("isActive", true),
                    name = item.optString("name"),
                    url = url,
                    downloadUrl = item.optString("downloadUrl")
                )
            )
        }
        return servers
    }
}
