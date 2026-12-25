package com.cinematixapp.app.data

import android.util.Log
import com.cinematixapp.app.network.PlayerNetworkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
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

    private val JSON_TYPE = "application/json".toMediaType()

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
        val label: String get() = if (height > 0) "${height}p" else "تلقائي"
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
        val identity: StreamIdentity
    )

    /** عميل يوتيوب: هوية الطلب كما يعرّفها التطبيق الرسمي لنفسه. */
    private data class YtClient(
        val name: String,
        val number: String,
        val version: String,
        val userAgent: String,
        val extra: Map<String, Any>
    )

    /** ما يعود من طلب واحد، مع العميل الذي أرسله وسبب الفشل إن فشل. */
    private data class PlayerResult(
        val client: YtClient,
        val muxed: List<RawStream> = emptyList(),
        val videoOnly: List<RawStream> = emptyList(),
        val audioOnly: List<RawStream> = emptyList(),
        val subtitles: List<SubtitleOption> = emptyList(),
        val error: String? = null
    ) {
        val clientName: String get() = client.name
        val hasStreams: Boolean get() = muxed.isNotEmpty() || videoOnly.isNotEmpty()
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

    private val clients = listOf(androidVr, androidClient)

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

    /** معرّف الفيديو من أي صيغة رابط يوتيوب معروفة. */
    fun videoId(url: String): String? {
        val value = url.trim()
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

        // الطلبان معاً، والفائز أول من ينتهي بمسارات صالحة لا أول من ننتظره.
        // CompletionService يُعيد النتائج بترتيب انتهائها: لو تعلّق أحدهما
        // فلا يقف الآخر في طابور خلفه، والشاشة لا تنتظر المهلة كلها
        val pool = Executors.newFixedThreadPool(2)
        val results = ArrayList<PlayerResult>(2)
        try {
            val completion = ExecutorCompletionService<PlayerResult>(pool)
            clients.forEach { client -> completion.submit(Callable { playerCall(id, client) }) }
            val deadline = System.currentTimeMillis() + TOTAL_WAIT_MS

            var winner: PlayerResult? = null
            var done = 0
            while (done < clients.size && winner == null) {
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
            while (done < clients.size) {
                val ready = awaitReady(completion) ?: break
                done++
                results.add(ready)
            }

            val win = winner ?: throw IOException("no-streams: " + reasonsFor(results))

            Log.d(
                TAG,
                "streams from ${win.clientName}: muxed=${win.muxed.size} " +
                    "video=${win.videoOnly.size} audio=${win.audioOnly.size} subs=${win.subtitles.size}"
            )

            val options = buildOptions(win)
            if (options.isEmpty()) throw IOException("no-playable-stream")

            val identity = StreamIdentity(win.client.name, win.client.version, win.client.userAgent)
            Resolved(options, mergeSubtitles(results), identity)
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

    /** سبب كل عميل لرسالة الفشل: خطؤه، أو فراغه، أو انقضاء الوقت قبل ردّه. */
    private fun reasonsFor(results: List<PlayerResult>): String {
        val byName = results.associateBy { it.clientName }
        return clients.joinToString(" | ") { client ->
            val result = byName[client.name]
            if (result == null) "${client.name}: timeout" else (result.error ?: "${client.name}: empty")
        }
    }

    /** ترجمات كل الردود: واحدة لكل لغة، واليدوية قبل المولّدة آلياً. */
    private fun mergeSubtitles(results: List<PlayerResult>): List<SubtitleOption> =
        results.flatMap { it.subtitles }
            .groupBy { it.languageTag }
            .map { (_, list) -> list.firstOrNull { !it.auto } ?: list.first() }
            .sortedBy { it.languageTag }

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

    /** طلب InnerTube واحد لعميل واحد. يُعيد ما في الردّ أو سبب فشله. */
    private fun playerCall(videoId: String, client: YtClient): PlayerResult {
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

            val request = Request.Builder()
                .url(PLAYER_URL)
                .post(body.toString().toRequestBody(JSON_TYPE))
                .header("content-type", "application/json")
                .header("user-agent", client.userAgent)
                .header("x-youtube-client-name", client.number)
                .header("x-youtube-client-version", client.version)
                .header("origin", "https://www.youtube.com")
                .header("sec-fetch-mode", "navigate")
                .build()

            PlayerNetworkManager.okHttpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    PlayerResult(client, error = "${client.name}: HTTP ${response.code} ${text.take(120)}")
                } else {
                    readResponse(client, text)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "${client.name} player call failed: ${e.javaClass.name}: ${e.message}")
            PlayerResult(client, error = "${client.name}: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** يقرأ ردّ المشغّل: الحالة، ثم المسارات، ثم الترجمات. */
    private fun readResponse(client: YtClient, text: String): PlayerResult {
        val json = JSONObject(text)
        val status = json.optJSONObject("playabilityStatus")?.optString("status").orEmpty()
        if (status != "OK") {
            val reason = json.optJSONObject("playabilityStatus")?.optString("reason").orEmpty()
            return PlayerResult(client, error = "${client.name}: $status $reason")
        }

        val streaming = json.optJSONObject("streamingData")
        return PlayerResult(
            client = client,
            muxed = readMuxed(streaming?.optJSONArray("formats")),
            videoOnly = readVideoOnly(streaming?.optJSONArray("adaptiveFormats")),
            audioOnly = readAudio(streaming?.optJSONArray("adaptiveFormats")),
            subtitles = readSubtitles(json)
        )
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
