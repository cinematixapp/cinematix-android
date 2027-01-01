package com.cinematixapp.app.data

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

/**
 * المحرّك على JVM حقيقي: سيرفر HTTP محلي يخدم ملفاً فعلياً ويفهم Range،
 * والملف المنزَّل يُقارن بايتاً ببايت بالمصدر. لا جهاز ولا محاكي.
 *
 * ما لا يغطيه: الخدمة الأمامية وقفل الشاشة (أندرويد)، ومسارات Context
 * (`SegmentedDownloader.download` نفسها رقيقة حول `downloadIn`).
 */
class SegmentedDownloaderTest {

    private lateinit var server: HttpServer
    private lateinit var source: ByteArray
    private lateinit var root: File
    private lateinit var target: File
    private lateinit var url: String

    private val served = AtomicLong(0)
    private val requests = AtomicLong(0)
    private val live = java.util.concurrent.atomic.AtomicInteger(0)
    private val maxLive = java.util.concurrent.atomic.AtomicInteger(0)

    @Volatile private var mode = MODE_RANGE

    companion object {
        private const val MODE_RANGE = "range"
        private const val MODE_WHOLE = "whole"
        private const val MODE_SILENT = "silent"
        // أكبر من أربعة أضعاف حدّ الجزء (١ ميجابايت)، وإلا خطّط المحرّك جزءاً
        // واحداً صحيحاً ولم يكن هناك ما يُقسَّم
        private const val SIZE = 5 * 1024 * 1024
    }

