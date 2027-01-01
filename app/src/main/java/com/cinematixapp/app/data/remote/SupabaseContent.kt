package com.cinematixapp.app.data.remote

import android.net.Uri
import android.util.Log
import com.cinematixapp.app.BuildConfig
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.Season
import com.cinematixapp.app.data.Server
import com.cinematixapp.app.data.Trailer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * صفوف المحتوى من Supabase: عمل واحد أو قائمة معرّفات.
 *
 * لماذا حقل بحقل لا فكّ ترميز آلي: `Content` نموذج Firestore بحقول Any?، فلا يصلح
 * له kotlinx. الحقول هنا هي ما تقرأه الشاشات فعلاً، مكتوبة بأسمائها؛ وما لا
 * يُكتب يبقى بقيمته الافتراضية كما كان يُقرأ من وثيقة لا تحمل الحقل.
 *
 * `scheduledAt` يُقرأ من صفّ Supabase نفسه، فهو الحقل الذي يكتبه البانل؛ وقراءته
 * من Firestore كانت تعطي نصاً فارغاً دائماً.
 */
object SupabaseContent {

    private const val TAG = "SupabaseContent"
    private const val CONNECT_TIMEOUT_MS = 6_000L
    private const val READ_TIMEOUT_MS = 12_000L
    private const val ID_BATCH = 30

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    /** عمل واحد. null يعني: تعذّرت القراءة، أو لا صفّ بهذا المعرّف. */
    suspend fun fetchById(id: String): Content? = withContext(Dispatchers.IO) {
        if (id.isBlank() || !isConfigured()) return@withContext null
        val rows = query("id=eq.${Uri.encode(id)}")
        val row = rows?.optJSONObject(0) ?: return@withContext null
        mapRow(row)
    }

