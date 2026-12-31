package com.cinematixapp.app.data

import android.content.Context
import com.cinematixapp.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * الإصدار المنشور من التطبيق: صف واحد في Supabase يكتبه البانل.
 *
 * كان رقم الإصدار في Firebase Remote Config، ويُقارن كنص. صار هنا: المقارنة
 * برقم البناء (versionCode) لا بنص «1.0.8»، لأن النص لا يعرف أن 1.0.10 أحدث
 * من 1.0.9.
 *
 * ولا يستطيع صفٌّ خاطئ أن يحبس الأجهزة: الحدّ الأدنى للإصدار لا يُقبل أكبر من
 * رقم الإصدار المنشور نفسه، فأسوأ ما يفعله صفّ غلط أنه يعرض تحديثاً إلى نسخة
 * موجودة — ويُصحَّح من البانل بلا إصدار جديد.
 */
data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val minVersionCode: Int,
    val published: Boolean
) {
    /** هل النسخة الحالية أقدم من المنشورة؟ */
    fun isUpdateAvailable(currentVersionCode: Int): Boolean =
        published && versionCode > currentVersionCode

    /**
     * إجباري حين تكون النسخة الحالية تحت الحدّ الأدنى. والحدّ نفسه لا يتجاوز
     * رقم الإصدار المنشور، فلا شاشة تحديث إلى نسخة لا وجود لها.
     */
    fun isForced(currentVersionCode: Int): Boolean {
        if (!published) return false
        // 0 يعني «اختياري». ولو كُتب الحدّ أكبر من رقم الإصدار المنشور يُقصّ
        // إليه، فلا صفٌّ خاطئ يفرض تحديثاً إلى نسخة لا وجود لها
        if (minVersionCode < 1) return false
        val floor = minOf(minVersionCode, versionCode)
        return currentVersionCode < floor
    }
}

/**
 * قراءة الصفّ: من الشبكة إن وصلت، وإلا من آخر نسخة محفوظة على الجهاز.
 *
 * فشل القراءة لا يعني «لا تحديث» ولا يعني «حدّث»: يُعاد المحفوظ، وإن لم يكن
 * هناك محفوظ فالتطبيق يعمل كما هو. شاشة تحديث بسبب شبكة ميتة أسوأ من لا شيء.
 */
object AppReleaseRepository {

    private const val TABLE = "app_release"
    private const val ROW_ID = "current"
    private const val PREFS = "app_release_cache"
    private const val KEY = "row"

    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    fun fetch(context: Context): AppRelease? {
        if (baseUrl.isEmpty() || apiKey.isEmpty()) return readCache(context)
        val fresh = runCatching { readRemote() }.getOrNull()
        if (fresh != null) {
            cache(context, fresh)
            return fresh
        }
        return readCache(context)
    }

    private fun readRemote(): AppRelease? {
        val target = "$baseUrl/rest/v1/$TABLE?id=eq.$ROW_ID&select=*"
        val request = Request.Builder()
            .url(target)
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string().orEmpty()
            val array = JSONArray(body)
            if (array.length() == 0) return null
            return parse(array.getJSONObject(0))
        }
    }

    private fun parse(obj: org.json.JSONObject): AppRelease = AppRelease(
        versionCode = obj.optInt("version_code", 0),
        versionName = obj.optString("version_name", ""),
        apkUrl = obj.optString("apk_url", ""),
        minVersionCode = obj.optInt("min_version_code", 0),
        published = obj.optBoolean("published", false)
    )

    private fun cache(context: Context, release: AppRelease) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(
                KEY,
                org.json.JSONObject().apply {
                    put("version_code", release.versionCode)
                    put("version_name", release.versionName)
                    put("apk_url", release.apkUrl)
                    put("min_version_code", release.minVersionCode)
                    put("published", release.published)
                }.toString()
            ).apply()
        }
    }

    private fun readCache(context: Context): AppRelease? = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return null
        parse(org.json.JSONObject(raw))
    }.getOrNull()
}