    @Before
    fun setUp() {
        source = ByteArray(SIZE) { ((it * 31 + 7) % 251).toByte() }
        root = createTempDir("seg-root")
        target = File(createTempDir("seg-out"), "movie.mp4")
        served.set(0)
        requests.set(0)
        mode = MODE_RANGE
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/file.mp4") { ex -> handle(ex) }
        server.executor = Executors.newFixedThreadPool(8)
        server.start()
        url = "http://127.0.0.1:${server.address.port}/file.mp4"
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun handle(ex: HttpExchange) {
        requests.incrementAndGet()
        val now = live.incrementAndGet()
        maxLive.updateAndGet { if (now > it) now else it }
        try {
            val range = ex.requestHeaders.getFirst("Range")
            if (mode == MODE_SILENT) {
                // يقبل المدى ثم يغلق بلا بايت: فخّ «اتصال فُتح ولم يكتب»
                if (range != null) {
                    ex.responseHeaders.add("Content-Range", "bytes 0-0/${source.size}")
                    ex.responseHeaders.add("Accept-Ranges", "bytes")
                    ex.sendResponseHeaders(206, 0)
                } else {
                    ex.sendResponseHeaders(200, 0)
                }
                ex.close()
                return
            }
            if (mode == MODE_WHOLE || range == null) {
                ex.responseHeaders.add("Accept-Ranges", "bytes")
                ex.sendResponseHeaders(200, source.size.toLong())
                ex.responseBody.write(source)
                served.addAndGet(source.size.toLong())
                ex.close()
                return
            }
            val spec = range.removePrefix("bytes=").split("-")
            val start = spec[0].toLong()
            // الطول من المصفوفة المخدومة لا من ثابت الاختبار: اختبار الـ16 جزءاً
            // يبدّل المصدر إلى ٢٠ ميجابايت، وثابت ٥ ميجابايت كان يجعل التخطيط
            // خمسة أجزاء ويُسقط الاختبار بسبب السيرفر لا بسبب المحرّك
            val end = if (spec.size > 1 && spec[1].isNotEmpty()) spec[1].toLong() else (source.size - 1).toLong()
            val len = (end - start + 1).toInt()
            ex.responseHeaders.add("Content-Range", "bytes $start-$end/${source.size}")
            ex.responseHeaders.add("Accept-Ranges", "bytes")
            ex.responseHeaders.add("ETag", "\"v1\"")
            ex.sendResponseHeaders(206, len.toLong())
            ex.responseBody.write(source, start.toInt(), len)
            served.addAndGet(len.toLong())
            ex.close()
        } catch (e: Exception) {
            runCatching { ex.close() }
        } finally {
            live.decrementAndGet()
        }
    }

    @Test
    fun probeSeesRangesAndLength() {
        val probe = SegmentedDownloader.probe(url)
        assertTrue("server must advertise ranges", probe.acceptsRanges)
        assertEquals(SIZE.toLong(), probe.totalBytes)
        assertEquals("etag", probe.validatorKind)
    }

    @Test
    fun segmentsJoinIntoTheSameBytes() = runBlocking {
        val result = withTimeout(60_000) {
            SegmentedDownloader.downloadIn(root, "id-1", url, target)
        }
        assertTrue("download failed: ${result.exceptionOrNull()}", result.isSuccess)
        assertTrue(target.exists())
        assertEquals(SIZE.toLong(), target.length())
        assertTrue("bytes differ from source", source.contentEquals(target.readBytes()))
        // أربعة أجزاء تعني أربعة طلبات مدى على الأقل
        assertTrue("expected segmented requests, got ${requests.get()}", requests.get() >= 4)
    }

    @Test
    fun resumeContinuesFromStoredOffsets() = runBlocking {
        // حالة محفوظة بنصف العمل وأجزاؤه على القرص، كما يتركها إيقاف حقيقي
        val id = "id-2"
        val segments = SegmentedDownloader.plan(
            SegmentedDownloader.probe(url)
        )
        var state = SegmentedDownloadState(
            id = id, url = url, totalBytes = SIZE.toLong(), validator = "\"v1\"",
            validatorKind = "etag", supportsRanges = true, segments = segments,
            createdAt = System.currentTimeMillis()
        )
        state.segments.forEach { seg ->
            val half = (seg.length / 2).toInt()
            val part = SegmentedDownloadState.partFileIn(root, id, seg.index)
            part.parentFile?.mkdirs()
            part.writeBytes(source.copyOfRange(seg.start.toInt(), seg.start.toInt() + half))
            state = state.copy(segments = state.segments.map {
                if (it.index == seg.index) it.copy(downloaded = half.toLong()) else it
            })
        }
        state.saveIn(root)

        val result = withTimeout(60_000) {
            SegmentedDownloader.downloadIn(root, id, url, target)
        }
        assertTrue("resume failed: ${result.exceptionOrNull()}", result.isSuccess)
        assertTrue(source.contentEquals(target.readBytes()))
        // النصف الثاني فقط نزل من الشبكة، لا الملف كله
        assertTrue("served ${served.get()} of $SIZE - resume did not continue", served.get() < SIZE)
    }

    @Test
    fun serverThatIgnoresRangesFallsBackToSingleStream() = runBlocking {
        mode = MODE_WHOLE
        val result = withTimeout(90_000) {
            SegmentedDownloader.downloadIn(root, "id-3", url, target)
        }
        assertTrue("fallback failed: ${result.exceptionOrNull()}", result.isSuccess)
        // لو جُمعت أربع نسخ لكان الطول أربعة أضعاف
        assertEquals(SIZE.toLong(), target.length())
        assertTrue(source.contentEquals(target.readBytes()))
    }

    @Test
    fun sixteenSegmentsJoinIntoTheSameBytes() = runBlocking {
        // خطة ١٦ جزءاً على ملف كبير، ثم تنزيل حقيقي بها: الجمع لا يعتمد على العدد
        val big = ByteArray(20 * 1024 * 1024) { ((it * 17 + 3) % 253).toByte() }
        source = big
        val id = "id-16"
        val probe = SegmentedDownloader.probe(url)
        val segments = SegmentedDownloader.plan(probe, 16)
        // العدد المخطَّط يُقال صراحةً وبشكل مستقل عن عدد الطلبات: الخلل مرتين
        // كان في السيرفر الوهمي لا في المحرّك، وهذا السطر يكشفه مباشرة
        assertEquals(
            "plan produced ${segments.size} segments for ${probe.totalBytes} bytes",
            16, segments.size
        )
        val state = SegmentedDownloadState(
            id = id, url = url, totalBytes = big.size.toLong(), validator = null,
            validatorKind = null, supportsRanges = true, segments = segments,
            createdAt = System.currentTimeMillis()
        )
        state.saveIn(root)
        val result = withTimeout(120_000) {
            SegmentedDownloader.downloadIn(root, id, url, target)
        }
        assertTrue("16-segment download failed: ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals(big.size.toLong(), target.length())
        assertTrue("bytes differ with 16 segments", big.contentEquals(target.readBytes()))
    }

    @Test
    fun twoFilesTogetherRespectThePerHostCap() = runBlocking {
        // ملفان في الوقت نفسه: الاتصالات المتزامنة لا تتجاوز سقف المضيف
        val other = File(createTempDir("seg-out-2"), "second.mp4")
        val a = async {
            SegmentedDownloader.downloadIn(root, "cap-a", url, target)
        }
        val b = async {
            SegmentedDownloader.downloadIn(root, "cap-b", url, other)
        }
        val ra = withTimeout(120_000) { a.await() }
        val rb = withTimeout(120_000) { b.await() }
        assertTrue("first failed: ${ra.exceptionOrNull()}", ra.isSuccess)
        assertTrue("second failed: ${rb.exceptionOrNull()}", rb.isSuccess)
        assertTrue(source.contentEquals(target.readBytes()))
        assertTrue(source.contentEquals(other.readBytes()))
        // السقف ١٦ لكل مضيف، ولا يتجاوزه ملفان معاً
        assertTrue("max concurrent ${maxLive.get()} exceeded the host cap", maxLive.get() <= 16)
        assertTrue("expected real parallelism, got ${maxLive.get()}", maxLive.get() > 1)
    }

    @Test
    fun silentConnectionFailsInsteadOfSpinning() = runBlocking {
        mode = MODE_SILENT
        val started = System.currentTimeMillis()
        val result = withTimeout(180_000) {
            SegmentedDownloader.downloadIn(root, "id-4", url, target)
        }
        val elapsed = System.currentTimeMillis() - started
        assertNotNull(result.exceptionOrNull())
        assertTrue("took ${elapsed}ms - it spun instead of failing", elapsed < 150_000)
    }
}