    /** قائمة معرّفات، بنفس ترتيبها. null يعني تعذّرت القراءة كلها. */
    suspend fun fetchByIds(ids: List<String>): List<Content>? = withContext(Dispatchers.IO) {
        val wanted = ids.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty() || !isConfigured()) return@withContext null
        val found = LinkedHashMap<String, Content>()
        for (chunk in wanted.chunked(ID_BATCH)) {
            val filter = "id=in.(" + chunk.joinToString(",") { Uri.encode(it) } + ")"
            val rows = query(filter) ?: return@withContext null
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                mapRow(row)?.let { found[it.safeId] = it }
            }
        }
        // الترتيب من المستدعي: whereIn في Firestore كان يعيد بترتيب الوثائق،
        // لكن كل مستدعٍ يبحث بالمعرّف، فنُعيد قائمة مرتبة بترتيب الطلب
        wanted.mapNotNull { found[it] }
    }

    private fun query(filter: String): JSONArray? {
        return try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/content?select=id,data&$filter")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "content http=${response.code}")
                    return null
                }
                JSONArray(response.body?.string().orEmpty())
            }
        } catch (e: Exception) {
            Log.w(TAG, "content failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * حمولة الكتالوج: صفّ واحد في `app_status` فيه بطاقة لكل عمل (634 بطاقة،
     * نحو 1.03 ميغابايت) — نفس الصفّ الذي يبنيه الموقع بعد كل حفظ.
     *
     * هذا هو بديل سحب المجموعة كاملة: 634 مستنداً كاملاً بالحلقات والسيرفرات
     * يقارب 14 ميغابايت، وبطاقة القائمة لا تحتاج شيئاً من ذلك. التفاصيل تقرأ
     * العمل وحده عند فتحه، وهي محوّلة إلى Supabase أصلاً.
     */
    suspend fun fetchCataloguePayload(): JSONObject? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/app_status?id=eq.home_payload&select=data")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "payload http=${response.code}")
                    return@use null
                }
                val rows = JSONArray(response.body?.string().orEmpty())
                rows.optJSONObject(0)?.optJSONObject("data")
            }
        } catch (e: Exception) {
            Log.w(TAG, "payload failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /** يحوّل كائن JSON إلى خريطة كما يتوقعها قارئ البطاقات القائم. */
    fun toMap(obj: JSONObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = when (val value = obj.opt(key)) {
                is JSONObject -> toMap(value)
                is JSONArray -> (0 until value.length()).map { value.opt(it) }
                JSONObject.NULL -> null
                else -> value
            }
        }
        return out
    }

    private fun mapRow(row: JSONObject): Content? {
        val id = row.optString("id").ifBlank { return null }
        val data = row.optJSONObject("data") ?: return null
        return Content(
            id = id,
            title = data.optString("title"),
            description = data.optString("description"),
            poster = data.optString("poster"),
            backdrop = data.optString("backdrop"),
            mobileBackdropUrl = data.optString("mobileBackdropUrl"),
            logoUrl = data.optString("logoUrl"),
            isLogoEnabled = data.optBoolean("isLogoEnabled", true),
            // القيمة كما هي بلا تحويل: Firestore يخزّن 4 كعدد صحيح و6.5 كعشري،
            // وسوبابيز تعيد النوع نفسه. أي تحويل هنا يغيّر النص المعروض عن
            // المسار القديم («4» يصبح «4.0»)، وهو فرق لا نريد إدخاله
            rating = data.opt("rating"),
            releaseYear = data.opt("releaseYear"),
            type = data.optString("type", "movie"),
            categories = strings(data.optJSONArray("categories")),
            genres = strings(data.optJSONArray("genres")),
            cast = strings(data.optJSONArray("cast")),
            // مفتاح اللوحة: الغياب يعني TMDB، كما كان قبل المفتاح
            castFromTmdb = if (data.has("castFromTmdb")) data.optBoolean("castFromTmdb", true) else true,
            // الكارت يحمل الجواب صريحاً. والمستند الخام لا يحمله، فيُحسب من
            // بياناته بنفس القاعدة التي يستخدمها مولّد الكارت، فلا يتبدّل
            // الزر عند وصول المستند
            hasTrailer = if (data.has("hasTrailer")) data.optBoolean("hasTrailer")
                else data.optString("trailerUrl").isNotBlank() || data.optString("adLink").isNotBlank(),
            hasDownload = if (data.has("hasDownload")) data.optBoolean("hasDownload")
                else servers(data.optJSONArray("servers")).any {
                    (it.isActive || data.optBoolean("isConcert")) && it.downloadUrl.isNotEmpty()
                },
            bannerNote = data.optString("bannerNote"),
            ageRating = data.optString("ageRating").takeIf { it.isNotBlank() },
            duration = data.optString("duration").takeIf { it.isNotBlank() },
            episodeDuration = data.optString("episodeDuration").takeIf { it.isNotBlank() },
            originalTitle = data.optString("originalTitle"),
            alternativeTitles = strings(data.optJSONArray("alternativeTitles")),
            seasons = seasons(data.optJSONArray("seasons"), id),
            isNew = data.optBoolean("isNew", false),
            createdAt = data.opt("createdAt"),
            updatedAt = data.opt("updatedAt"),
            lastEpisodeAt = data.opt("lastEpisodeAt"),
            scheduledAt = data.opt("scheduledAt"),
            isScheduled = data.opt("isScheduled") ?: false,
            servers = servers(data.optJSONArray("servers")),
            slug = data.optString("slug"),
            tmdbId = data.opt("tmdbId"),
            director = data.optString("director").takeIf { it.isNotBlank() },
            writer = data.optString("writer").takeIf { it.isNotBlank() },
            country = data.optString("country").takeIf { it.isNotBlank() },
            trailerUrl = data.optString("trailerUrl").takeIf { it.isNotBlank() },
            adLink = data.optString("adLink"),
            isUpcoming = data.optBoolean("isUpcoming", false),
            visibility = data.optString("visibility").takeIf { it.isNotBlank() },
            notifyOnPublish = data.optBoolean("notifyOnPublish", false),
            top10Poster = data.optString("top10Poster").takeIf { it.isNotBlank() },
            horizontalPoster = data.optString("horizontalPoster").takeIf { it.isNotBlank() },
            flipBackdrop = data.optBoolean("flipBackdrop", false),
            enableMobileCrop = data.optBoolean("enableMobileCrop", false),
            mobileCropPositionX = data.optDouble("mobileCropPositionX").takeIf { !it.isNaN() },
            mobileCropPositionY = data.optDouble("mobileCropPositionY").takeIf { !it.isNaN() },
            trailers = trailers(data.optJSONArray("trailers")),
            views = data.opt("views")
        )
    }

    private fun seasons(array: JSONArray?, contentId: String): List<Season> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<Season>(array.length())
        for (i in 0 until array.length()) {
            val s = array.optJSONObject(i) ?: continue
            out.add(
                Season(
                    id = s.opt("id"),
                    seasonNumber = s.opt("seasonNumber") ?: (i + 1),
                    title = s.optString("title"),
                    description = s.optString("description"),
                    backdrop = s.optString("backdrop"),
                    poster = s.optString("poster"),
                    logoUrl = s.optString("logoUrl"),
                    releaseYear = s.opt("releaseYear"),
                    mobileImageUrl = s.optString("mobileImageUrl"),
                    trailerUrl = s.optString("trailerUrl").takeIf { it.isNotBlank() },
                    adLink = s.optString("adLink"),
                    isUpcoming = s.optBoolean("isUpcoming", false),
                    status = s.optString("status").takeIf { it.isNotBlank() },
                    enableMobileCrop = s.optBoolean("enableMobileCrop", false),
                    mobileCropPositionX = s.optDouble("mobileCropPositionX").takeIf { !it.isNaN() },
                    mobileCropPositionY = s.optDouble("mobileCropPositionY").takeIf { !it.isNaN() },
                    horizontalPoster = s.optString("horizontalPoster").takeIf { it.isNotBlank() },
                    flipBackdrop = s.optBoolean("flipBackdrop", false),
                    trailers = trailers(s.optJSONArray("trailers")),
                    episodes = episodes(s.optJSONArray("episodes"), contentId, s.optInt("seasonNumber", i + 1))
                )
            )
        }
        return out
    }

    private fun episodes(array: JSONArray?, contentId: String, seasonNumber: Int): List<Episode> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<Episode>(array.length())
        for (i in 0 until array.length()) {
            val e = array.optJSONObject(i) ?: continue
            out.add(
                Episode(
                    id = e.opt("id"),
                    seriesId = contentId,
                    title = e.optString("title"),
                    description = e.optString("description"),
                    episodeNumber = e.opt("episodeNumber"),
                    // رقم الموسم يُنسخ على الحلقة كما في مسار الوثيقة: الشاشة تجمّع به
                    seasonNumber = seasonNumber,
                    poster = e.optString("poster"),
                    thumbnail = e.optString("thumbnail"),
                    duration = e.opt("duration"),
                    servers = servers(e.optJSONArray("servers")),
                    createdAt = e.opt("createdAt"),
                    updatedAt = e.opt("updatedAt"),
                    scheduledAt = e.opt("scheduledAt"),
                    publishDate = e.opt("publishDate"),
                    isScheduled = e.opt("isScheduled") ?: false,
                    notifyOnPublish = e.optBoolean("notifyOnPublish", false),
                    isNew = e.optBoolean("isNew", false),
                    isLastEpisode = e.optBoolean("isLastEpisode", false)
                )
            )
        }
        return out
    }

    private fun servers(array: JSONArray?): List<Server> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<Server>(array.length())
        for (i in 0 until array.length()) {
            val s = array.optJSONObject(i) ?: continue
            out.add(
                Server(
                    id = s.opt("id"),
                    isActive = s.optBoolean("isActive", true),
                    name = s.optString("name"),
                    url = s.optString("url"),
                    downloadUrl = s.optString("downloadUrl"),
                    headers = headers(s.optJSONObject("headers"))
                )
            )
        }
        return out
    }

    private fun headers(obj: JSONObject?): Map<String, String>? {
        if (obj == null || obj.length() == 0) return null
        val out = LinkedHashMap<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = obj.optString(key)
        }
        return out
    }

    private fun trailers(array: JSONArray?): List<Trailer> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<Trailer>(array.length())
        for (i in 0 until array.length()) {
            val t = array.optJSONObject(i) ?: continue
            out.add(
                Trailer(
                    id = t.optString("id"),
                    title = t.optString("title").takeIf { it.isNotBlank() },
                    thumbnail = t.optString("thumbnail").takeIf { it.isNotBlank() },
                    url = t.optString("url"),
                    duration = t.optString("duration").takeIf { it.isNotBlank() }
                )
            )
        }
        return out
    }

    private fun strings(array: JSONArray?): List<String> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i)
            if (value.isNotBlank()) out.add(value)
        }
        return out
    }
}
