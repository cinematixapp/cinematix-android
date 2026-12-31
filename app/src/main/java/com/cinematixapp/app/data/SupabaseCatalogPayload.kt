package com.cinematixapp.app.data

import com.cinematixapp.app.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * حمولة الكتالوج من Supabase: صف واحد في `app_status`، طلب HTTP واحد.
 *
 * لماذا هنا: فايربيز بتقرأ كل مستند كقراءة محسوبة، والحد المجاني خلص فعلاً.
 * الصف الواحد يصل من Supabase في طلب واحد مهما كبر الكتالوج، وحدها المجاني
 * لا يحسب الطلبات.
 *
 * الشكل المقروء هو الشكل المكتوب فعلاً في المشروع:
 * `GET /rest/v1/app_status?id=eq.home_payload&select=data`
 * → `[{"data":{"cards":[...],"builtAtMs":...,"cardCount":629,"schemaVersion":1}}]`
 * ويُقبل أيضاً الكائن المفرد (Accept: application/vnd.pgrst.object+json) لأن
 * نفس الصف يمكن أن يصل بالشكلين.
 *
 * كل فشل يُرمى بـ[PayloadException] بنصّه الكامل، والقارئ في
 * [ContentRepository] يسجّله في لوحة التشخيص ثم ينتقل للمصدر التالي. لا شيء
 * يُبتلع هنا، ولا تُعاد حمولة نصف صالحة: نصف كتالوج يخفي محتوى بصمت.
 */
object SupabaseCatalogPayload {

    const val TABLE = "app_status"
    const val ROW_ID = "home_payload"

    // المهلة على الطلب كله: ١.٢ ميجابايت من الحمولة. الشبكة البطيئة تُترك
    // تأخذ وقتها، لكن الطلب المعلّق لا يحجب أول إطار بلا نهاية
    private const val CONNECT_TIMEOUT_MS = 6_000L
    // ١٫٢ ميجابايت على شبكة موبايل بطيئة: ١٥ ثانية كانت تقطع التحميل
    // فيُعلَن الفشل ويرى المستخدم شريط «قديم» بلا سبب
    private const val READ_TIMEOUT_MS = 30_000L
    private const val CALL_TIMEOUT_MS = 35_000L

    /** مشروع Supabase الخاص بالكتالوج. القيمة من local.properties عبر BuildConfig. */
    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')

    /** المفتاح المنشور (publishable): يُرسل مع كل تطبيق، والحماية من RLS. */
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    /**
     * فشل مقروء: النص يُعرض كما هو في لوحة التشخيص.
     *
     * [transient] يفصل عطلاً عارضاً (شبكة، مهلة، 5xx، جسم غير مفهوم) عن جواب
     * قاطع (404، رفض مخطط، عدد لا يطابق). العارض يُعاد بعد تراجع، والقاطع
     * يُنزل إلى المصدر التالي — والعكس هو ما كان يُسقط التطبيق على ٦٢٩ قراءة
     * بسبب فشل DNS واحد في الإقلاع البارد.
     */
    class PayloadException(
        message: String,
        val transient: Boolean = false,
        /**
         * الحمولة موجودة لكن بإصدار إسقاط آخر: هذه ليست «لا حمولة»، بل
         * «بانتظار إعادة بناء». تُفرَّق عن غيرها لأن السقوط إلى مستندات
         * المحتوى (١٠٫٩ ميجا) بسببها هو ما يجب ألا يحدث.
         */
        val schemaMismatch: Boolean = false
    ) : Exception(message)

    /** الحمولة كما تصل بعد التحقق: البطاقات ووقت بنائها وحجمها وزمنها. */
    data class Payload(
        val cards: List<ContentCard>,
        val builtAtMs: Long,
        val bytes: Int,
        val elapsedMs: Long,
        /** قديمة أو وقتها في المستقبل: تُخدَم، والواجهة تقول إنها لم تُحدَّث */
        val stale: Boolean = false
    )

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /**
     * قراءة الحمولة كاملة من الصف.
     *
     * [freshMs] عمر يُرفض بعده الصف (نبضة متوقفة)، و[clockSkewMs] تسامح
     * انحراف الساعة: وقت بناء في المستقبل بأكثر منه يُرفض.
     */
    fun fetch(freshMs: Long, clockSkewMs: Long): Payload {
        if (!isConfigured()) {
            throw PayloadException(
                "CATALOG_SUPABASE_URL / CATALOG_SUPABASE_KEY فارغان في BuildConfig"
            )
        }
        val target = "$baseUrl/rest/v1/$TABLE?id=eq.$ROW_ID&select=data"
        val started = System.currentTimeMillis()
        val body = get(target)
        val elapsed = System.currentTimeMillis() - started
        return parse(body, body.toByteArray(Charsets.UTF_8).size, elapsed, freshMs, clockSkewMs)
    }

