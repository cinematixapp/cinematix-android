package com.cinematixapp.app.data.remote

import android.net.Uri
import android.util.Log
import com.cinematixapp.app.BuildConfig
import com.cinematixapp.app.data.AppConfig
import com.cinematixapp.app.data.HomeSection
import com.cinematixapp.app.data.Person
import com.cinematixapp.app.data.PinnedDocument
import com.cinematixapp.app.data.PinnedItem
import com.cinematixapp.app.data.SiteSettings
import com.cinematixapp.app.data.StartupAd
import com.cinematixapp.app.data.Top10Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * صفوف الإعدادات من Supabase: `site` و`pinned` و`top10` في جدول `settings`.
 *
 * لماذا: الجدول نفسه الذي يكتب فيه الموقع، وقراءة واحدة تجلب الثلاثة. وكل دالة
 * تُرجع null عند أي فشل، فيعود المستدعي إلى وثيقة Firestore كما كان — لا شيء
 * يُبتلع، ولا تُعاد وثيقة نصف مقروءة.
 *
 * الحقول تُنسخ واحداً واحداً لأن نماذج التطبيق ليست @Serializable (حقولها Any?
 * لأجل Firestore)، فلا يصلح فكّ ترميز آلي هنا.
 */
object SupabaseSettings {

    private const val TAG = "SupabaseSettings"
    private const val CONNECT_TIMEOUT_MS = 6_000L
    private const val READ_TIMEOUT_MS = 10_000L

