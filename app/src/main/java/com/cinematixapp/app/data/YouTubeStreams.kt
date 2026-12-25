package com.cinematixapp.app.data

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.VideoStream
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamExtractor
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import com.cinematixapp.app.network.PlayerNetworkManager
import java.io.IOException

/**
 * روابط يوتيوب تُشغَّل في مشغل التطبيق نفسه: تُستخرج إلى رابط بث مباشر ثم
 * يمرّرها المشغل إلى ExoPlayer كما يمرّر أي رابط mp4.
 *
 * نفس أسلوب التطبيق المرجعي (youtube_explode): مكتبة استخراج تُعيد رابطاً
 * مباشراً، لا صفحة يوتيوب ولا مشغل يوتيوب الرسمي. الفرق أن تلك مكتبة Dart
 * لتطبيق Flutter، وهذه مكتبة Java لنفس الغرض — NewPipeExtractor — لأن هذا
 * التطبيق Kotlin على Media3.
 *
 * الثمن معروف ومقبول باختياره: يوتيوب يغيّر ما يلزمه تغيير، فالمكتبة تحتاج
 * تحديثاً من وقت لآخر، وحين تتوقف يتوقف التشغيل حتى تُحدَّث. لذلك كل فشل
 * يُسجَّل بسطر يحمل السبب بدل بطاقة صامتة.
 */
object YouTubeStreams {

    private const val TAG = "YouTubeStreams"

    /**
     * User-Agent لسطح المكتب يُرسل عندما لا تحمل طلب المكتبة رأساً. يوتيوب يردّ
     * على الطلبات بلا رأس متصفح بردّ مشتبه به أو مشغّل مخفّض. نفس القيمة تُرسل
     * مع التشغيل، فيبقى الطلبان من عميل واحد وبصمة واحدة.
     * (Chrome 159 المستقر، إعلان 8 ديسمبر 2026)
     */
    const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36"

    @Volatile
    private var initialised = false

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

    data class Resolved(
        val options: List<QualityOption>,
        val subtitles: List<SubtitleOption>
    )

    /**
     * يقرأ الفيديو مرة واحدة ويُعيد كل ما يحتاجه المشغل: الجودات المتاحة فعلاً
     * لهذا الفيديو، والترجمات العربية والإنجليزية إن وُجدت.
     *
     * يرمي استثناءً عند الفشل؛ المستدعي يعرض للمستخدم جملة عربية ويسجّل السبب.
     * لا يُنادى من الخيط الرئيسي.
     */
    fun resolve(rawUrl: String): Resolved? {
        if (!isYouTube(rawUrl)) return null
        ensureInitialised()

        // ‎getStreamExtractor(url) يضبط الرابط داخلياً ويُعيد مستخرجاً جاهزاً
        // للجلب؛ لا نبني المستخرج يدوياً ولا نستورد صنفاً داخلياً من المكتبة.
        val extractor: StreamExtractor = ServiceList.YouTube.getStreamExtractor(rawUrl)
        extractor.fetchPage()

        // المدمج: رابط واحد فيه صورة وصوت. غالباً 360p، وهو البديل حين لا يوجد زوج.
        val muxed = (extractor.videoStreams as List<VideoStream>)
            .filter { it.content.isNotBlank() }
            .sortedByDescending { heightOf(it) }

        // المنفصل اختياري: إن فشل لا يمنع تشغيل المدمج. MPEG_4 وحده: هو ما يفكّه
        // المشغل بثبات على كل الأجهزة، وأعلى ما يوفره فعلياً 1080p
        val videoOnly = try {
            (extractor.videoOnlyStreams as List<VideoStream>)
                .filter { it.content.isNotBlank() && it.format == MediaFormat.MPEG_4 }
                .sortedByDescending { heightOf(it) }
        } catch (e: Exception) {
            Log.w(TAG, "video-only streams unavailable: ${e.message}")
            emptyList()
        }

        // صوت واحد يُدمج مع أي صورة: الأعلى معدّل بت (m4a لتفكيك ثابت). اختياري أيضاً
        val audio = try {
            (extractor.audioStreams as List<AudioStream>)
                .filter { it.content.isNotBlank() && it.format == MediaFormat.M4A }
                .maxByOrNull { it.averageBitrate }
        } catch (e: Exception) {
            Log.w(TAG, "audio-only streams unavailable: ${e.message}")
            null
        }

        val options = LinkedHashMap<Int, QualityOption>()
        if (audio != null) {
            videoOnly.forEach { stream ->
                val height = heightOf(stream)
                if (height > 0 && !options.containsKey(height)) {
                    options[height] = QualityOption(height, stream.content, audio.content, null)
                }
            }
        }
        // ثم المدمج لما لم يغطّه الزوج المنفصل (جودات منخفضة، أو فيديو بلا مسارات منفصلة)
        muxed.forEach { stream ->
            val height = heightOf(stream)
            if (!options.containsKey(height)) {
                options[height] = QualityOption(height, stream.content, null, stream.content)
            }
        }
        if (options.isEmpty()) throw IOException("no-playable-stream")

        // ‎TTML لا SRT: يوتيوب لا يخدم fmt=srt، ولذلك دالة المكتبة الافتراضية
        // ‎getSubtitlesDefault() تسأل عن TTML. وفشل الترجمة لا يمنع التشغيل
        val subtitles = try {
            (extractor.getSubtitles(MediaFormat.TTML) as List<SubtitlesStream>)
            .mapNotNull { track ->
                val tag = track.languageTag?.trim()?.lowercase().orEmpty()
                val language = when {
                    tag.startsWith("ar") -> "ar"
                    tag.startsWith("en") -> "en"
                    else -> return@mapNotNull null
                }
                // اليدوية قبل التلقائية: الأولى منقّحة، والثانية مولّدة آلياً
                SubtitleOption(
                    languageTag = language,
                    label = when (language) {
                        "ar" -> if (track.isAutoGenerated) "العربية (تلقائي)" else "العربية"
                        else -> if (track.isAutoGenerated) "English (auto)" else "English"
                    },
                    url = track.content,
                    auto = track.isAutoGenerated
                )
            }
                .groupBy { it.languageTag }
                .map { (_, tracks) -> tracks.firstOrNull { !it.auto } ?: tracks.first() }
                .sortedBy { it.languageTag }
        } catch (e: Exception) {
            Log.w(TAG, "subtitles unavailable: ${e.message}")
            emptyList()
        }

        return Resolved(options.values.sortedByDescending { it.height }, subtitles)
    }

