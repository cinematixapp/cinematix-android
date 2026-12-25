package com.cinematixapp.app.data

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.VideoStream
import org.schabi.newpipe.extractor.services.youtube.YoutubeStreamExtractor
import java.io.IOException
import java.util.concurrent.TimeUnit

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

    /** أعلى جودة مدمجة (فيديو وصوت في رابط واحد) — المشغل لا يدمج مسارين هنا. */
    private const val MAX_MUXED_HEIGHT = 720

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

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
            value.contains("music.youtube.com/watch")
    }

    /**
     * يُعيد رابط بث مباشر لهذا الفيديو، أو null إن لم يكن رابط يوتيوب.
     *
     * يرمي استثناءً برسالة قصيرة عند الفشل؛ المستدعي يعرض للمستخدم جملة عربية
     * ويسجّل السبب. لا يُنادى من الخيط الرئيسي.
     */
    fun directUrl(rawUrl: String): String? {
        if (!isYouTube(rawUrl)) return null
        ensureInitialised()

        val service = NewPipe.getService(ServiceList.YouTube.serviceId)
        val extractor = YoutubeStreamExtractor(service)
        extractor.setUrl(rawUrl)
        extractor.fetchPage()

        // المدمج أولاً: رابط واحد فيه صورة وصوت، يعمل في المشغل بلا دمج
        val muxed = extractor.videoStreams
            .filter { it.content.isNotBlank() }
            .sortedByDescending { heightOf(it) }

        muxed.firstOrNull { heightOf(it) in 1..MAX_MUXED_HEIGHT }?.let { return it.content }
        muxed.firstOrNull()?.let { return it.content }

        // بلا مدمج: المسارات المنفصلة تحتاج دمجاً في المشغل، وهو خارج نطاق هذه
        // الدفعة، فنقولها صريحة بدل تشغيل صورة بلا صوت
        throw IOException("no-muxed-stream")
    }

    /** "720p" ← 720؛ وما لا يُقرأ يُعامل صفراً فلا يُختار أولاً. */
    private fun heightOf(stream: VideoStream): Int =
        stream.resolution?.substringBefore('p')?.trim()?.toIntOrNull() ?: 0

    /**
     * NewPipeExtractor يحتاج تنفيذاً للتحميل. نعطيه OkHttp نفسه: مهلة قصيرة،
     * ورؤوس الطلب كما تطلبها المكتبة بلا تعديل.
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
                    request.headers().forEach { (name, values) ->
                        values.forEach { value -> builder.addHeader(name, value) }
                    }
                    client.newCall(builder.build()).execute().use { response ->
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