    const val SITE = "site"
    const val HOME_SECTIONS = "home_sections"
    const val PINNED = "pinned"
    const val TOP10 = "top10"

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    /** بيانات صفّ واحد من `settings`. null عند أي فشل. */
    suspend fun fetch(id: String): JSONObject? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/settings?id=eq.${Uri.encode(id)}&select=data")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "settings/$id http=${response.code}")
                    return@use null
                }
                val rows = JSONArray(response.body?.string().orEmpty())
                if (rows.length() == 0) return@use null
                rows.optJSONObject(0)?.optJSONObject("data")
            }
        } catch (e: Exception) {
            Log.w(TAG, "settings/$id failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * أقسام صفحة واحدة، بنفس ترتيب positionIndex الذي يطبّقه مسار Firestore.
     * null عند أي فشل أو حين لا يوجد قسم ظاهر واحد: قائمة فارغة من هنا تعني
     * «لا أقسام» وتُخفي الصفحة، فلا نُعيدها إلا إذا كانت الصفحة خالية فعلاً.
     */
    suspend fun homeSections(pageLocation: String): List<HomeSection>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val request = Request.Builder()
                .url(
                    "$baseUrl/rest/v1/home_sections?select=id,data" +
                        "&data->>pageLocation=eq.${Uri.encode(pageLocation)}"
                )
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "home_sections http=${response.code}")
                    return@use null
                }
                val rows = JSONArray(response.body?.string().orEmpty())
                val out = ArrayList<HomeSection>(rows.length())
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val data = row.optJSONObject("data") ?: continue
                    out.add(homeSectionOf(row.optString("id"), data))
                }
                if (out.none { it.isVisible }) null else out.sortedBy { it.positionIndex }
            }
        } catch (e: Exception) {
            Log.w(TAG, "home_sections failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * أشخاص بأسمائهم، لصفحة التفاصيل (طاقم العمل).
     *
     * الجدول في Supabase أصغر من مجموعة Firestore (2342 مقابل 2406 صفاً وقت
     * القياس)، وبعض أسماء الطاقم موجودة هناك فقط: ولاد رزق 4 مثلاً 26 من 33
     * اسماً. لذلك لا يكفي أن نقرأ من Supabase وحدها، وإلا اختفى جزء من صور
     * الطاقم بصمت — المستدعي يُكمل الناقص من Firestore.
     */
    suspend fun peopleByNames(names: List<String>): List<Person>? = withContext(Dispatchers.IO) {
        if (!isConfigured() || names.isEmpty()) return@withContext null
        try {
            val filter = "in.(" + names.joinToString(",") { "\"" + it.replace("\"", "\\\"") + "\"" } + ")"
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https").host(Uri.parse(baseUrl).host ?: return@withContext null)
                .addPathSegments("rest/v1/people")
                .addQueryParameter("select", "id,data")
                .addQueryParameter("data->>name", filter)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "people http=${response.code}")
                    return@use null
                }
                val rows = JSONArray(response.body?.string().orEmpty())
                val out = ArrayList<Person>(rows.length())
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val data = row.optJSONObject("data") ?: continue
                    out.add(
                        Person(
                            id = row.optString("id").ifBlank { null },
                            name = data.optString("name"),
                            image = data.optString("image")
                        )
                    )
                }
                out
            }
        } catch (e: Exception) {
            Log.w(TAG, "people failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    private fun homeSectionOf(id: String, data: JSONObject) = HomeSection(
        id = id,
        title = data.optString("title"),
        // اللوحة تكتب visible في بعض الصفوف وisVisible في غيرها
        isVisible = if (data.has("visible")) data.optBoolean("visible", true)
        else data.optBoolean("isVisible", true),
        positionIndex = data.optInt("positionIndex", 1),
        pageLocation = data.optString("pageLocation", "home"),
        displayType = data.optString("displayType", "vertical_poster"),
        contentType = data.optString("contentType", "automatic"),
        sourceType = data.optString("sourceType", "latest"),
        itemLimit = data.optInt("itemLimit", 12),
        selectedContentIds = stringsOf(data.optJSONArray("selectedContentIds")),
        filterType = data.optString("filterType").takeIf { it.isNotBlank() },
        filterCategory = stringsOf(data.optJSONArray("filterCategory")),
        filterGenre = stringsOf(data.optJSONArray("filterGenre")),
        showRanking = data.optBoolean("showRanking", false),
        isNew = data.optBoolean("isNew", false)
    )

    suspend fun pinned(): PinnedDocument? {
        val data = fetch(PINNED) ?: return null
        val doc = PinnedDocument(
            home = itemsOf(data, "home"),
            movies = itemsOf(data, "movies"),
            series = itemsOf(data, "series"),
            kids = itemsOf(data, "kids"),
            ramadan = itemsOf(data, "ramadan"),
            soon = itemsOf(data, "soon")
        )
        // وثيقة فارغة ليست قراءة ناجحة: تعني جدولاً بلا صفوف أو شكلاً غير متوقع
        return if (doc.home.isEmpty() && doc.movies.isEmpty() && doc.series.isEmpty() &&
            doc.kids.isEmpty() && doc.ramadan.isEmpty() && doc.soon.isEmpty()
        ) null else doc
    }

    suspend fun top10(): Top10Document? {
        val data = fetch(TOP10) ?: return null
        val doc = Top10Document(
            home = itemsOf(data, "home"),
            movies = itemsOf(data, "movies"),
            series = itemsOf(data, "series"),
            kids = itemsOf(data, "kids"),
            ramadan = itemsOf(data, "ramadan"),
            soon = itemsOf(data, "soon")
        )
        return if (doc.home.isEmpty() && doc.movies.isEmpty() && doc.series.isEmpty() &&
            doc.ramadan.isEmpty()
        ) null else doc
    }

    suspend fun site(): SiteSettings? {
        val data = fetch(SITE) ?: return null
        val config = data.optJSONObject("appConfig")
        return SiteSettings(
            showTop10Home = data.optBoolean("showTop10Home", false),
            showTop10Movies = data.optBoolean("showTop10Movies", false),
            showTop10Series = data.optBoolean("showTop10Series", false),
            showTop10Kids = data.optBoolean("showTop10Kids", false),
            showTop10Ramadan = data.optBoolean("showTop10Ramadan", false),
            showTop10Soon = data.optBoolean("showTop10Soon", false),
            enableDynamicColors = data.optBoolean("enableDynamicColors", true),
            appConfig = AppConfig(
                isMaintenanceModeEnabled = config?.optBoolean("isMaintenanceModeEnabled", false) ?: false,
                enableDynamicColors = config?.optBoolean("enableDynamicColors", true) ?: true,
                showDetailPageComments = config?.optBoolean("showDetailPageComments", true) ?: true,
                showTelegramBadge = config?.optBoolean("showTelegramBadge", true) ?: true,
                telegramChannelUrl = config?.optString("telegramChannelUrl").orEmpty()
            ),
            startupAds = startupAdsOf(data.optJSONArray("startupAds")),
            excludedDisplayCategories = stringsOf(data.optJSONArray("excludedDisplayCategories"))
        )
    }

    private fun itemsOf(data: JSONObject, key: String): List<PinnedItem> {
        val array = data.optJSONArray(key) ?: return emptyList()
        val items = ArrayList<PinnedItem>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.opt("contentId") ?: item.opt("id") ?: continue
            items.add(PinnedItem(contentId = id, bannerNote = item.optString("bannerNote")))
        }
        return items
    }

    private fun startupAdsOf(array: JSONArray?): List<StartupAd> {
        if (array == null || array.length() == 0) return emptyList()
        val ads = ArrayList<StartupAd>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            ads.add(
                StartupAd(
                    id = item.optString("id"),
                    name = item.optString("name"),
                    imageUrlPc = item.optString("imageUrlPc"),
                    imageUrlMobile = item.optString("imageUrlMobile"),
                    isActive = item.optBoolean("isActive", true),
                    linkType = item.optString("linkType", "none"),
                    targetContentId = item.optString("targetContentId").takeIf { it.isNotBlank() },
                    externalUrl = item.optString("externalUrl").takeIf { it.isNotBlank() },
                    updatedAt = item.opt("updatedAt"),
                    logoUrl = item.optString("logoUrl"),
                    subtitle = item.optString("subtitle"),
                    description = item.optString("description"),
                    genres = item.optString("genres"),
                    isExclusive = item.optBoolean("isExclusive", false)
                )
            )
        }
        return ads
    }

    private fun stringsOf(array: JSONArray?): List<String> {
        if (array == null || array.length() == 0) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val value = array.optString(i)
            if (value.isNotBlank()) out.add(value)
        }
        return out
    }
}
