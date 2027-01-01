package com.cinematixapp.app.data.local

import android.content.Context
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentCard
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * نسخة الكتالوج على الجهاز: **أول إطار يُرسم**، لا بديل عند الفشل فقط.
 *
 * الترتيب المعتمد: تُرسم النسخة المقبولة من التشغيل السابق فوراً عند الإقلاع،
 * ثم يحلّ محلها رد الشبكة حين يصل. النسخة **غير مرشَّحة**: تُخزَّن كما وصلت من
 * الحمولة، والترشيح (الإظهار، الأطفال، البروفايل) يجري عند الرسم، فتبديل
 * البروفايل لا يحتاج نسخة ثانية على القرص.
 *
 * ولا يُخزَّن إلا ما مرّ بكل الفحوص: الحمولة المقبولة وحدها تصل إلى
 * [com.cinematixapp.app.data.ContentRepository] وهي التي تنادي الكتابة. ويُوسم
 * الملف بإصدار الإسقاط ([ContentCard.PROJECTION_VERSION]) وعدد الكروت، فنسخة
 * كُتبت قبل رفع الإصدار أو ملف اقتُطع في منتصف الكتابة يُرفضان عند القراءة
 * ولا يُرسمان — الشاشات تنتظر الشبكة بدل أن ترسم أصفاراً.
 *
 * التخزين ملف واحد مضغوط في مجلد التطبيق الخاص (`home_catalog_v2.json.gz`)،
 * لا Room ولا هجرة قاعدة بيانات. الكتابة ذرّية: ملف مؤقت ثم إعادة تسمية،
 * فانقطاع في منتصف الكتابة لا يترك ملفاً نصف صالح.
 */
class HomeCatalogCache(context: Context) {

    /**
     * [revision] هو رقم إصدار المحتوى الذي جُلبت عنده هذه النسخة، أو null
     * لنسخة كُتبت قبل وجود الرقم. النسخة لا تُعدّ حالية إلا إذا طابق الرقم
     * رقم الخادم: «قديمة على القرص» و«حالية» ليسا الشيء نفسه
     */
    data class Payload(val items: List<Content>, val savedAtMs: Long, val version: Int, val revision: Long? = null)

    private val gson = Gson()
    private val file = File(context.filesDir, FILE_NAME)
    private val tempFile = File(context.filesDir, "$FILE_NAME.tmp")
    private val legacyFile = File(context.filesDir, LEGACY_FILE_NAME)

    fun read(): Payload? {
        // ملف 171 وما قبله: قائمة عارية بلا وسم. لا يُهمل، لأن من يحدّث من
        // 171 إلى 172 يستحق أن يرسم من نسخته بدل أن ينتظر الشبكة في أول
        // تشغيل. الكروت فيه مرّت بفحوص الحمولة نفسها (الإصدار ٢ لكل كرت)،
        // فيُقرأ ويُحوَّل إلى الصيغة الموسومة ثم يُحذف
        if (legacyFile.exists()) {
            readLegacy()?.let { return it }
        }
        if (!file.exists()) return null
        return try {
            val type = object : TypeToken<List<Content>>() {}.type
            val json = GZIPInputStream(file.inputStream().buffered()).use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }
            val root = gson.fromJson(json, JsonObject::class.java) ?: return null
            val version = root.get("v")?.asInt ?: -1
            if (version != ContentCard.PROJECTION_VERSION) {
                drop("projection $version != ${ContentCard.PROJECTION_VERSION}")
                return null
            }
            val itemsJson = root.get("items") ?: run {
                drop("no items")
                return null
            }
            val items: List<Content> = gson.fromJson(itemsJson, type) ?: emptyList()
            val declared = root.get("cardCount")?.asInt ?: -1
            if (items.isEmpty() || items.size != declared) {
                drop("cardCount $declared != ${items.size}")
                return null
            }
            // كل كرت يحمل معرّفاً: كرت بلا معرّف يعني ملفاً كُتب ناقصاً أو
            // تحويلاً فسد، فلا يُرسم
            if (items.any { it.safeId.isBlank() }) {
                drop("cards without an id")
                return null
            }
            Payload(
                items = items,
                savedAtMs = root.get("savedAtMs")?.asLong ?: file.lastModified(),
                version = version,
                revision = if (root.has("revision")) root.get("revision").asLong else null
            )
        } catch (e: Exception) {
            // ملف تالف (بناء سابق، أو كتابة انقطعت) يُحذف بدل أن يعطّل الإقلاع
            android.util.Log.w("HomeCatalogCache", "Cache unreadable, dropping it: ${e.message}")
            file.delete()
            null
        }
    }

    /** نسخة 171: قائمة بلا وسم. تُقبل بشرط أن كل كرت يحمل معرّفاً. */
    private fun readLegacy(): Payload? {
        return try {
            val type = object : TypeToken<List<Content>>() {}.type
            val json = GZIPInputStream(legacyFile.inputStream().buffered()).use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            }
            val items: List<Content> = gson.fromJson(json, type) ?: emptyList()
            if (items.isEmpty() || items.any { it.safeId.isBlank() }) {
                legacyFile.delete()
                return null
            }
            val savedAt = legacyFile.lastModified()
            write(items, ContentCard.PROJECTION_VERSION)
            legacyFile.delete()
            android.util.Log.d("HomeCatalogCache", "Legacy copy adopted: ${items.size} items")
            Payload(items, savedAt, ContentCard.PROJECTION_VERSION)
        } catch (e: Exception) {
            android.util.Log.w("HomeCatalogCache", "Legacy copy unreadable: ${e.message}")
            legacyFile.delete()
            null
        }
    }

    fun write(
        items: List<Content>,
        version: Int = ContentCard.PROJECTION_VERSION,
        revision: Long? = null
    ) {
        if (items.isEmpty()) return
        try {
            val type = object : TypeToken<List<Content>>() {}.type
            val envelope = JsonObject().apply {
                addProperty("v", version)
                addProperty("savedAtMs", System.currentTimeMillis())
                addProperty("cardCount", items.size)
                // الرقم يُكتب مع الكروت في نفس الملف: نسخة بلا رقمها لا
                // تعرف عمرها، فتكون «حالية» بالخطأ
                revision?.let { addProperty("revision", it) }
                add("items", gson.toJsonTree(items, type))
            }
            GZIPOutputStream(tempFile.outputStream().buffered()).use { output ->
                output.write(gson.toJson(envelope).toByteArray(Charsets.UTF_8))
            }
            if (!tempFile.renameTo(file)) {
                tempFile.copyTo(file, overwrite = true)
                tempFile.delete()
            }
            android.util.Log.d(
                "HomeCatalogCache",
                "Catalog cached: ${items.size} items v$version, ${file.length() / 1024} KB on disk"
            )
        } catch (e: Exception) {
            android.util.Log.w("HomeCatalogCache", "Cache write failed: ${e.message}")
        }
    }

    fun clear() {
        file.delete()
        tempFile.delete()
        legacyFile.delete()
    }

    private fun drop(reason: String) {
        android.util.Log.w("HomeCatalogCache", "Cache rejected ($reason), dropping it")
        file.delete()
    }

    private companion object {
        const val FILE_NAME = "home_catalog_v2.json.gz"
        const val LEGACY_FILE_NAME = "home_catalog_v1.json.gz"
    }
}
