package com.cinematixapp.app.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * روابط يوتيوب تُشغَّل في مشغل التطبيق نفسه: نطلب من InnerTube (واجهة يوتيوب
 * الداخلية) ردّ المشغّل بأنفسنا، ونقرأ منه روابط البث، ثم يمرّرها المشغل إلى
 * ExoPlayer كما يمرّر أي رابط mp4.
 *
 * لماذا لا مكتبة جاهزة: NewPipeExtractor يكلّم يوتيوب بعميل visionOS وحده،
 * ويوتيوب يردّه بـLOGIN_REQUIRED «سجّل دخولك لتأكيد إنك مش بوت» على شبكات
 * كثيرة، ولا بديل في المكتبة. الطريقة هنا منقولة من تطبيق الكاروان الذي يعمل
 * على جهاز المستخدم نفسه: طلبان بالتوازي، ANDROID_VR وANDROID، وأول ردّ فيه
 * روابط يفوز. لا مفتاح API، ولا visitorData، ولا po_token، ولا فكّ توقيع:
 * هذان العميلان يُعيدان `url` صريحاً، وما جاء بـ`signatureCipher` يُهمَل لأن
 * تشغيله يحتاج فكّ تشفير لا نملكه، والرابط المكسور أسوأ من الغائب.
 *
 * الثمن معروف ومقبول: يوتيوب يغيّر عميله من وقت لآخر، وحين يتوقف أحد العميلين
 * يبقى الآخر. وكل فشل يُسجَّل بسطر يحمل السبب ويُعرض على البطاقة.
 */
object YouTubeStreams {

    private const val TAG = "YouTubeStreams"

    private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val TOTAL_WAIT_MS = 20_000L

    /** مهلة كل نداء على حدة: محاولة تعلّقت لا تستهلك مهلة الأخريات */
    private const val ATTEMPT_TIMEOUT_MS = 8_000L

    /** وكيل سطح المكتب لصفحة المشاهدة وحدها: يوتيوب يخدمها بصفحة كاملة له وحده. */
    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/96.0.4664.18 Safari/537.36"

    /** كوكيز البداية لصفحة المشاهدة، كما يفعل youtube_explode. */
    private const val WATCH_COOKIES = "PREF=hl=en&tz=UTC; SOCS=CAI; GPS=1"

    /** وقفة قصيرة قبل إعادة المحاولة الواحدة عند قطع الاتصال */
    private const val RETRY_PAUSE_MS = 400L

    /**
     * جودة واحدة متاحة لهذا الفيديو.
     *
     * ‎videoUrl صورة دائماً. وإن وُجد [audioUrl] فالصورة بلا صوت وتُدمج معه في
     * المشغل؛ و[muxedUrl] هو الرابط المدمج الذي يعمل وحده حين لا يوجد زوج منفصل.
     */
    data class QualityOption(
        val height: Int,
        val videoUrl: String,
        val audioUrl: String?,
        val muxedUrl: String?
    ) {
        // الفارغ يعني "تلقائي": الشاشة تقرأ نصوصها من الموارد
        val label: String get() = if (height > 0) "${height}p" else ""
    }

    /** ترجمة واحدة من الترجمات التي يعرضها الفيديو نفسه. */
    data class SubtitleOption(
        val languageTag: String,
        val label: String,
        val url: String,
        val auto: Boolean
    )

    /**
     * هوية العميل الذي جلب الرابط فعلاً. تسافر مع النتيجة ولا تُقرأ من ثابت في
     * الوحدة: الفائز يختلف من فيديو لآخر لأن الطلبين يتسابقان، والرابط موقّع
     * للعميل الذي طلبه. تشغيله بهوية أخرى يُردّ.
     */
    data class StreamIdentity(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String
    )

    data class Resolved(
        val options: List<QualityOption>,
        val subtitles: List<SubtitleOption>,
        val identity: StreamIdentity,
        // أكبر صورة مصغّرة من الردّ، أو null إن لم يحمل الردّ صورة
        val thumbnailUrl: String?,
        // المدمج: رابط واحد فيه الصورة والصوت، وهو الافتراضي. منفصل عن القائمة
        // لأن القائمة تُفهرس بالارتفاع، وللمدمج ارتفاع قد يحمل زوجاً أيضاً
        val muxed: QualityOption?,
        // من فاز وبماذا: يظهر تحت أي عطل تشغيل، فيُعرف أردء ردّ أم لا مدمج
        val resolvedWith: String
    )

