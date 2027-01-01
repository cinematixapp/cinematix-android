package com.cinematixapp.app.data.remote

import android.util.Log
import com.cinematixapp.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.realtime.selectAsFlow
import kotlinx.coroutines.flow.mapNotNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/**
 * رقم إصدار المحتوى على الخادم: سؤال واحد صغير يجيب «هل نسختي على هذا الجهاز
 * هي النسخة الحالية؟».
 *
 * القاعدة: صف واحد في `content_revision` يزيد واحداً مع كل كتابة على `content`
 * (تعبئة من مشغّل على الجدول نفسه، فلا يعتمد على أن يتذكّر البانل أن يزيده).
 * الأقسام والمواسم والحلقات كلها داخل صفوف `content`، فزيادة واحدة تغطّيها.
 *
 * [read] تُرجع null عند أي فشل أو مهلة: «لا أعرف» ليست «الحالي»، ومن يناديها
 * يقرّر ما يعرضه على هذا الأساس.
 */
object SupabaseRevision {

    private const val TAG = "SupabaseRevision"
    private const val CONNECT_TIMEOUT_MS = 2_000L
    private const val READ_TIMEOUT_MS = 2_500L

    /** سقف الانتظار الكلي: الرقم يُقرأ ليجعل الإقلاع أسرع، لا ليعطّله. */
    const val READ_BUDGET_MS = 2_500L

    private val baseUrl: String get() = BuildConfig.CATALOG_SUPABASE_URL.trim().trimEnd('/')
    private val apiKey: String get() = BuildConfig.CATALOG_SUPABASE_KEY.trim()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(READ_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()
    }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && apiKey.isNotEmpty()

    /**
     * تدفق تغيّر الرقم. كل كتابة على `content` ترفعه، فيصل الحدث هنا — وهذا
     * هو الاشتراك الحي كله: إشارة واحدة، وهي نفسها التي يقرأها الإقلاع، فلا
     * يمكن أن يقول حدث حي شيئاً ويقول الرقم غيره
     */
    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    fun changes(): kotlinx.coroutines.flow.Flow<Long> =
        SupabaseClient.client.from("content_revision")
            .selectAsFlow<Row, String>(primaryKey = Row::id)
            .mapNotNull { rows -> rows.firstOrNull()?.revision }

    @kotlinx.serialization.Serializable
    data class Row(val id: String = "current", val revision: Long = 0L)

    /** الرقم الحالي، أو null إن لم يُقرأ (شبكة، مهلة، صف غائب). */
    suspend fun read(budgetMs: Long = READ_BUDGET_MS): Long? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        try {
            withTimeoutOrNull(budgetMs) {
                val request = Request.Builder()
                    .url("$baseUrl/rest/v1/content_revision?id=eq.current&select=revision")
                    .header("apikey", apiKey)
                    .header("Authorization", "Bearer $apiKey")
                    .header("Accept", "application/json")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "content_revision http=${response.code}")
                        return@withTimeoutOrNull null
                    }
                    val rows = JSONArray(response.body?.string().orEmpty())
                    if (rows.length() == 0) return@withTimeoutOrNull null
                    rows.optJSONObject(0)?.optLong("revision", -1L)?.takeIf { it >= 0L }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "content_revision failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }
}
