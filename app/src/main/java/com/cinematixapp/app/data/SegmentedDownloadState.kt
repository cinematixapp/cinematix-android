package com.cinematixapp.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * حالة تنزيل مجزَّأ، محفوظة على القرص كما هي.
 *
 * كل جزء يعرف من أين يبدأ وكم بايت وصل منه فعلاً، ومعها بصمة الملف
 * (ETag أو Last-Modified). الاستئناف يقرأ هذا الملف ويكمل كل جزء من
 * موضعه؛ ولو تغيّر الملف على السيرفر تُرفض البصمة ويُعاد من الصفر بدل
 * أن يُلصق قديم بجديد فيخرج ملف تالف.
 */
data class SegmentedDownloadState(
    val id: String,
    val url: String,
    val totalBytes: Long,
    val validator: String?,          // ETag أو Last-Modified، كما أرسله السيرفر
    val validatorKind: String?,      // "etag" أو "last-modified"
    val supportsRanges: Boolean,
    val segments: List<Segment>,
    val createdAt: Long
) {
    /** جزء واحد من الملف: [start, end] شاملين، وما وصل منه */
    data class Segment(
        val index: Int,
        val start: Long,
        val end: Long,
        val downloaded: Long = 0L
    ) {
        val length: Long get() = (end - start) + 1L
        val done: Boolean get() = downloaded >= length
        /** الموضع المطلق الذي يكمل منه هذا الجزء */
        val resumeAt: Long get() = start + downloaded
    }

    val completedBytes: Long get() = segments.sumOf { it.downloaded.coerceAtMost(it.length) }
    val isComplete: Boolean get() = totalBytes > 0 && completedBytes >= totalBytes

    fun withSegment(updated: Segment): SegmentedDownloadState =
        copy(segments = segments.map { if (it.index == updated.index) updated else it })

    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("url", url)
        put("total", totalBytes)
        put("validator", validator ?: "")
        put("validatorKind", validatorKind ?: "")
        put("ranges", supportsRanges)
        put("createdAt", createdAt)
        put("segments", JSONArray().apply {
            segments.forEach { s ->
                put(JSONObject().apply {
                    put("i", s.index)
                    put("start", s.start)
                    put("end", s.end)
                    put("downloaded", s.downloaded)
                })
            }
        })
    }.toString()

    companion object {
        private const val DIR = "segmented"

        fun dir(context: Context): File =
            File(context.getExternalFilesDir(null) ?: context.filesDir, DIR).apply { mkdirs() }

        /**
         * اسم ملف آمن: المعرّف رابط كامل، وشرطاتُه كانت تُنشئ مجلدات فرعية
         * فلا يجدها الاستئناف. البصمة تُعطي اسماً واحداً ثابتاً بلا مسارات
         */
        fun safeName(id: String): String =
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(id.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(32)

        /** نفس المجلد من جذر صريح: يسمح باختبار المحرّك على JVM بلا أندرويد */
        fun dirAt(root: File): File = root.apply { mkdirs() }

        fun stateFile(context: Context, id: String): File = stateFileIn(dir(context), id)

        fun stateFileIn(root: File, id: String): File =
            File(dirAt(root), "${safeName(id)}.json")

        fun partFile(context: Context, id: String, index: Int): File =
            partFileIn(dir(context), id, index)

        fun partFileIn(root: File, id: String, index: Int): File =
            File(dirAt(root), "${safeName(id)}.part$index")

        /** كل ملفات معرّف واحد: حالته وأجزاؤه ومؤقته */
        fun deleteAll(context: Context, id: String) {
            runCatching {
                val base = safeName(id)
                dir(context).listFiles { f ->
                    f.name == "$base.json" || f.name == "$base.json.tmp" || f.name.startsWith("$base.part")
                }?.forEach { it.delete() }
            }
        }

        fun load(context: Context, id: String): SegmentedDownloadState? = loadIn(dir(context), id)

        fun loadIn(root: File, id: String): SegmentedDownloadState? = try {
            val f = stateFileIn(root, id)
            if (!f.exists()) null else fromJson(JSONObject(f.readText()))
        } catch (e: Exception) {
            null
        }

        fun fromJson(o: JSONObject): SegmentedDownloadState {
            val arr = o.optJSONArray("segments") ?: JSONArray()
            val segments = (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                Segment(
                    index = s.optInt("i", i),
                    start = s.optLong("start", 0L),
                    end = s.optLong("end", 0L),
                    downloaded = s.optLong("downloaded", 0L)
                )
            }
            return SegmentedDownloadState(
                id = o.optString("id"),
                url = o.optString("url"),
                totalBytes = o.optLong("total", 0L),
                validator = o.optString("validator").ifEmpty { null },
                validatorKind = o.optString("validatorKind").ifEmpty { null },
                supportsRanges = o.optBoolean("ranges", false),
                segments = segments,
                createdAt = o.optLong("createdAt", 0L)
            )
        }
    }

    /** كتابة ذرّية: ملف مؤقت ثم إعادة تسمية، فلا يبقى نصف JSON لو قُتل التطبيق */
    fun save(context: Context) = saveIn(SegmentedDownloadState.dir(context))

    fun saveIn(root: File) {
        runCatching {
            val target = SegmentedDownloadState.stateFileIn(root, id)
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(toJson())
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun deleteFiles(context: Context) = deleteFilesIn(SegmentedDownloadState.dir(context))

    fun deleteFilesIn(root: File) {
        runCatching { SegmentedDownloadState.stateFileIn(root, id).delete() }
        segments.forEach { runCatching { SegmentedDownloadState.partFileIn(root, id, it.index).delete() } }
    }
}