    /** عميل يوتيوب: هوية الطلب كما يعرّفها التطبيق الرسمي لنفسه. */
    private data class YtClient(
        val name: String,
        val number: String,
        val version: String,
        val userAgent: String,
        val extra: Map<String, Any>
    )

    /** محاولة واحدة: عميل، وطريقة طلب، واسم يظهر في رسالة الفشل. */
    private data class Attempt(
        val label: String,
        val client: YtClient,
        val watchPage: Boolean = false
    )

    /** ما يعود من محاولة، مع العميل الذي أرسلها وسبب الفشل إن فشلت. */
    private data class PlayerResult(
        val client: YtClient,
        val label: String = client.name,
        val muxed: List<RawStream> = emptyList(),
        val videoOnly: List<RawStream> = emptyList(),
        val audioOnly: List<RawStream> = emptyList(),
        val subtitles: List<SubtitleOption> = emptyList(),
        val thumbnail: String? = null,
        val error: String? = null
    ) {
        // لا نُدمج: الفائز هو من أعاد مساراً مدمجاً واحداً. الزوج المنفصل هو
        // الشكل الذي يرفضه googlevideo لهذين العميلين
        val hasStreams: Boolean get() = muxed.isNotEmpty()

        /** يضيف زمن المحاولة إلى سبب الفشل: هل تعلّقت أم رُدّت؟ */
        fun timed(startedAt: Long): PlayerResult =
            if (error == null) this
            else copy(error = "$error (after ${System.currentTimeMillis() - startedAt}ms)")
    }

    private data class RawStream(
        val height: Int,
        val url: String,
        val mimeType: String,
        val bitrate: Int
    )

