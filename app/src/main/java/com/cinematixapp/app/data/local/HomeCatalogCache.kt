package com.cinematixapp.app.data.local

import android.content.Context
import com.cinematixapp.app.data.Content
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * نسخة الكتالوج على الجهاز: **بديل عند فشل الطلب، لا أول إطار**.
 *
 * الترتيب الذي طلبه صاحب الحساب: يُطلب الكتالوج كله من الشبكة أولاً، ويُعرض
 * أثناء الطلب مؤشر قصير. وإن فشل الطلب أو انتهت مهلته تُعرض هذه النسخة مع
 * تنبيه صريح بأن المحتوى لم يُحدَّث — ولا تُعرض نسخة قديمة قبل المحاولة أبداً.
 *
 * التخزين ملف واحد مضغوط في مجلد التطبيق الخاص (`home_catalog_v1.json.gz`)،
 * لا Room ولا هجرة قاعدة بيانات. الكتابة ذرّية: ملف مؤقت ثم إعادة تسمية،
 * فانقطاع في منتصف الكتابة لا يترك ملفاً نصف صالح.
 */
class HomeCatalogCache(context: Context) {

    data class Payload(val items: List<Content>, val savedAtMs: Long)

    private val gson = Gson()
    private val file = File(context.filesDir, FILE_NAME)
    private val tempFile = File(context.filesDir, "$FILE_NAME.tmp")

    fun read(): Payload? {
        if (!file.exists()) return null
        return try {
            val type = object : TypeToken<List<Content>>() {}.type
            val items: List<Content> = GZIPInputStream(file.inputStream().buffered()).use { input ->
                val json = input.readBytes().toString(Charsets.UTF_8)
                gson.fromJson<List<Content>>(json, type) ?: emptyList()
            }
            if (items.isEmpty()) null else Payload(items, file.lastModified())
        } catch (e: Exception) {
            // ملف تالف (بناء سابق، أو كتابة انقطعت) يُحذف بدل أن يعطّل الإقلاع
            android.util.Log.w("HomeCatalogCache", "Cache unreadable, dropping it: ${e.message}")
            file.delete()
            null
        }
    }

    fun write(items: List<Content>) {
        if (items.isEmpty()) return
        try {
            val type = object : TypeToken<List<Content>>() {}.type
            val json = gson.toJson(items, type)
            GZIPOutputStream(tempFile.outputStream().buffered()).use { output ->
                output.write(json.toByteArray(Charsets.UTF_8))
            }
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
                tempFile.delete()
            }
            android.util.Log.d(
                "HomeCatalogCache",
                "Catalog cached: ${items.size} items, ${file.length() / 1024} KB on disk"
            )
        } catch (e: Exception) {
            android.util.Log.w("HomeCatalogCache", "Cache write failed: ${e.message}")
        }
    }

    fun clear() {
        file.delete()
        tempFile.delete()
    }

    private companion object {
        const val FILE_NAME = "home_catalog_v1.json.gz"
    }
}
