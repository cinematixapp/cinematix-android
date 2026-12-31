package com.cinematixapp.app.data

import android.content.Context
import android.os.Build
import com.cinematixapp.app.data.remote.GatewayClient
import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * الجلسات المفتوحة على الحساب: تسجيل هذا الجهاز، ونبضه، وقائمة الأجهزة.
 *
 * المعرّفات:
 *  - `deviceId` معرّف عشوائي يُكتب في تفضيلات التطبيق أول مرة. ليس ANDROID_ID:
 *    لا يخصّنا ولا يثبت.
 *  - `sessionId` معرّف الجلسة على هذا الجهاز، يُنشأ مع أول تسجيل ويُمحى مع
 *    الخروج. الخادم يربط الصف به، فيعرف الجهاز أي صف له ولا يُنهي صفَّ غيره.
 *
 * الفشل: لا شيء هنا يمنع الدخول. الخادم قد يكون غير متاح، والدخول نفسه لا
 * يمرّ من هذا الملف. يُعاد التسجيل عند أول فرصة تالية (إقلاع، عودة للتطبيق).
 */
object SessionRegistry {

    private const val PREFS = "session_registry"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_SESSION_ID = "session_id"
    private const val KEY_EVICTED = "evicted_device_name"
    private const val KEY_EVICTED_UNNAMED = "evicted_unnamed"
    private const val KEY_REVOKED = "session_revoked"
    private const val KEY_SIGNED_OUT_REASON = "signed_out_by_revoke"

    /** نتيجة نبضة: الجلسة حيّة، أو أُنهيت من جهاز آخر، أو تعذّر السؤال. */
    enum class State { ACTIVE, REVOKED, UNKNOWN }

    data class Session(
        val id: String,
        val deviceName: String,
        val platform: String,
        val appVersion: String,
        val lastActiveAt: String,
        val current: Boolean,
        val customName: String = ""
    ) {
        /** الاسم الذي سمّاه صاحبه، وإلا ما يقوله الجهاز عن نفسه. */
        val label: String get() = customName.ifBlank { deviceName }.ifBlank { platform }.ifBlank { "Android" }

        /** سطر النوع تحت الاسم، ويظهر فقط عندما يكون الاسم ليس هو النوع. */
        val subtitle: String get() = deviceName.ifBlank { platform }.takeIf { it.isNotBlank() && it != label } ?: ""
    }