    /**
     * يسمّي عطل protobuf صراحةً إن كان هو السبب. تعارض نسخ protobuf لا يظهر عند
     * البناء وحده؛ قد يظهر عند أول استخراج على الجهاز، فنجعل السجل يقول protobuf
     * بدل أن يبقى السبب مجهولاً ويُظنّ أن المكتبة توقفت.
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

    /** "720p" ← 720؛ وما لا يُقرأ يُعامل صفراً فلا يُختار أولاً. */
    private fun heightOf(stream: VideoStream): Int =
        stream.resolution?.substringBefore('p')?.trim()?.toIntOrNull() ?: 0

    /**
     * NewPipeExtractor يحتاج تنفيذاً للتحميل. نعطيه عميل المشغل نفسه
     * (PlayerNetworkManager): نفس سياسة التحويل وTLS والكوكيز وUser-Agent
     * الافتراضي. هكذا يصل طلب الاستخراج وطلب التشغيل من نفس العميل، فلا يردّ
     * googlevideo التشغيل بسبب اختلاف بينهما.
     */
    private fun ensureInitialised() {
        if (initialised) return
        synchronized(this) {
            if (initialised) return
            NewPipe.init(object : Downloader() {
                override fun execute(request: Request): Response {
                    val builder = okhttp3.Request.Builder().url(request.url())
                    val data = request.dataToSend()
                    val body = if (data == null) null else data.toRequestBody(JSON.toMediaType())
                    builder.method(request.httpMethod(), body)
                    var hasUserAgent = false
                    request.headers().forEach { (name, values) ->
                        if (name.equals("User-Agent", ignoreCase = true) && values.isNotEmpty()) {
                            hasUserAgent = true
                        }
                        values.forEach { value -> builder.addHeader(name, value) }
                    }
                    // لا نكتب فوق رأس موجود: نضع واحداً فقط عند غيابه
                    if (!hasUserAgent) {
                        builder.header("User-Agent", BROWSER_USER_AGENT)
                    }
                    PlayerNetworkManager.okHttpClient.newCall(builder.build()).execute().use { response ->
                        return Response(
                            response.code,
                            response.message,
                            response.headers.toMultimap(),
                            response.body?.string(),
                            response.request.url.toString()
                        )
                    }
                }
            })
            initialised = true
            Log.d(TAG, "NewPipeExtractor initialised")
        }
    }

    private const val JSON = "application/json"
}