    private val androidVr = YtClient(
        name = "ANDROID_VR",
        number = "28",
        version = "1.60.19",
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.60.19 " +
            "(Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        extra = mapOf(
            "deviceMake" to "Oculus",
            "deviceModel" to "Quest 3",
            "osName" to "Android",
            "osVersion" to "12L",
            "androidSdkVersion" to 32
        )
    )

    private val androidClient = YtClient(
        name = "ANDROID",
        number = "3",
        version = "20.10.38",
        userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
        extra = mapOf(
            "osName" to "Android",
            "osVersion" to "14",
            "androidSdkVersion" to 34
        )
    )

    // ثلاث محاولات بالتوازي: عميلان مباشران، والثالثة صفحة المشاهدة التي تعطي
    // هوية زائر وطابع توقيع، وهي التي ينجح بها youtube_explode على الشبكات
    // التي يردّ فيها يوتيوب العميلين المباشرين بفحص «تأكيد إنك مش بوت»
    private val attempts = listOf(
        Attempt("ANDROID_VR", androidVr),
        Attempt("ANDROID", androidClient),
        Attempt("WATCH_PAGE", androidClient, watchPage = true)
    )

    /** هل هذا الرابط صفحة يوتيوب (لا ملف فيديو)؟ */
    fun isYouTube(url: String?): Boolean {
        val value = url?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return value.contains("youtube.com/watch") ||
            value.contains("youtu.be/") ||
            value.contains("youtube.com/shorts/") ||
            value.contains("youtube.com/embed/") ||
            value.contains("youtube.com/live/") ||
            value.contains("youtube.com/v/") ||
            value.contains("youtube-nocookie.com/embed/") ||
            value.contains("music.youtube.com/watch")
    }

    /** معرّف الفيديو من أي صيغة رابط يوتيوب معروفة، أو null لرابط غائب أو فارغ. */
    fun videoId(url: String?): String? {
        val value = url?.trim().orEmpty()
        if (value.isEmpty()) return null
        val patterns = listOf(
            Regex("[?&]v=([A-Za-z0-9_-]{11})"),
            Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("/shorts/([A-Za-z0-9_-]{11})"),
            Regex("/embed/([A-Za-z0-9_-]{11})"),
            Regex("/live/([A-Za-z0-9_-]{11})"),
            Regex("/v/([A-Za-z0-9_-]{11})")
        )
        patterns.forEach { pattern ->
            pattern.find(value)?.let { return it.groupValues[1] }
        }
        return null
    }

    /**
     * يقرأ الفيديو مرة واحدة ويُعيد كل ما يحتاجه المشغل: الجودات المتاحة فعلاً
     * لهذا الفيديو، والترجمات العربية والإنجليزية إن وُجدت.
     *
     * يرمي استثناءً يحمل سبب كل عميل عند الفشل؛ المستدعي يعرضه على البطاقة
     * ويسجّله. لا يُنادى من الخيط الرئيسي.
     */
    suspend fun resolve(rawUrl: String): Resolved? = withContext(Dispatchers.IO) {
        if (!isYouTube(rawUrl)) return@withContext null
        val id = videoId(rawUrl) ?: throw IOException("bad-youtube-url: ${rawUrl.take(80)}")

        // المحاولات الثلاث معاً، والفائز أول من ينتهي بمسارات صالحة لا أول من
        // ننتظره. CompletionService يُعيد النتائج بترتيب انتهائها: لو تعلّقت
        // واحدة فلا تقف الأخريات في طابور خلفها، والشاشة لا تنتظر المهلة كلها
        val pool = Executors.newFixedThreadPool(attempts.size)
        val results = ArrayList<PlayerResult>(attempts.size)
        try {
            val completion = ExecutorCompletionService<PlayerResult>(pool)
            attempts.forEach { attempt ->
                completion.submit(
                    Callable {
                        val first = runAttempt(id, attempt)
                        if (!first.isConnectionReset()) {
                            first
                        } else {
                            // القطع قد يكون عابراً: محاولة واحدة أخرى بعد وقفة قصيرة
                            Log.w(TAG, "${attempt.label} connection reset, retrying once")
                            try {
                                Thread.sleep(RETRY_PAUSE_MS)
                            } catch (e: InterruptedException) {
                                Thread.currentThread().interrupt()
                            }
                            runAttempt(id, attempt)
                        }
                    }
                )
            }
            val deadline = System.currentTimeMillis() + TOTAL_WAIT_MS

            var winner: PlayerResult? = null
            var done = 0
            while (done < attempts.size && winner == null) {
                val left = deadline - System.currentTimeMillis()
                if (left <= 0) break
                val result = awaitOne(completion, left) ?: break
                done++
                results.add(result)
                if (result.hasStreams) winner = result
            }

            // ترجمات من الردّين: لا ننتظر الثاني ولو ميلي ثانية. ما وصل منه
            // قبل أن يستقرّ الفائز يُدمج، وما لم يصل يُترك، فلا يدفع الفتح
            // ثمناً من أجل ترجمة يحملها الردّ الفائز عادةً مثلها
            while (done < attempts.size) {
                val ready = awaitReady(completion) ?: break
                done++
                results.add(ready)
            }

            val win = winner ?: run {
                val reasons = reasonsFor(results)
                val degraded = results.any { it.error?.contains("no-progressive") == true }
                throw IOException(
                    if (degraded) "no single-file stream returned: $reasons" else "no-streams: $reasons"
                )
            }

            Log.d(
                TAG,
                "streams from ${win.label}: muxed=${win.muxed.size} " +
                    "video=${win.videoOnly.size} audio=${win.audioOnly.size} subs=${win.subtitles.size}"
            )

            val options = buildOptions(win)
            if (options.isEmpty()) throw IOException("no-playable-stream")

            val identity = StreamIdentity(win.client.name, win.client.version, win.client.userAgent)
            val thumbnail = win.thumbnail ?: results.firstNotNullOfOrNull { it.thumbnail }
            val summary = "${win.label}: muxed=${win.muxed.size} video=${win.videoOnly.size} " +
                "audio=${win.audioOnly.size}"
            Resolved(options, mergeSubtitles(results), identity, thumbnail, muxedOption(win), summary)
        } finally {
            pool.shutdownNow()
        }
    }

    /** نتيجة واحدة جاهزة من أيّهما سبق، أو null إذا انقضى الوقت قبلها. */
    private fun awaitOne(
        completion: ExecutorCompletionService<PlayerResult>,
        waitMs: Long
    ): PlayerResult? = try {
        completion.poll(waitMs, TimeUnit.MILLISECONDS)?.get()
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    } catch (e: Exception) {
        null
    }

    /** نتيجة جاهزة الآن إن وُجدت، وnull فوراً إن لم تكن: لا انتظار إطلاقاً. */
    private fun awaitReady(completion: ExecutorCompletionService<PlayerResult>): PlayerResult? = try {
        completion.poll()?.get()
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        null
    } catch (e: Exception) {
        null
    }

    /** سبب كل محاولة لرسالة الفشل: خطؤها، أو فراغها، أو انقضاء الوقت قبل ردّها. */
    private fun reasonsFor(results: List<PlayerResult>): String {
        val byLabel = results.associateBy { it.label }
        return attempts.joinToString(" | ") { attempt ->
            val result = byLabel[attempt.label]
            if (result == null) {
                "${attempt.label}: timeout after ${TOTAL_WAIT_MS}ms"
            } else {
                result.error ?: "${attempt.label}: empty"
            }
        }
    }

    /** ترجمات كل الردود: واحدة لكل لغة، واليدوية قبل المولّدة آلياً. */
    private fun mergeSubtitles(results: List<PlayerResult>): List<SubtitleOption> =
        results.flatMap { it.subtitles }
            .groupBy { it.languageTag }
            .map { (_, list) -> list.firstOrNull { !it.auto } ?: list.first() }
            .sortedBy { it.languageTag }

    /** أعلى مدمج متاح: رابط واحد فيه الصورة والصوت، أو null إن لم يحمل الردّ مدمجاً. */
    private fun muxedOption(result: PlayerResult): QualityOption? {
        val stream = result.muxed.firstOrNull() ?: return null
        return QualityOption(height = stream.height, videoUrl = stream.url, audioUrl = null, muxedUrl = stream.url)
    }

    /**
     * يبني قائمة الجودات: زوج منفصل (صورة + صوت) لكل ارتفاع يوفره الفيديو،
     * ثم المدمج لما لم يغطّه زوج. لا رقم ثابت ولا جودة غير موجودة.
     */
    private fun buildOptions(result: PlayerResult): List<QualityOption> {
        // readAudio رتّب: mp4 (AAC) قبل غيره، ثم الأعلى معدّل بت. أول عنصر هو
        // المقصود؛ maxByOrNull على معدّل البت وحده كان يتجاوز ذلك الترتيب
        val audio = result.audioOnly.firstOrNull()
        val options = LinkedHashMap<Int, QualityOption>()

        if (audio != null) {
            result.videoOnly.forEach { video ->
                if (video.height > 0 && !options.containsKey(video.height)) {
                    options[video.height] = QualityOption(
                        height = video.height,
                        videoUrl = video.url,
                        audioUrl = audio.url,
                        muxedUrl = null
                    )
                }
            }
        }
        result.muxed.forEach { stream ->
            if (!options.containsKey(stream.height)) {
                options[stream.height] = QualityOption(
                    height = stream.height,
                    videoUrl = stream.url,
                    audioUrl = null,
                    muxedUrl = stream.url
                )
            }
        }
        return options.values.sortedByDescending { it.height }
    }

    /** ردّ خام من نداء HTTP واحد. */
    private data class HttpReply(val code: Int, val body: String, val setCookies: List<String>)

    /**
     * ‎HttpURLConnection وحده، لا OkHttp: HTTP/1.1، بلا تفاوض HTTP/2، بلا
     * تجميع اتصالات، وبلا ضغط تلقائي. نفس طبقة عميل الكاروان، والرؤوس هي
     * الرؤوس فقط، والاتصال يُغلق بعد كل نداء
     */
    private fun httpGet(url: String, headers: Map<String, String>): HttpReply {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = ATTEMPT_TIMEOUT_MS.toInt()
            readTimeout = ATTEMPT_TIMEOUT_MS.toInt()
            instanceFollowRedirects = true
            useCaches = false
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        return try {
            readReply(conn)
        } finally {
            conn.disconnect()
        }
    }

    /** نفس الطبقة، مع جسم JSON وطول صريح. */
    private fun httpPost(url: String, headers: Map<String, String>, body: String): HttpReply {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = ATTEMPT_TIMEOUT_MS.toInt()
            readTimeout = ATTEMPT_TIMEOUT_MS.toInt()
            instanceFollowRedirects = true
            useCaches = false
            doOutput = true
            setFixedLengthStreamingMode(bytes.size)
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
        }
        return try {
            conn.outputStream.use { it.write(bytes) }
            readReply(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun readReply(conn: HttpURLConnection): HttpReply {
        val code = conn.responseCode
        // ‎errorStream لا inputStream عند 4xx: قراءة inputStream هناك ترمي
        // FileNotFoundException فتُخفي رمز الردّ الحقيقي
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = try {
            stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        } catch (e: IOException) {
            // جسم غير قابل للقراءة لا يُسقط الردّ نفسه: الرمز هو المهم
            ""
        }
        val setCookies = conn.headerFields.entries
            .filter { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            .flatMap { it.value.orEmpty() }
        return HttpReply(code, text, setCookies)
    }

    /** محاولة واحدة، بالمسار الذي تحدّده. */
    private fun runAttempt(videoId: String, attempt: Attempt): PlayerResult =
        if (attempt.watchPage) watchPageCall(videoId, attempt) else playerCall(videoId, attempt)

    /** قطع اتصال، لا رفض: يُعاد مرة واحدة قبل أن يُعدّ فشلاً. */
    private fun PlayerResult.isConnectionReset(): Boolean {
        val text = error ?: return false
        return text.contains("Connection reset", ignoreCase = true) ||
            text.contains("ECONNRESET", ignoreCase = true) ||
            text.contains("Broken pipe", ignoreCase = true) ||
            text.contains("unexpected end of stream", ignoreCase = true)
    }

    /**
     * طلب InnerTube واحد. يُعيد ما في الردّ أو سبب فشله.
     *
     * ‎visitorData وcookies وsts تُرسل فقط في محاولة صفحة المشاهدة: هي التي
     * تحمل هوية زائر وطابع توقيع، وهي ما يفعله youtube_explode فوق الطلب العاري
     */
    private fun playerCall(
        videoId: String,
        attempt: Attempt,
        visitorData: String? = null,
        cookie: String? = null,
        signatureTimestamp: Int? = null
    ): PlayerResult {
        val client = attempt.client
        val started = System.currentTimeMillis()
        return try {
            val clientContext = JSONObject()
                .put("clientName", client.name)
                .put("clientVersion", client.version)
                .put("hl", "en")
                .put("gl", "US")
            client.extra.forEach { (key, value) -> clientContext.put(key, value) }

            val body = JSONObject()
                .put("videoId", videoId)
                .put("contentCheckOk", true)
                .put("racyCheckOk", true)
                .put("context", JSONObject().put("client", clientContext))

            // ‎youtube_explode يرسل الطابع رقماً لا نصاً
            if (signatureTimestamp != null) {
                body.put(
                    "playbackContext",
                    JSONObject().put(
                        "contentPlaybackContext",
                        JSONObject()
                            .put("html5Preference", "HTML5_PREF_WANTS")
                            .put("signatureTimestamp", signatureTimestamp)
                    )
                )
            }

            val headers = LinkedHashMap<String, String>()
            headers["content-type"] = "application/json"
            headers["user-agent"] = client.userAgent
            headers["x-youtube-client-name"] = client.number
            headers["x-youtube-client-version"] = client.version
            // رأسان متصفحان على عميل يدّعي أنه جهاز VR: تناقض هو ما يبحث عنه
            // فحص البوت. الكاروان لا يرسلهما في طلبه المباشر، فلا نرسلهما إلا
            // في مسار صفحة المشاهدة الذي هو مسار مكتبة
            if (attempt.watchPage) {
                headers["origin"] = "https://www.youtube.com"
                headers["sec-fetch-mode"] = "navigate"
            }
            if (!visitorData.isNullOrEmpty()) headers["x-goog-visitor-id"] = visitorData
            if (!cookie.isNullOrEmpty()) headers["cookie"] = cookie

            val reply = httpPost(PLAYER_URL, headers, body.toString())
            if (reply.code !in 200..299) {
                PlayerResult(attempt.client, attempt.label, error = "${attempt.label}: HTTP ${reply.code} ${reply.body.take(120)}")
                    .timed(started)
            } else {
                readResponse(attempt, reply.body).timed(started)
            }
        } catch (e: Exception) {
            Log.w(TAG, "${attempt.label} player call failed: ${e.javaClass.name}: ${e.message}")
            PlayerResult(client, attempt.label, error = "${attempt.label}: ${e.javaClass.simpleName}: ${e.message}")
                .timed(started)
        }
    }

    /**
     * محاولة youtube_explode: صفحة المشاهدة أولاً، فهي تعطي كوكيز وهوية زائر
     * (visitorData) وطابع توقيع (STS)، ثم طلب المشغّل بهذه الثلاثة. بلا واحدة
     * منها لا يُرسل طلب ناقص: تُعدّ المحاولة فاشلة بسببها
     */
    private fun watchPageCall(videoId: String, attempt: Attempt): PlayerResult {
        val label = attempt.label
        val started = System.currentTimeMillis()
        return try {
            // الكوكيز صريحة هنا وحدها، ولا وعاء يحملها من طلب إلى آخر
            val reply = httpGet(
                "https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1&hl=en",
                mapOf(
                    "user-agent" to DESKTOP_USER_AGENT,
                    "accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    "accept-language" to "en-us,en;q=0.5",
                    "sec-fetch-mode" to "navigate",
                    "cookie" to WATCH_COOKIES
                )
            )
            run {
                if (reply.code !in 200..299) {
                    return PlayerResult(attempt.client, label, error = "$label: watch-page HTTP ${reply.code}").timed(started)
                }
                val html = reply.body
                if (html.isEmpty()) {
                    return PlayerResult(attempt.client, label, error = "$label: watch-page empty").timed(started)
                }
                // كوكيز الصفحة تُضمّ إلى البذور وتُرسل مع طلب المشغّل صريحة
                val cookies = mergeCookies(WATCH_COOKIES, reply.setCookies)
                val visitor = ytcfgValue(html, "VISITOR_DATA")
                val sts = ytcfgNumber(html, "STS")
                val pageVersion = ytcfgValue(html, "INNERTUBE_CLIENT_VERSION")
                if (visitor.isNullOrEmpty() || sts == null || pageVersion.isNullOrEmpty()) {
                    val missing = buildList {
                        if (visitor.isNullOrEmpty()) add("visitorData")
                        if (sts == null) add("STS")
                        if (pageVersion.isNullOrEmpty()) add("INNERTUBE_CLIENT_VERSION")
                    }
                    return PlayerResult(
                        attempt.client,
                        label,
                        error = "$label: watch-page no-ytcfg (missing ${missing.joinToString("+")})"
                    ).timed(started)
                }
                // هوية الزائر أصدرتها جلسة ويب، فتُقرن بالعميل WEB نفسه، ونسخته
                // من الصفحة لا من ثابت عندنا: زائر ويب مع عميل أندرويد قرانٌ خاطئ
                val webClient = YtClient(
                    name = "WEB",
                    number = "1",
                    version = pageVersion,
                    userAgent = DESKTOP_USER_AGENT,
                    extra = emptyMap()
                )
                playerCall(videoId, Attempt(label, webClient, watchPage = true), visitor, cookies, sts)
            }
        } catch (e: Exception) {
            Log.w(TAG, "$label watch page failed: ${e.javaClass.name}: ${e.message}")
            PlayerResult(attempt.client, label, error = "$label: ${e.javaClass.simpleName}: ${e.message}")
                .timed(started)
        }
    }

    /** كوكيز الصفحة: البذور، ثم ما ضبطه الردّ، والأخير يفوز عند التكرار. */
    private fun mergeCookies(base: String, setCookies: List<String>): String {
        val jar = LinkedHashMap<String, String>()
        (base.split(';') + setCookies.map { it.substringBefore(';') }).forEach { raw ->
            val pair = raw.trim()
            val eq = pair.indexOf('=')
            if (eq > 0) jar[pair.substring(0, eq)] = pair.substring(eq + 1)
        }
        return jar.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /** قيمة نصية من ‎ytcfg.set({...}) في صفحة المشاهدة. */
    private fun ytcfgValue(html: String, key: String): String? =
        Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)

    /** قيمة رقمية من ‎ytcfg.set({...})، مثل STS. */
    private fun ytcfgNumber(html: String, key: String): Int? =
        Regex("\"$key\"\\s*:\\s*\"?(\\d+)\"?").find(html)?.groupValues?.getOrNull(1)?.toIntOrNull()

    /** يقرأ ردّ المشغّل: الحالة، ثم المسارات، ثم الترجمات. */
    private fun readResponse(attempt: Attempt, text: String): PlayerResult {
        val json = JSONObject(text)
        val status = json.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        if (status != "OK") {
            val reason = json.optJSONObject("playabilityStatus")?.optString("reason").orEmpty()
            return PlayerResult(attempt.client, attempt.label, error = "${attempt.label}: $status $reason")
        }

        val streaming = json.optJSONObject("streamingData")
        val muxed = readMuxed(streaming?.optJSONArray("formats"))
        val videoOnly = readVideoOnly(streaming?.optJSONArray("adaptiveFormats"))
        val audioOnly = readAudio(streaming?.optJSONArray("adaptiveFormats"))

        // بلا مدمج لا نُدمج: فشل صريح الآن أفضل من 403 بعد أربع ثوانٍ، ومحاولة
        // أخرى قد تعيد المسار المدمج
        if (muxed.isEmpty()) {
            return PlayerResult(
                attempt.client,
                attempt.label,
                error = "${attempt.label}: no-progressive (videoOnly=${videoOnly.size} audioOnly=${audioOnly.size})"
            )
        }

        return PlayerResult(
            client = attempt.client,
            label = attempt.label,
            muxed = muxed,
            videoOnly = videoOnly,
            audioOnly = audioOnly,
            subtitles = readSubtitles(json),
            thumbnail = readThumbnail(json)
        )
    }

    /** أكبر صورة مصغّرة في الردّ (‎videoDetails.thumbnail.thumbnails)، أو null. */
    private fun readThumbnail(json: JSONObject): String? {
        val list = json.optJSONObject("videoDetails")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
            ?: return null
        var best: String? = null
        var bestArea = -1
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val url = item.optString("url", "")
            if (url.isEmpty()) continue
            val area = item.optInt("width", 0) * item.optInt("height", 0)
            if (area >= bestArea) {
                bestArea = area
                best = url
            }
        }
        return best
    }

    /** المدمج: صورة وصوت في رابط واحد. ما جاء بـsignatureCipher يُهمل. */
    private fun readMuxed(array: JSONArray?): List<RawStream> {
        if (array == null) return emptyList()
        val out = ArrayList<RawStream>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url", "")
            if (url.isEmpty()) continue
            val mime = item.optString("mimeType", "")
            if (!mime.startsWith("video/")) continue
            out.add(
                RawStream(
                    height = item.optInt("height", 0),
                    url = url,
                    mimeType = mime,
                    bitrate = item.optInt("bitrate", 0)
                )
            )
        }
        return out.sortedByDescending { it.height }
    }

    /**
     * صورة بلا صوت: تُدمج مع مسار صوتي في المشغل.
     *
     * ‎mp4 (avc1) وحده: هو ما يفكّه كل جهاز بثبات، وسقفه عند يوتيوب 1080p.
     * صيغ VP9/AV1 في webm تُستبعد لأن بعض الأجهزة لا تفكّها، وفشل التفكيك
     * يُسقط المشاهدة كلها لا الجودة وحدها.
     */
    private fun readVideoOnly(array: JSONArray?): List<RawStream> {
        if (array == null) return emptyList()
        val out = ArrayList<RawStream>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url", "")
            if (url.isEmpty()) continue
            val mime = item.optString("mimeType", "")
            if (!mime.startsWith("video/")) continue
            if (!mime.contains("mp4")) continue
            out.add(
                RawStream(
                    height = item.optInt("height", 0),
                    url = url,
                    mimeType = mime,
                    bitrate = item.optInt("bitrate", 0)
                )
            )
        }
        return out.sortedByDescending { it.height }
    }

    /** مسارات الصوت وحدها، الأعلى معدّل بت أولاً، وmp4 قبل غيره عند التساوي. */
    private fun readAudio(array: JSONArray?): List<RawStream> {
        if (array == null) return emptyList()
        val out = ArrayList<RawStream>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val url = item.optString("url", "")
            if (url.isEmpty()) continue
            val mime = item.optString("mimeType", "")
            if (!mime.startsWith("audio/")) continue
            out.add(RawStream(height = 0, url = url, mimeType = mime, bitrate = item.optInt("bitrate", 0)))
        }
        return out.sortedWith(compareBy<RawStream>({ if (it.mimeType.contains("mp4")) 0 else 1 }, { -it.bitrate }))
    }

    /**
     * الترجمات: العربية والإنجليزية فقط، اليدوية قبل المولّدة آلياً، ورابط كل
     * ترجمة بصيغة ttml لأنها التي يفكّها المشغل ولأن يوتيوب لا يخدم srt.
     */
    private fun readSubtitles(json: JSONObject): List<SubtitleOption> {
        val tracks = json.optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks")
            ?: return emptyList()

        val found = ArrayList<SubtitleOption>(tracks.length())
        for (i in 0 until tracks.length()) {
            val track = tracks.optJSONObject(i) ?: continue
            val code = track.optString("languageCode", "").lowercase()
            val language = when {
                code.startsWith("ar") -> "ar"
                code.startsWith("en") -> "en"
                else -> continue
            }
            val baseUrl = track.optString("baseUrl", "")
            if (baseUrl.isEmpty()) continue
            val auto = track.optString("vssId", "").startsWith("a.")
            // نستبدل fmt بأمان: نحذف الموجود ثم نضيف ttml، فلا يبقى "?&" ولا "&&"
            val mark = baseUrl.indexOf('?')
            val path = if (mark >= 0) baseUrl.substring(0, mark) else baseUrl
            val kept = if (mark >= 0) {
                baseUrl.substring(mark + 1).split('&').filter { it.isNotEmpty() && !it.startsWith("fmt=") }
            } else {
                emptyList()
            }
            val url = if (kept.isEmpty()) "$path?fmt=ttml" else "$path?" + kept.joinToString("&") + "&fmt=ttml"
            found.add(
                SubtitleOption(
                    languageTag = language,
                    label = when (language) {
                        "ar" -> if (auto) "العربية (تلقائي)" else "العربية"
                        else -> if (auto) "English (auto)" else "English"
                    },
                    url = url,
                    auto = auto
                )
            )
        }
        return found
            .groupBy { it.languageTag }
            .map { (_, list) -> list.firstOrNull { !it.auto } ?: list.first() }
            .sortedBy { it.languageTag }
    }

    /**
     * يسمّي عطل protobuf صراحةً إن كان هو السبب. بقي من زمن المكتبة السابقة،
     * ولا يضرّ: يسمّي أي NoClassDefFoundError بنوعه ورسالته.
     */
    fun protobufDiagnosis(error: Throwable): String? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 8) {
            val type = current.javaClass.name
            val message = current.message.orEmpty()
            if (type.startsWith("com.google.protobuf.") ||
                type == "java.lang.NoClassDefFoundError" ||
                type == "java.lang.NoSuchMethodError" ||
                type == "java.lang.NoSuchFieldError" ||
                message.contains("protobuf", ignoreCase = true) ||
                message.contains("DescriptorProtos", ignoreCase = true)
            ) {
                return "$type: ${message.take(160)}"
            }
            current = current.cause
            depth++
        }
        return null
    }
}