    /**
     * اسم جهاز قابل للعرض أو لا شيء.
     *
     * الصفوف القديمة كُتبت قبل أن يُرسل الاسم، فبعضها يحمل النص «null» حرفياً
     * لأن نداءً سابقاً حوّل غياب الاسم إلى نص. عرضُه أعطى «تم إنهاء الجلسة
     * على null»، وهو ما قرأه المستخدم اسم جهاز.
     */
    private fun cleanName(raw: String?): String {
        val v = raw?.trim().orEmpty()
        if (v.isEmpty()) return ""
        val lowered = v.lowercase()
        if (lowered == "null" || lowered == "undefined" || lowered == "unknown") return ""
        return v.take(80)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun deviceId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_DEVICE_ID, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        p.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    /** المعرّف المخزَّن فقط، بلا إنشاء: يُقرأ من مسار غير معطِّل. */
    fun storedSessionId(context: Context): String? =
        prefs(context).getString(KEY_SESSION_ID, null)?.takeIf { it.isNotBlank() }

    fun sessionId(context: Context): String {
        val p = prefs(context)
        p.getString(KEY_SESSION_ID, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        p.edit().putString(KEY_SESSION_ID, created).apply()
        return created
    }

    /** خروج: الجلسة التالية جهازٌ جديد، فلا يُعاد استخدام معرّف جلسة أُنهيت. */
    fun forgetSession(context: Context) {
        prefs(context).edit().remove(KEY_SESSION_ID).remove(KEY_REVOKED).apply()
        // الحارس مرة واحدة لكل جلسة لا لكل عملية: بدونه لا يُنهى جهاز ثانٍ
        revokeHandled.set(false)
    }

    /** هل أُنهيت جلسة هذا الجهاز؟ تُقرأ عند الإقلاع قبل أي نداء. */
    fun isRevoked(context: Context): Boolean = prefs(context).getBoolean(KEY_REVOKED, false)

    /** اسم آخر جهاز أُنهيت جلسته، مرة واحدة: تقرأه الشاشة ثم يُمحى. */
    fun takeEvictedDeviceName(context: Context): String? {
        val p = prefs(context)
        val name = cleanName(p.getString(KEY_EVICTED, null))
        val unnamed = p.getBoolean(KEY_EVICTED_UNNAMED, false)
        if (name.isEmpty() && !unnamed) return null
        p.edit().remove(KEY_EVICTED).remove(KEY_EVICTED_UNNAMED).apply()
        // "" يعني: جلسة أُنهيت ولا اسم صالح لها، فتُقال الجملة عامة
        return name
    }

    fun deviceName(): String {
        val maker = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val name = when {
            maker.isEmpty() -> model
            model.startsWith(maker, ignoreCase = true) -> model
            else -> "$maker $model"
        }
        return name.trim().ifEmpty { "Android" }.take(80)
    }

    private fun payload(context: Context): Map<String, Any?> = mapOf(
        "sessionId" to sessionId(context),
        "deviceId" to deviceId(context),
        "deviceName" to deviceName(),
        "platform" to "android ${Build.VERSION.SDK_INT}",
        "appVersion" to runCatching {
            val pm = context.packageManager
            val info = pm.getPackageInfo(context.packageName, 0)
            "${info.versionName} (${info.longVersionCode})"
        }.getOrDefault("")
    )

    /**
     * تسجيل أو نبضة. نفس النداء: الخادم ينشئ الصف إن لم يجده، وهذه هي الطريقة
     * التي يحصل بها حساب قديم على صفه بلا أن يُطرد أحد.
     */
    suspend fun heartbeat(context: Context): State {
        if (!GatewayClient.hasSession()) return State.UNKNOWN
        if (isRevoked(context)) {
            applyRevoked(context)
            return State.REVOKED
        }
        return try {
            val response = GatewayClient.call("session_heartbeat", payload(context))
            when (response.optString("state")) {
                "active" -> {
                    // اسم الجهاز الذي أُنهيت جلسته ليفتح هذا مكانه. يُقرأ مرة
                    // واحدة في شاشة الحساب ثم يُمحى
                    // الخادم يرسل الاسم في النبضة التي طردت فقط، وكل نبضة بعدها
                    // تحمل null. كانت كل نبضة تكتب فوق الاسم فيُمحى قبل أن تُفتح
                    // الشاشة. الآن: null لا يمحو شيئاً، و«طُرد بلا اسم» راية
                    // مستقلة عن النص، فلا تختلط بالاسم المحفوظ
                    val hasEvictionField = response.has("evictedDeviceName") &&
                        !response.isNull("evictedDeviceName")
                    if (hasEvictionField) {
                        val evictedName = cleanName(response.optString("evictedDeviceName"))
                        prefs(context).edit()
                            .putString(KEY_EVICTED, evictedName)
                            .putBoolean(KEY_EVICTED_UNNAMED, evictedName.isEmpty())
                            .apply()
                    }
                    State.ACTIVE
                }
                "revoked" -> {
                    applyRevoked(context)
                    // الجلسة مرفوضة: المعرّف يبقى والراية تُرفع. الخادم يرفض
                    // على deviceId في كل الأحوال، فتبديل المعرّف لا يهرّب
                    // أحداً - والمحافظة عليه تجعل الطرفين متفقين
                    prefs(context).edit().putBoolean(KEY_REVOKED, true).apply()
                    State.REVOKED
                }
                else -> State.UNKNOWN
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("SessionRegistry", "heartbeat failed: ${e.message}")
            State.UNKNOWN
        }
    }

    private val revokeHandled = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * جلسة مرفوضة: الخروج مرة واحدة، بالسبب، ولا شيء غير ذلك.
     *
     * الراية وحدها كانت تُكتب ولا يقرأها أحد، فجهاز أُنهي من هاتف آخر بقي
     * يعمل ويبدو طبيعياً، وكل ما يراه أن التشغيل يُرفض. هذا ينفّذ الخروج.
     */
    suspend fun applyRevoked(context: Context) {
        if (!revokeHandled.compareAndSet(false, true)) return
        runCatching { com.cinematixapp.app.data.remote.SupabaseAuth.signOut() }
        runCatching {
            com.cinematixapp.app.PreferencesManager.getInstance(context)
                .setSignedOutMarker(true)
        }
        runCatching { prefs(context).edit().putBoolean(KEY_SIGNED_OUT_REASON, true).apply() }
    }

    /** هل خرج الجهاز بسبب جلسة أُنهيت؟ تُقرأ مرة واحدة في شاشة الدخول. */
    fun takeSignedOutReason(context: Context): Boolean {
        val p = prefs(context)
        val had = p.getBoolean(KEY_SIGNED_OUT_REASON, false)
        if (had) p.edit().remove(KEY_SIGNED_OUT_REASON).apply()
        return had
    }

    suspend fun list(context: Context): List<Session>? {
        if (!GatewayClient.hasSession()) return null
        // التسجيل قبل السؤال: قراءة القائمة كانت تُنشئ معرّف جلسة لم يُسجَّل
        // قط، فيُعرض «هذا الجهاز» على صف لا وجود له
        heartbeat(context)
        return try {
            val response = GatewayClient.call(
                "session_list",
                mapOf("sessionId" to sessionId(context), "deviceId" to deviceId(context))
            )
            val rows = response.optJSONArray("sessions") ?: return emptyList()
            buildList {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    add(
                        Session(
                            id = row.optString("id"),
                            deviceName = cleanName(row.optString("deviceName")),
                            customName = cleanName(row.optString("customName")),
                            platform = row.optString("platform"),
                            appVersion = row.optString("appVersion"),
                            lastActiveAt = row.optString("lastActiveAt"),
                            current = row.optBoolean("current", false)
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("SessionRegistry", "list failed: ${e.message}")
            null
        }
    }

    /**
     * تسمية جهاز: الاسم الذي يختاره صاحبه، ويبقى مع الصف لا مع الجهاز، فيراه
     * من أي جهاز آخر. الفراغ يمسح الاسم فيعود اسم الجهاز نفسه.
     */
    suspend fun rename(context: Context, sessionId: String, name: String): Boolean = try {
        val response = GatewayClient.call(
            "session_rename",
            mapOf("sessionId" to sessionId, "name" to name.take(60))
        )
        response.optBoolean("ok", false)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("SessionRegistry", "rename failed: ${e.message}")
        false
    }

    suspend fun end(context: Context, sessionId: String): Boolean = try {
        // الجسم يُقرأ لا الحالة وحدها: 200 بخطأ داخلها كان يمرّ كنجاح.
        // الخادم يرد { ok: true, revokedId, deviceName }، ويُقبل أي منهما
        // فاختلاف الاسم في نسخة أخرى لا يجعل الإنهاء يبدو ميتاً
        val response = GatewayClient.call("session_revoke", mapOf("sessionId" to sessionId))
        response.optBoolean("ok", false) ||
            !response.optString("revokedId").isNullOrBlank()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("SessionRegistry", "revoke failed: ${e.message}")
        false
    }
}
