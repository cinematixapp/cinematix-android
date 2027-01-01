package com.cinematixapp.app.data.remote

import android.content.Context
import android.net.Uri
import android.util.Log
import com.cinematixapp.app.data.Diagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * طاقم العمل لعمل واحد، من الموقع لا من TMDB مباشرة.
 *
 * لماذا من الموقع: مفتاح TMDB لا يجوز أن يُشحن في الـAPK، وسقف المفتاح (نحو
 * ٥٠ طلباً في الثانية للكل) لا يحتمل أن يسأل كل جهاز TMDB بنفسه. النقطة
 * `/api/credits` على الموقع تحمل المفتاح في بيئتها، وتُخزَّن يوماً على الـCDN،
 * فسؤال عمل واحد يكلّف طلباً واحداً في اليوم لكل المستخدمين.
 *
 * الأسماء تأتي عربية من TMDB نفسه (`language=ar-SA` هناك)، وأسماء الشخصيات
 * تبقى لاتينية كما تصل. لا ترجمة هنا ولا تخمين.
 *
 * التخزين على الجهاز: ملف لكل عمل في مجلد الكاش، فلا يُسأل عن العمل نفسه في كل
 * فتح. الفارغ يُخزَّن أيضاً بمدة أقصر: عمل بلا طاقم لن يصير له طاقم في الساعة
 * القادمة، لكن لا يُقفل الأمر أسبوعاً إن كان السبب مؤقتاً.
 *
 * القاعدة التي يقوم عليها ذلك، ولا تُكسر: «نجاح بقائمة فارغة» تعني واحدة فقط —
 * هذا العمل لا طاقم له. فشل TMDB أو مهلة أو مفتاح مرفوض تصل كحالة فشل باسمها،
 * ولا تُخزَّن أبداً. لو صار الفشل يُعاد كنجاح فارغ، لَبقي العمل بلا طاقم على هذا
 * الجهاز يوماً كاملاً بسبب عطل عابر — وهو أسوأ من ألا يظهر القسم.
 */
object CreditsEndpoint {

    private const val SITE = "https://cinematixnow.vercel.app"
    private const val TIMEOUT_MS = 4_000L
    private const val TAG = "CreditsEndpoint"

    /** ما يبقى صالحاً على الجهاز: الطاقم يتغيّر مع تعديل العمل، لا بين فتحتين. */
    private const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
    private const val EMPTY_TTL_MS = 24L * 60 * 60 * 1000
    private const val DIR = "cast"

    data class Member(val name: String, val character: String, val profilePath: String)

    /**
     * [cast] فارغة مع [failure] فارغ تعني «لا طاقم لهذا العمل» — يُخفى القسم.
     * و[failure] غير فارغ يعني أن الطلب نفسه فشل، ويُكتب في التشخيص بنصّه.
     */
    data class Outcome(val cast: List<Member>, val failure: String? = null, val cached: Boolean = false)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    /** ذاكرة الجلسة: التنقل بين الشاشات لا يعيد الطلب ولا يقرأ القرص */
    private val memory = HashMap<String, List<Member>>()

    /**
     * طاقم واحد للسطحين: طاقم العمل المحرَّر في اللوحة أولاً، ثم TMDB يكمل
     * الناقص.
     *
     * السبب: الشريط العلوي يقرأ `content.cast` من مستند العمل، والتبويب كان
     * يقرأ TMDB وحده — فمن أضافه صاحب الحساب يدوياً في اللوحة كان يظهر فوق
     * ولا يظهر في التبويب. المقارنة بالاسم بعد التطبيع، والاسم المكرَّر لا
     * يُضاف مرتين. الفشل لا يُخفي طاقم اللوحة: يُعرض ما نعرفه
     */
    fun merge(own: List<String>, remote: List<Member>): List<Member> {
        val out = ArrayList<Member>(own.size + remote.size)
        val seen = HashSet<String>()
        own.forEach { raw ->
            val name = raw.trim()
            if (name.isEmpty()) return@forEach
            if (seen.add(com.cinematixapp.app.utils.SearchUtils.normalize(name))) {
                out.add(Member(name = name, character = "", profilePath = ""))
            }
        }
        remote.forEach { member ->
            val key = com.cinematixapp.app.utils.SearchUtils.normalize(member.name)
            if (seen.add(key)) out.add(member)
        }
        return out
    }

