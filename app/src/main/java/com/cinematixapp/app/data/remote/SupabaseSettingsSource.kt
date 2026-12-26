package com.cinematixapp.app.data.remote

import com.cinematixapp.app.BuildConfig
import com.google.gson.Gson
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * قراءة مستندات الإعدادات وأقسام الصفحة من Supabase.
 *
 * نفس نمط [com.cinematixapp.app.data.SupabaseCatalogPayload]: OkHttp و org.json مباشرة،
 * بدون مكتبة إضافية وبدون مفتاح خدمة. المفتاح المنشور (publishable) هو الوحيد هنا،
 * والحماية من RLS.
 *
 * الشكل المقروء هو الشكل المكتوب في المشروع:
 * `GET /rest/v1/settings?id=eq.site&select=data` → `[{"data":{...}}]`
 *
 * قاعدتان مقصودتان:
 *   - كل قائمة تُقرأ على صفحات: PostgREST يرجع ١٠٠٠ صف كحد أقصى، وقائمة منقوصة
 *     تبدو كأنها القائمة الكاملة.
 *   - كل فشل يُرمى بنصه. لا يُعاد كائن فارغ، لأن الفارغ يعني "لا يوجد" لبقية الكود،
 *     والقارئ هنا يميّز بين الفشل وبين الغياب.
 */
object SupabaseSettingsSource {

    private const val PAGE_SIZE = 1000
    private const val MAX_PAGES = 50
    private const val CALL_TIMEOUT_MS = 12_000L

    private val gson = Gson()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    class SettingsException(message: String, val transient: Boolean = false) : Exception(message)

    /** صف واحد: `data` فقط. null يعني الصف غير موجود، والاستثناء يعني فشل القراءة. */
    fun fetchDocument(table: String, id: String): JSONObject? {
        if (!isConfigured()) throw SettingsException("Supabase is not configured", transient = false)
        val url = "$baseUrl/rest/v1/$table?id=eq.${enc(id)}&select=data"
        val body = get(url)
        val rows = JSONArray(body)
        if (rows.length() == 0) return null
        return rows.getJSONObject(0).optJSONObject("data")
    }

    /** كل صفوف جدول، على صفحات. الفشل يُرمى، ولا تُعاد قائمة منقوصة كأنها كاملة. */
    fun fetchAll(table: String): List<JSONObject> {
        if (!isConfigured()) throw SettingsException("Supabase is not configured", transient = false)
        val out = ArrayList<JSONObject>()
        for (page in 0 until MAX_PAGES) {
            val offset = page * PAGE_SIZE
            val url = "$baseUrl/rest/v1/$table?select=id,data&order=id.asc&offset=$offset&limit=$PAGE_SIZE"
            val rows = JSONArray(get(url))
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val data = row.optJSONObject("data") ?: JSONObject()
                // نفس ما يفعله toObject في فايرستور: المعرّف من الصف، وباقي الحقول من data
                if (!data.has("id")) data.put("id", row.optString("id"))
                out.add(data)
            }
            if (rows.length() < PAGE_SIZE) return out
        }
        throw SettingsException("$table: still paging after $MAX_PAGES pages", transient = false)
    }

    /** JSON → نفس موديل فايرستور، بحقول أسماؤها نفس أسماء PropertyName. */
    fun <T> toModel(json: JSONObject, type: Class<T>): T = gson.fromJson(json.toString(), type)

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Accept", "application/json")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw SettingsException(
                        "Supabase $url → HTTP ${response.code} ${text.take(200)}",
                        transient = response.code >= 500 || response.code == 429
                    )
                }
                return text
            }
        } catch (e: SettingsException) {
            throw e
        } catch (e: Exception) {
            throw SettingsException("Supabase $url → ${e.message}", transient = true)
        }
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
