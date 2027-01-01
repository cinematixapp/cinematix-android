package com.cinematixapp.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

/**
 * داونلودر مجزَّأ: يقسّم الملف أجزاءً ويجلبها بالتوازي، ويكمل من حيث توقّف.
 *
 * القواعد التي بُني عليها، وسببها:
 *  - الملف يُفحص أولاً (Range: bytes=0-0). ردّ 206 مع طول ومقبول الأجزاء يعني
 *    أن السيرفر يدعم التقسيم؛ أي ردّ آخر يعني مساراً واحداً بلا ادّعاء.
 *  - كل جزء يكتب في ملفه ويكتب موضعه في الحالة بعد كل قطعة، فالاستئناف يبدأ
 *    من البايت الذي توقف عنده لا من الصفر.
 *  - البصمة (ETag أو Last-Modified) تُرسل مع If-Range: ملف تغيّر على السيرفر
 *    يُرفض فيُعاد من جديد، بدل أن يُلصق قديم بجديد.
 *  - فشل جزء يُعاد بمهلة متزايدة ويُحتفظ بما نزل منه؛ والفشل المتكرر يخفض عدد
 *    الاتصالات لا يقتل التنزيل.
 *  - لا يُعلن مكتملاً إلا بعد أن يُجمع الملف بترتيبه ويطابق طوله الطول المعلن.
 */
object SegmentedDownloader {

    private const val TAG = "SegmentedDownloader"

    /**
     * الأجزاء: البداية ٨، والسقف ٣٢ — والسقف حدّ لا هدف. يُرفع العدد فقط
     * ما دام المعدّل يتحسّن، ويُنزل عند أي خطأ أو رفض، ويثبت عند أي رفض
     * صريح (429/403) لمدة تهدئة. حجم الجزء لا ينزل تحت ١ ميجابايت، فملف
     * صغير لا يفتح ٣٢ اتصالاً بلا فائدة.
     */
    private const val START_SEGMENTS = 8
    private const val MAX_SEGMENTS = 32
    /** سقف الاتصالات لمضيف واحد: أقل بكثير مما يُغضب سيرفراً، مهما كان الملف */
    private const val HOST_CAP = 16
    /** بعد رفض صريح: عدد صغير، ويبقى حتى نهاية التهدئة */
    private const val REFUSED_SEGMENTS = 2
    private const val REFUSAL_COOLDOWN_MS = 60_000L
    private const val MIN_SEGMENT_BYTES = 1L * 1024 * 1024

    /** سقف الاتصالات لكل مضيف، حتى لا يبتلع ملف واحد السيرفر */
    private val perHostLimit = ConcurrentHashMap<String, Int>()
    private val hostActive = ConcurrentHashMap<String, Int>()

    private const val MAX_ATTEMPTS = 6
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val BUFFER = 64 * 1024

    /** نتيجة الفحص: ما يحتاجه المخطِّط قبل أي تنزيل */
    data class Probe(
        val url: String,
        val totalBytes: Long,
        val acceptsRanges: Boolean,
        val validator: String?,
        val validatorKind: String?,
        val fileName: String?
    )