    suspend fun castFor(context: Context, contentId: String): Outcome =
        withContext(Dispatchers.IO) {
            val id = contentId.trim()
            if (id.isEmpty()) return@withContext Outcome(emptyList())

            memory[id]?.let { return@withContext Outcome(it, cached = true) }

            val file = fileFor(context, id)
            readCache(file)?.let { cached ->
                memory[id] = cached
                return@withContext Outcome(cached, cached = true)
            }

            val fetched = fetch(id)
            when {
                fetched.failure != null -> {
                    // لا يُكتب فشل في الكاش: المحاولة القادمة تحاول من جديد
                    Diagnostics.cast = "فشل: ${fetched.failure}"
                    Diagnostics.note(TAG, "cast failed for $id: ${fetched.failure}")
                    Outcome(emptyList(), fetched.failure)
                }
                else -> {
                    memory[id] = fetched.cast
                    writeCache(file, fetched.cast)
                    Diagnostics.cast = if (fetched.cast.isEmpty()) {
                        "لا شيء ($id)"
                    } else {
                        "${fetched.cast.size} اسماً ($id)"
                    }
                    Outcome(fetched.cast)
                }
            }
        }

    private fun fetch(contentId: String): Outcome {
        val url = StringBuilder(SITE)
            .append("/api/credits?content=").append(Uri.encode(contentId))
            .toString()
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val why = runCatching { JSONObject(body).optString("error") }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                    return Outcome(emptyList(), "http ${response.code}${if (why != null) " $why" else ""}")
                }
                val json = JSONObject(body)
                if (!json.optBoolean("success", false)) {
                    return Outcome(emptyList(), "http ${response.code} ${json.optString("error").ifBlank { "unknown" }}")
                }
                val array = json.optJSONArray("cast") ?: JSONArray()
                val list = ArrayList<Member>(array.length())
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    if (name.isEmpty()) continue
                    list.add(
                        Member(
                            name = name,
                            character = item.optString("character").trim(),
                            profilePath = item.optString("profile_path").trim()
                        )
                    )
                }
                Outcome(list)
            }
        } catch (e: Exception) {
            Log.w(TAG, "cast failed: ${e.javaClass.simpleName}: ${e.message}")
            Outcome(emptyList(), "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    // ---------------------------------------------------------------- الكاش

    private fun fileFor(context: Context, contentId: String): File {
        val dir = File(context.cacheDir, DIR)
        if (!dir.exists()) dir.mkdirs()
        val safe = contentId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64)
        return File(dir, "$safe.json")
    }

    private fun readCache(file: File): List<Member>? {
        if (!file.exists()) return null
        return try {
            val json = JSONObject(file.readText())
            val at = json.optLong("at", 0L)
            val list = json.optJSONArray("cast") ?: return null
            val ttl = if (list.length() == 0) EMPTY_TTL_MS else CACHE_TTL_MS
            if (System.currentTimeMillis() - at > ttl) return null
            val out = ArrayList<Member>(list.length())
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val name = item.optString("n").trim()
                if (name.isEmpty()) continue
                out.add(Member(name, item.optString("c").trim(), item.optString("p").trim()))
            }
            out
        } catch (e: Exception) {
            Log.w(TAG, "cache read failed: ${e.message}")
            null
        }
    }

    private fun writeCache(file: File, cast: List<Member>) {
        try {
            val array = JSONArray()
            cast.forEach { member ->
                array.put(
                    JSONObject()
                        .put("n", member.name)
                        .put("c", member.character)
                        .put("p", member.profilePath)
                )
            }
            JSONObject()
                .put("at", System.currentTimeMillis())
                .put("cast", array)
                .toString()
                .let { file.writeText(it) }
        } catch (e: Exception) {
            Log.w(TAG, "cache write failed: ${e.message}")
        }
    }
}