    /**
     * فحص رخيص للاستطلاع: حقول ثلاثة وحدها، عشرات البايتات بدل ١.٢ ميجابايت.
     * يعيد `builtAtMs` أو 0 إذا لم يصل رقم.
     */
    fun probeBuiltAtMs(): Long {
        if (!isConfigured()) {
            throw PayloadException(
                "CATALOG_SUPABASE_URL / CATALOG_SUPABASE_KEY فارغان في BuildConfig"
            )
        }
        val target = "$baseUrl/rest/v1/$TABLE?id=eq.$ROW_ID&select=data-%3EbuiltAtMs"
        val body = get(target).trim()
        if (body.isEmpty()) throw PayloadException("probe: empty body")
        val array = try {
            JSONArray(body)
        } catch (e: Exception) {
            throw PayloadException("probe: not a JSON array: ${body.take(300)}")
        }
        if (array.length() != 1) {
            throw PayloadException("probe: expected 1 row, got ${array.length()}")
        }
        return array.getJSONObject(0).optLong("builtAtMs", 0L)
    }

    /** طلب GET واحد بالمفتاحين. كل خطأ شبكة أو HTTP يُرمى بنصّه. */
    private fun get(target: String): String {
        val request = Request.Builder()
            .url(target)
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .get()
            .build()
        try {
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    // 5xx و429 عارضة: الخادم موجود ويطلب إعادة المحاولة.
                    // 4xx الأخرى قاطعة: مفتاح مرفوض أو جدول غير موجود
                    val transient = response.code >= 500 || response.code == 429
                    throw PayloadException(httpFailure(response.code, body), transient)
                }
                return body
            }
        } catch (e: PayloadException) {
            throw e
        } catch (e: Exception) {
            // UnknownHostException وSocketTimeoutException وConnectException
            // كلها هنا: عارضة بلا استثناء
            throw PayloadException("${e.javaClass.name}: ${e.message}", transient = true)
        }
    }

    /**
     * نص فشل HTTP. الحالة التي تهم هنا: 404 PGRST205 تعني أن المشروع الذي
     * يشير إليه CATALOG_SUPABASE_URL لا يحمل جدول app_status — أي أنه مشروع
     * التعليقات لا مشروع الكتالوج. تُقال صراحةً بدل أن تُقرأ كخطأ شبكة.
     */
    private fun httpFailure(code: Int, body: String): String {
        val trimmed = body.trim()
        val hint = if (code == 404 && trimmed.contains("PGRST205")) {
            " — جدول app_status غير موجود في هذا المشروع: CATALOG_SUPABASE_URL يشير إلى مشروع آخر"
        } else {
            ""
        }
        return "HTTP $code$hint: ${trimmed.take(600)}"
    }

    /** التحقق الكامل من الصف: نفس قواعد مسار فايربيز، بنفس الترتيب. */
    private fun parse(
        body: String,
        bytes: Int,
        elapsedMs: Long,
        freshMs: Long,
        clockSkewMs: Long
    ): Payload {
        val text = body.trim()
        // جسم فارغ أو غير مفهوم عارض: بوابة شبكة أو وكيل، لا جواب عن الصف
        if (text.isEmpty()) throw PayloadException("empty response body", transient = true)

        val row: JSONObject = when (text[0]) {
            '[' -> {
                val array = try {
                    JSONArray(text)
                } catch (e: Exception) {
                    throw PayloadException("response is not a JSON array: ${text.take(300)}", transient = true)
                }
                if (array.length() != 1) {
                    throw PayloadException("expected exactly one row, got ${array.length()}")
                }
                array.getJSONObject(0)
            }
            '{' -> try {
                JSONObject(text)
            } catch (e: Exception) {
                throw PayloadException("response is not a JSON object: ${text.take(300)}", transient = true)
            }
            else -> throw PayloadException("response is not JSON: ${text.take(300)}", transient = true)
        }

        // مع select=data الحقل data هو الكائن؛ ومع select=* الصف نفسه يحمله
        val data = row.optJSONObject("data") ?: row

        val schemaVersion = data.optInt("schemaVersion", -1)
        if (schemaVersion != ContentCard.PROJECTION_VERSION) {
            throw PayloadException(
                "schemaVersion $schemaVersion != ${ContentCard.PROJECTION_VERSION}",
                schemaMismatch = true
            )
        }

        val builtAtMs = builtAtMsOf(data)
        if (builtAtMs <= 0L) {
            throw PayloadException("no builtAtMs and no parseable builtAt")
        }
        // العمر لا يُسقط الحمولة: كتالوج قديم أفضل من شاشة فارغة، والسقوط
        // إلى فايربيز المستنفد أسوأ من عرضه مع تنبيه «لم يُحدَّث». وكذلك
        // انحراف ساعة الجهاز: بطاقات صحيحة لا تُرفض لأن الوقت يبدو غريباً
        val now = System.currentTimeMillis()
        val stale = (now - builtAtMs) > freshMs || builtAtMs > now + clockSkewMs

        val cardsJson = data.optJSONArray("cards")
            ?: throw PayloadException(
                "row carries no cards array (partCount=${data.optInt("partCount", -1)}); " +
                    "أجزاء الحمولة في فايربيز لا هنا"
            )
        val cards = ArrayList<ContentCard>(cardsJson.length())
        for (index in 0 until cardsJson.length()) {
            val item = cardsJson.optJSONObject(index)
                ?: throw PayloadException("card #$index is not an object")
            val card = try {
                ContentCard.fromData("", toMap(item))
            } catch (e: Exception) {
                throw PayloadException(
                    "card #$index unreadable: ${e.javaClass.simpleName}: ${e.message}"
                )
            }
            if (card.v != ContentCard.PROJECTION_VERSION) {
                throw PayloadException(
                    "card ${card.id} carries v=${card.v}",
                    schemaMismatch = true
                )
            }
            cards.add(card)
        }
        if (cards.isEmpty()) throw PayloadException("cards array is empty")

        // العدد المعلن شرط لا معلومة: بطاقة تالفة في المنتصف تعطي كتالوجاً
        // ناقصاً يُقرأ بلا خطأ
        val declared = data.optInt("cardCount", -1)
        if (declared != cards.size) {
            throw PayloadException("cardCount $declared != ${cards.size} cards present")
        }

        return Payload(
            cards = cards,
            builtAtMs = builtAtMs,
            bytes = bytes,
            elapsedMs = elapsedMs,
            stale = stale
        )
    }

    /** builtAtMs الرقمي أولاً، ثم builtAt النصّي (ISO) كبديل. */
    fun builtAtMsOf(data: JSONObject): Long {
        val direct = data.optLong("builtAtMs", 0L)
        if (direct > 0L) return direct
        return parseIsoMillis(data.optString("builtAt", ""))
    }

    /** نص ISO 8601 إلى مللي ثانية، أو 0. الصيغ التي يكتبها خط الأنابيب. */
    fun parseIsoMillis(text: String): Long {
        val value = text.trim()
        if (value.isEmpty()) return 0L
        val patterns = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = format.parse(value) ?: continue
                return parsed.time
            } catch (_: Exception) {
                // الصيغة التالية
            }
        }
        return 0L
    }

    /** JSONObject إلى خريطة يفهمها [ContentCard.fromData] بلا وسيط آخر. */
    private fun toMap(json: JSONObject): Map<String, Any?> {
        val map = LinkedHashMap<String, Any?>(json.length())
        for (key in json.keys()) {
            map[key] = toValue(json.opt(key))
        }
        return map
    }

    private fun toValue(value: Any?): Any? = when {
        value == null || value === JSONObject.NULL -> null
        value is JSONObject -> toMap(value)
        value is JSONArray -> (0 until value.length()).map { toValue(value.opt(it)) }
        else -> value
    }
}