    /**
     * فحص الملف: طوله، وهل يقبل الأجزاء، وبصمته.
     * يُرسل Range صغيراً: 206 يعني أن الأجزاء مدعومة، و200 يعني ملفاً كاملاً
     * من أول بايت فلا تقسيم.
     */
    fun probe(url: String, headers: Map<String, String> = emptyMap()): Probe {
        val conn = open(url, headers)
        try {
            conn.setRequestProperty("Range", "bytes=0-0")
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            val code = conn.responseCode
            val len = conn.getHeaderField("Content-Range")
                ?.substringAfter("bytes 0-0/", "")
                ?.trim()
                ?.toLongOrNull()
                ?: conn.contentLengthLong.takeIf { it > 0 }
                ?: -1L
            val accept = conn.getHeaderField("Accept-Ranges")?.contains("bytes", true) == true
            val etag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            val lastMod = conn.getHeaderField("Last-Modified")?.trim()?.takeIf { it.isNotEmpty() }
            val ranges = code == 206 && accept && len > 0
            val validator = etag ?: lastMod
            val kind = if (etag != null) "etag" else if (lastMod != null) "last-modified" else null
            return Probe(
                url = url,
                totalBytes = len,
                acceptsRanges = ranges,
                validator = validator,
                validatorKind = kind,
                fileName = conn.getHeaderField("Content-Disposition")
            )
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /** خطة الأجزاء: أجزاء متساوية، أو جزء واحد حين لا تقسيم */
    fun plan(
        probe: Probe,
        wanted: Int = START_SEGMENTS
    ): List<SegmentedDownloadState.Segment> {
        if (!probe.acceptsRanges || probe.totalBytes <= 0) {
            return listOf(
                SegmentedDownloadState.Segment(0, 0L, max(0L, probe.totalBytes - 1L))
            )
        }
        val bySize = (probe.totalBytes / MIN_SEGMENT_BYTES).toInt().coerceAtLeast(1)
        // العدد المطلوب (سقف المضيف الحالي) مقيّداً بالسقف العام وبحجم الملف
        val count = min(min(wanted, MAX_SEGMENTS), bySize).coerceAtLeast(1)
        val chunk = probe.totalBytes / count
        return (0 until count).map { i ->
            val start = i * chunk
            val end = if (i == count - 1) probe.totalBytes - 1 else (start + chunk - 1)
            SegmentedDownloadState.Segment(i, start, end)
        }
    }

    /**
     * ينزّل ملفاً كاملاً إلى [target]، مستأنفاً إن وُجدت حالة سابقة.
     * [onProgress] يُبلَّغ بالبايتات الحقيقية لا بتقدير.
     */
    suspend fun download(
        context: Context,
        id: String,
        url: String,
        target: File,
        headers: Map<String, String> = emptyMap(),
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = downloadIn(
        SegmentedDownloadState.dir(context), id, url, target, headers, onProgress
    )

    /**
     * نفس المحرّك من جذر ملفات صريح بدل Context، فيُختبر على JVM بلا جهاز:
     * الفحص والتقسيم والتنزيل والجمع وفحص الحجم كلها هنا.
     */
    suspend fun downloadIn(
        root: File,
        id: String,
        url: String,
        target: File,
        headers: Map<String, String> = emptyMap(),
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val existing = SegmentedDownloadState.loadIn(root, id)
            // بلا شبكة لا شيء فشل: الأجزاء تبقى، والصف يبقى «متوقف» لا «تعذّر
            // التنزيل». الاستئناف يعمل أول ما تعود الشبكة
            val probed = try {
                probe(url, headers)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isOffline(e)) return@withContext Result.failure(NoNetworkException(e.message))
                throw e
            }

            // بصمة مختلفة أو طول مختلف = ملف آخر: ابدأ من جديد بدل خلط قديم بجديد
            val reusable = existing != null &&
                existing.url == url &&
                existing.totalBytes == probed.totalBytes &&
                existing.validator == probed.validator

            val state = if (reusable) {
                existing!!
            } else {
                existing?.deleteFilesIn(root)
                SegmentedDownloadState(
                    id = id,
                    url = url,
                    totalBytes = probed.totalBytes,
                    validator = probed.validator,
                    validatorKind = probed.validatorKind,
                    supportsRanges = probed.acceptsRanges,
                    segments = plan(probed, perHostLimit.getOrPut(hostOf(url)) { START_SEGMENTS }),
                    createdAt = System.currentTimeMillis()
                ).also { it.saveIn(root) }
            }

            if (state.totalBytes <= 0) {
                return@withContext downloadSingleStream(root, id, url, target, headers, onProgress)
            }

            val doneBytes = AtomicLong(state.completedBytes)
            val total = state.totalBytes
            onProgress(doneBytes.get(), total)

            val started = System.currentTimeMillis()
            val bytesBefore = doneBytes.get()
            coroutineScope {
                state.segments.filter { !it.done }.map { segment ->
                    async {
                        fetchSegment(root, state, segment, headers) { delta ->
                            onProgress(doneBytes.addAndGet(delta), total)
                        }
                    }
                }.awaitAll()
            }
            // التكيّف: معدّل حقيقي وعدد الأخطاء الحقيقي لهذا المضيف، لا تخمين
            val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            val rate = ((doneBytes.get() - bytesBefore) * 1000L) / elapsed
            val errors = hostErrors.remove(hostOf(url))?.get() ?: 0
            tuneHost(hostOf(url), rate, errors)

            // سيرفر يتجاهل المدى: كل جزء يحمل الملف كاملاً، فالجمع يخرج بأربع
            // نسخ. تُلاحظ من الحجم وتُعالَج بمسار واحد بدل أن يموت التنزيل
            val anyPartTooBig = state.segments.any { seg ->
                val part = SegmentedDownloadState.partFileIn(root, state.id, seg.index)
                part.exists() && part.length() > seg.length
            }
            if (anyPartTooBig) {
                state.deleteFilesIn(root)
                return@withContext downloadSingleStream(root, id, url, target, headers, onProgress)
            }

            val joined = joinSegments(root, state, target)
            if (!joined) {
                return@withContext Result.failure(IllegalStateException("join failed"))
            }
            if (target.length() != state.totalBytes) {
                // طول مختلف = ملف ناقص أو تغيّر: لا يُعلن مكتملاً
                return@withContext Result.failure(
                    IllegalStateException("size mismatch ${target.length()} != ${state.totalBytes}")
                )
            }
            state.deleteFilesIn(root)
            Result.success(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "download failed: ${e.message}")
            Result.failure(e)
        }
    }

    /** لا شبكة: لا يُحسب فشلاً، ولا يُقال للمستخدم إن التنزيل تعذّر */
    class NoNetworkException(message: String?) : Exception(message)

    private fun isOffline(e: Throwable): Boolean = when (e) {
        is java.net.UnknownHostException,
        is java.net.ConnectException,
        is java.net.SocketTimeoutException,
        is java.net.NoRouteToHostException,
        is java.io.IOException -> true
        else -> false
    }

    /** جزء واحد بمهلة متزايدة، ويحفظ موضعه بعد كل قطعة */
    private suspend fun fetchSegment(
        root: File,
        state: SegmentedDownloadState,
        segment: SegmentedDownloadState.Segment,
        headers: Map<String, String>,
        onBytes: (Long) -> Unit
    ) {
        var current = segment
        var attempt = 0
        var lastSaveAt = 0L
        var noProgress = 0
        val host = hostOf(state.url)
        while (!current.done) {
            val beforeAttempt = current.downloaded
            acquireHostSlot(host)
            try {
                val conn = open(state.url, headers)
                try {
                    val from = current.resumeAt
                    conn.setRequestProperty("Range", "bytes=$from-${current.end}")
                    state.validator?.let { v ->
                        // If-Range يرفض إن تغيّر الملف: لا يُلصق قديم بجديد
                        if (state.validatorKind == "etag" || state.validatorKind == "last-modified") {
                            conn.setRequestProperty("If-Range", v)
                        }
                    }
                    conn.connectTimeout = CONNECT_TIMEOUT_MS
                    conn.readTimeout = READ_TIMEOUT_MS
                    val code = conn.responseCode
                    // رفض صريح: يُثبَّت المضيف على عدد صغير بدل أن يزيد
                    if (code == 429 || code == 403) markRefusal(host)
                    if (code == 200) {
                        // السيرفر تجاهل المدى: ملف كامل، فيُكتب من أوله
                        current = current.copy(downloaded = 0L)
                    } else if (code != 206) {
                        throw IllegalStateException("HTTP $code for segment ${current.index}")
                    }
                    val part = SegmentedDownloadState.partFileIn(root, state.id, current.index)
                    part.parentFile?.mkdirs()
                    RandomAccessFile(part, "rw").use { raf ->
                        raf.seek(current.downloaded)
                        conn.inputStream.use { input ->
                            val buf = ByteArray(BUFFER)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                raf.write(buf, 0, read)
                                current = current.copy(downloaded = current.downloaded + read)
                                // الحالة تُكتب مرة في الثانية لا مع كل قطعة: كانت
                                // أربع كوروتينات تكتب الملف نفسه ١١ ألف مرة في الفيلم
                                val now = System.currentTimeMillis()
                                if (now - lastSaveAt >= 1_000L) {
                                    lastSaveAt = now
                                    state.copy(segments = state.segments.map {
                                        if (it.index == current.index) current else it
                                    }).saveIn(root)
                                }
                                onBytes(read.toLong())
                                if (current.done) break
                            }
                        }
                    }
                } finally {
                    runCatching { conn.disconnect() }
                }
                // اتصال فُتح ولم يكتب بايتاً لا يُصفَّر العدّاد: سيرفر يقبل المدى
                // ثم يغلق كان يترك الحلقة تدور بلا نهاية
                val progressed = current.downloaded > beforeAttempt
                if (progressed) {
                    attempt = 0
                    noProgress = 0
                } else {
                    noProgress++
                    if (noProgress >= 2) throw IllegalStateException("no bytes from segment ${current.index}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                hostErrors.getOrPut(host) { java.util.concurrent.atomic.AtomicInteger() }
                    .incrementAndGet()
                attempt++
                if (attempt >= MAX_ATTEMPTS) throw e
                // مهلة متزايدة: ثانية، ثانيتان، أربع... بحد أقصى ٣٠ ثانية
                val wait = min(30_000L, 1_000L shl (attempt - 1))
                Log.w(TAG, "segment ${current.index} attempt $attempt failed (${e.message}), retry in ${wait}ms")
                delay(wait)
            } finally {
                releaseHostSlot(host)
            }
        }
    }

    /** مسار بلا أجزاء: السيرفر لا يدعمها أو الطول مجهول */
    private suspend fun downloadSingleStream(
        root: File,
        id: String,
        url: String,
        target: File,
        headers: Map<String, String>,
        onProgress: (Long, Long) -> Unit
    ): Result<File> {
        val part = File(SegmentedDownloadState.dirAt(root), "$id.single")
        part.parentFile?.mkdirs()
        var attempt = 0
        var written = if (part.exists()) part.length() else 0L
        while (attempt < MAX_ATTEMPTS) {
            try {
                val conn = open(url, headers)
                try {
                    if (written > 0) conn.setRequestProperty("Range", "bytes=$written-")
                    conn.connectTimeout = CONNECT_TIMEOUT_MS
                    conn.readTimeout = READ_TIMEOUT_MS
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
                    val append = conn.responseCode == 206
                    RandomAccessFile(part, "rw").use { raf ->
                        if (!append) { raf.setLength(0); written = 0L }
                        raf.seek(written)
                        conn.inputStream.use { input ->
                            val buf = ByteArray(BUFFER)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                raf.write(buf, 0, read)
                                written += read
                                onProgress(written, if (total > 0) total else written)
                            }
                        }
                    }
                } finally {
                    runCatching { conn.disconnect() }
                }
                target.parentFile?.mkdirs()
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                return Result.success(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                attempt++
                if (attempt >= MAX_ATTEMPTS) return Result.failure(e)
                delay(min(30_000L, 1_000L shl (attempt - 1)))
            }
        }
        return Result.failure(IllegalStateException("single stream failed"))
    }

    /** يجمع الأجزاء بترتيبها في ملف واحد */
    private fun joinSegments(root: File, state: SegmentedDownloadState, target: File): Boolean {
        return try {
            target.parentFile?.mkdirs()
            RandomAccessFile(target, "rw").use { out ->
                out.setLength(0)
                state.segments.sortedBy { it.start }.forEach { segment ->
                    val part = SegmentedDownloadState.partFileIn(root, state.id, segment.index)
                    if (!part.exists()) return false
                    part.inputStream().use { input ->
                        val buf = ByteArray(BUFFER)
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "join failed: ${e.message}")
            false
        }
    }

    private fun open(url: String, headers: Map<String, String>): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.requestMethod = "GET"
        headers.forEach { (k, v) -> runCatching { conn.setRequestProperty(k, v) } }
        return conn
    }

    private fun hostOf(url: String): String =
        runCatching { URL(url).host.orEmpty() }.getOrDefault("")

    private suspend fun acquireHostSlot(host: String) {
        // انتظار معلّق لا خيط محجوب: ٣٢ جزءاً كانت تحجز ٣٢ خيطاً من Dispatchers.IO
        while (true) {
            val limit = perHostLimit.getOrPut(host) { START_SEGMENTS }.coerceAtMost(HOST_CAP)
            val admitted = synchronized(hostActive) {
                val active = hostActive[host] ?: 0
                if (active < limit) {
                    hostActive[host] = active + 1
                    true
                } else false
            }
            if (admitted) return
            kotlinx.coroutines.delay(50)
        }
    }

    /** أخطاء كل مضيف منذ آخر قياس: تُغذّي tuneHost، وكانت دائماً صفراً */
    private val hostErrors =
        java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()

    private fun releaseHostSlot(host: String) {
        synchronized(hostActive) {
            hostActive[host] = ((hostActive[host] ?: 1) - 1).coerceAtLeast(0)
        }
    }

    /** آخر معدّل قيس لكل مضيف: الزيادة تُقرَّر بالمقارنة معه لا برقم ثابت */
    private val hostLastRate = ConcurrentHashMap<String, Long>()
    /** مضيف رفض صراحةً: يُثبَّت صغيراً حتى نهاية التهدئة */
    private val hostRefusedAt = ConcurrentHashMap<String, Long>()

    /**
     * رفض صريح (429 أو 403): يُنزل العدد إلى [REFUSED_SEGMENTS] فوراً ويثبّته
     * لمدة التهدئة. الاتصال الذي يُرفض لا يُعاد فوراً: مسار المحاولات يهدأ
     * من نفسه، وهذا يمنع المحاولة بأربعة أضعاف العدد بعد ثانية.
     */
    fun markRefusal(host: String) {
        hostRefusedAt[host] = System.currentTimeMillis()
        perHostLimit[host] = REFUSED_SEGMENTS
        Log.w(TAG, "host $host refused: concurrency pinned to $REFUSED_SEGMENTS for ${REFUSAL_COOLDOWN_MS}ms")
    }

    private fun isRefusedNow(host: String): Boolean {
        val at = hostRefusedAt[host] ?: return false
        return System.currentTimeMillis() - at < REFUSAL_COOLDOWN_MS
    }

    /**
     * التكيّف: يزيد فقط ما دام المعدّل يتحسّن، وينزل عند أي خطأ، ويبقى عند
     * السقف. لا يزيد أبداً على [HOST_CAP] مهما كان الملف.
     */
    fun tuneHost(host: String, throughputBytesPerSec: Long, errors: Int) {
        if (isRefusedNow(host)) return
        val current = perHostLimit.getOrPut(host) { START_SEGMENTS }.coerceAtMost(HOST_CAP)
        val last = hostLastRate.put(host, throughputBytesPerSec) ?: 0L
        val improving = last > 0L && throughputBytesPerSec > last + last / 5
        val next = when {
            errors > 0 -> max(1, current - 1)
            throughputBytesPerSec < 256L * 1024 -> max(1, current - 1)
            // أول قياس، أو تحسّن حقيقي: زيادة واحدة فقط
            (last == 0L || improving) && current < HOST_CAP -> current + 1
            else -> current
        }
        if (next != current) {
            Log.i(TAG, "host $host concurrency $current -> $next")
            perHostLimit[host] = next
        }
    }
}
