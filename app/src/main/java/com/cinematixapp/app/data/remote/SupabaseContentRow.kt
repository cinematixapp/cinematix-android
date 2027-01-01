package com.cinematixapp.app.data.remote

import android.net.Uri
import android.util.Log
import com.cinematixapp.app.BuildConfig
import com.cinematixapp.app.data.Diagnostics
import com.cinematixapp.app.data.Episode
import com.cinematixapp.app.data.Server
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
                        // رقم الحلقة يصبح حقيقة على الكائن، لا شيئاً يُستنتج
                        // من عنوانها عند الرسم. الصفّ لا يحمل episodeNumber
                        // لهذه المسلسلات، فكان الرقم يُقرأ من أرقام العنوان،
                        // وأي عنوان بلا رقم يجعل كل الصفوف «الحلقة 1» ويجعل
                        // الترتيب بلا معنى. الترتيب هنا: رقم الصفّ إن وُجد،
                        // ثم موضعها داخل موسمها.
                        val rowNumber = when {
                            !item.has("episodeNumber") || item.isNull("episodeNumber") -> 0
                            else -> item.optInt("episodeNumber", 0)
                        }
                        val resolvedNumber = if (rowNumber > 0) rowNumber else (e + 1)
                        episodes.add(
                            Episode(
                                // المعرّف نصّ دقيق كما في الصفّ، لا Double يُعاد
                                // تحويله في كل مسار: التحويل المتكرر هو ما يُسقط
                                // الفروق بين الحلقات في نهاية المطاف
                                id = keyOf(item.opt("id")),
                                seriesId = contentId,
                                title = item.optString("title"),
                                description = item.optString("description"),
                                episodeNumber = resolvedNumber,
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

    /**
     * الحلقة ومعرّف عملها، من صفوف سوبابيز وحدها.
     *
     * لا مجموعة حلقات عليا هناك: الحلقات مضمّنة في `content.data.seasons`،
     * فالبحث يحتاج مسحاً. المسح يقرأ عمود المواسم وحده (`select=id,seasons`)
     * لا الصفّ كاملاً، فلا يجرّ مئات المستندات معه.
     */
    /** فهرس الحلقة → عملها: يُبنى مرة واحدة في الجلسة، صغير (معرّفان لكل حلقة) */
    @Volatile
    private var episodeSeriesIndex: Map<String, String>? = null

    suspend fun findEpisodeById(episodeId: String, seriesHint: String? = null): Pair<String, Episode>? = withContext(Dispatchers.IO) {
        if (episodeId.isBlank() || !isConfigured()) return@withContext null
        val seriesId = seriesIdForEpisode(episodeId, seriesHint) ?: return@withContext null
        // الحلقة كاملة من صفّ عملها وحده: لا نحتفظ بعشرة آلاف حلقة في الذاكرة
        val episodes = fetchEpisodes(seriesId) ?: return@withContext null
        val episode = episodes.firstOrNull { it.safeId == episodeId || sameId(it.id, episodeId) }
            ?: return@withContext null
        Pair(seriesId, episode.copy(seriesId = seriesId))
    }

    /**
     * مفتاح موحّد: الرقم بصيغته العشرية الكاملة، بلا قطع وبلا أُسّ.
     * كان `toString()` على Double يعطي ‎1.78E12‎ من جهة و‎1782087388388.617‎
     * من جهة أخرى، فتخطئ ١٠٢٩٦ من ١٠٥٢٥ عملية بحث عن حلقة موجودة
     */
    private fun keyOf(raw: Any?): String {
        val text = raw?.toString()?.trim().orEmpty()
        val d = text.toDoubleOrNull() ?: return text
        return java.math.BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()
    }

    /**
     * معرّف العمل من معرّف الحلقة. ثلاث حالات بالترتيب:
     * ١) المعرّف الدقيق موجود: يُعاد عمله مباشرة.
     * ٢) معرّفه المقصوص يدلّ على حلقة واحدة: تُقبل، لأن السجلّات القديمة
     *    تحمل المقصوص (ولم تُهاجَر حين كان ملتبساً).
     * ٣) إن عُرف العمل من السجلّ، يُبحث المقصوص داخل حلقاته وحدها.
     * وما زاد على ذلك يُعاد null، فيُقال للمستخدم إن التقدّم لا يُستكمل
     * بدل ادّعاء أن الحلقة غير موجودة.
     */
    /** عمل الحلقة من معرّفها: بحث في الفهرس، لا مصدر للحلقة نفسها. */
    suspend fun seriesForEpisode(episodeId: String): String? =
        seriesIdForEpisode(episodeId, null)

    private suspend fun seriesIdForEpisode(episodeId: String, seriesHint: String? = null): String? {
        val index = ensureEpisodeIndex() ?: return null
        index[keyOf(episodeId)]?.let { return it }
        val truncated = truncatedKey(episodeId)
        val candidates = index.entries.filter { truncatedKey(it.key) == truncated }.map { it.value }.distinct()
        if (candidates.size == 1) {
            Log.i(TAG, "episode id $episodeId resolved by its truncated form")
            return candidates[0]
        }
        if (!seriesHint.isNullOrBlank()) {
            val inSeries = candidates.filter { it == seriesHint }
            if (inSeries.size == 1) {
                Log.i(TAG, "episode id $episodeId resolved inside its own series")
                return inSeries[0]
            }
        }
        if (candidates.size > 1) {
            Log.w(TAG, "episode id $episodeId is ambiguous (${candidates.size} candidates)")
        }
        return null
    }

    /** هل هذا المعرّف ملتبس فعلاً: مقصوصه يدلّ على أكثر من حلقة؟ */
    suspend fun isEpisodeIdAmbiguous(episodeId: String): Boolean {
        val index = ensureEpisodeIndex() ?: return false
        if (index.containsKey(keyOf(episodeId))) return false
        val truncated = truncatedKey(episodeId)
        return index.keys.count { truncatedKey(it) == truncated } > 1
    }

    private fun truncatedKey(raw: String): String =
        raw.toDoubleOrNull()?.toLong()?.toString() ?: raw

    /** رحلة واحدة فقط: بناءان متوازيان كانا يجرّان نفس الجسم مرتين */
    private val indexMutex = Mutex()

    private suspend fun ensureEpisodeIndex(): Map<String, String>? {
        episodeSeriesIndex?.let { return it }
        return indexMutex.withLock {
            episodeSeriesIndex ?: buildGuarded()
        }
    }

    /** بناء يعرف الجيل الذي بدأ فيه، فلا ينشر نتيجة لا تخص الحمولة الحالية */
    private suspend fun buildGuarded(): Map<String, String>? {
        val generation = indexGeneration
        indexState = 1
        // القرص أولاً: نفس الحمولة تعني نفس الفهرس
        var built = readCache()
        if (built == null) {
            built = buildEpisodeIndex()
            if (built != null && generation == indexGeneration) writeCache(built)
        }
        if (generation != indexGeneration) {
            // الحمولة تغيّرت أثناء البناء: النتيجة تُهمَل ويُعاد البناء
            indexState = 0
            return null
        }
        indexState = if (built != null) 2 else 3
        return built?.also { episodeSeriesIndex = it }
    }

    private suspend fun buildEpisodeIndex(): Map<String, String>? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            val request = Request.Builder()
                .url("$baseUrl/rest/v1/content?select=id,seasons:data->seasons")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer $apiKey")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "episode index http=${response.code}")
                    return@use null
                }
                val rows = JSONArray(response.body?.string().orEmpty())
                val map = HashMap<String, String>(4096)
                for (r in 0 until rows.length()) {
                    val row = rows.optJSONObject(r) ?: continue
                    val contentId = row.optString("id")
                    if (contentId.isEmpty()) continue
                    val seasons = row.optJSONArray("seasons") ?: continue
                    for (si in 0 until seasons.length()) {
                        val season = seasons.optJSONObject(si) ?: continue
                        val list = season.optJSONArray("episodes") ?: continue
                        for (ei in 0 until list.length()) {
                            val item = list.optJSONObject(ei) ?: continue
                            val key = keyOf(item.opt("id"))
                            if (key.isEmpty()) continue
                            val previous = map.put(key, contentId)
                            if (previous != null) {
                                // مفتاح مكرّر لا يُكتب فوقه بصمت: يُقال صراحةً
                                // ويُسجَّل، لأنه يعني أن حلقتين تتصادمان
                                Log.e(TAG, "episode index duplicate key $key: $previous -> $contentId")
                                Diagnostics.error("read", "episode index duplicate key $key")
                            }
                        }
                    }
                }
                map
            }
        } catch (e: Exception) {
            Log.w(TAG, "episode index failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * حمولة جديدة: الفهرس القديم يبقى في الخدمة حتى يجهز البديل.
     * إسقاطه إلى null كان يفتح نافذة يعود فيها كل بحث عن حلقة بلا نتيجة،
     * فيظهر «الحلقة غير موجودة» على حلقة سليمة. يُحذف ملف القرص وحده،
     * والبناء التالي يبنيه من الشبكة.
     */
    fun clearEpisodeIndex() {
        runCatching { cacheFile?.delete() }
        indexState = 0
        indexGeneration++
        warmScope.launch { runCatching { ensureEpisodeIndex() } }
    }

    /**
     * قرص للفهرس: يُقرأ عند الإقلاع بدل الشبكة، ومفتاحه builtAt للحمولة،
     * فحمولة جديدة تُبطله وحده. كان كل إقلاع يدفع ~١ ميجابايت مضغوطة.
     */
    @Volatile
    private var cacheFile: File? = null
    @Volatile
    private var cacheKey: Long = 0L

    fun initCache(file: File?, payloadBuiltAt: Long) {
        cacheFile = file
        // مفتاح 0 يعني «الحمولة لم تُطبَّق بعد»: يُترك كما هو حتى يصبح معروفاً،
        // وإلا صار المفتاح ثابتاً لا يُبطل شيئاً أبداً
        if (payloadBuiltAt > 0L) cacheKey = payloadBuiltAt
    }

    /**
     * الحمولة طُبِّقت. أول حمولة في الجلسة لا تُلغي فهرساً بُني قبلها: ذاك
     * الفهرس هو نفس الكتالوج، ويُختم على القرص بالمفتاح الصحيح. حمولة
     * مختلفة فعلاً تُسقط الذاكرة والملف معاً.
     */
    private val warmScope = kotlinx.coroutines.CoroutineScope(
        Dispatchers.IO + kotlinx.coroutines.SupervisorJob()
    )

    fun onPayloadApplied(payloadBuiltAt: Long) {
        if (payloadBuiltAt <= 0L) return
        if (payloadBuiltAt == cacheKey) return
        cacheKey = payloadBuiltAt
        indexGeneration++
        // الفهرس في الذاكرة يبقى يخدم حتى يجهز بديله: إسقاطه كان يجعل كل
        // بحث يفشل في نافذة البناء، وهي اللحظة التي يفتح فيها المستخدم الحلقة
        indexState = 0
        // والبناء يبدأ الآن، بعد أن صار المفتاح معروفاً: من القرص إن طابق،
        // وإلا من الشبكة. البناء قبل المفتاح كان يُنتج ملفاً لا يُقرأ أبداً
        warmScope.launch { runCatching { ensureEpisodeIndex() } }
    }

    private fun readCache(): Map<String, String>? {
        val f = cacheFile ?: return null
        // بلا مفتاح معروف لا يُقرأ ملف: مجهول لا يساوي مجهولاً
        if (cacheKey <= 0L) return null
        if (!f.exists()) return null
        return try {
            val lines = f.readLines()
            if (lines.isEmpty() || lines[0].trim().toLongOrNull() != cacheKey) return null
            val map = HashMap<String, String>(4096)
            for (i in 1 until lines.size) {
                val line = lines[i]
                if (line.isEmpty()) continue
                val tab = line.indexOf('\t')
                if (tab <= 0) continue
                map[line.substring(0, tab)] = line.substring(tab + 1)
            }
            if (map.isEmpty()) null else map
        } catch (e: Exception) {
            Log.w(TAG, "episode cache read failed: ${e.javaClass.simpleName}")
            null
        }
    }

    private fun writeCache(map: Map<String, String>) {
        val f = cacheFile ?: return
        if (cacheKey <= 0L) return
        runCatching {
            f.parentFile?.mkdirs()
            val sb = StringBuilder(1 shl 20)
            sb.append(cacheKey).append('\n')
            map.forEach { (k, v) -> sb.append(k).append('\t').append(v).append('\n') }
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(sb.toString())
            if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
        }
    }

    /**
     * جيل الفهرس: يزيد مع كل حمولة تُطبَّق. بناء بدأ قبل التغيير لا يحقّ له
     * أن ينشر نتيجته ولا أن يكتبها على القرص، وإلا خدم فهرس قديم الجلسة
     * كلها وكُتب بمفتاح حمولة أخرى
     */
    @Volatile
    private var indexGeneration = 0

    /** 0 لم يبدأ، 1 يُبنى، 2 جاهز، 3 فشل: المهلة في المشغّل تعتمد على الحالة */
    @Volatile
    private var indexState = 0

    fun isEpisodeIndexReady(): Boolean = indexState == 2

    /** حالة الفهرس بكلمة واحدة، تُكتب في التشخيص فيُعرف السبب بلا تحليل */
    fun episodeIndexStateLabel(): String = when (indexState) {
        0 -> "not-started"
        1 -> "building"
        2 -> "ready(${(episodeSeriesIndex ?: emptyMap<String, String>()).size})"
        3 -> "failed"
        else -> "unknown($indexState)"
    }

    /** للهجرة وحدها: يبني الفهرس إن لزم ثم يعيده. لا يعدّله أحد من خارجه */
    suspend fun ensureEpisodeIndexForMigration(): Map<String, String>? = ensureEpisodeIndex()
    /** لم يبدأ أو يُبنى الآن: كلاهما «قيد الانتظار»، ومهلته أطول */
    fun isEpisodeIndexBuilding(): Boolean = indexState == 0 || indexState == 1

    private fun sameId(raw: Any?, wanted: String): Boolean {
        val a = keyOf(raw)
        val b = keyOf(wanted)
        return a.isNotEmpty() && a == b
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
