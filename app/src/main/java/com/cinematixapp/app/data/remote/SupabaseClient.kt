package com.cinematixapp.app.data.remote

import com.cinematixapp.app.BuildConfig
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp

/**
 * بيانات Supabase تُقرأ من local.properties وقت البناء (BuildConfig) ولا تُكتب في المصدر.
 *
 * مهم: مفتاح النشر (publishable key) ليس سراً، فهو يُرسل مع كل تطبيق. الحماية الحقيقية
 * لبيانات التعليقات والإشعارات تأتي من سياسات RLS في مشروع Supabase نفسه.
 */
object SupabaseClient {
    private val SUPABASE_URL: String = BuildConfig.SUPABASE_URL
    private val SUPABASE_KEY: String = BuildConfig.SUPABASE_KEY

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_KEY
    ) {
        httpEngine = OkHttp.create()
        install(Postgrest)
        install(Realtime)
        // الجلسة على Supabase هي ما يحمل هوية الحساب بعد الانتقال. لا تُستخدم
        // بعدُ في الدخول: الدخول ما زال على Firebase حتى تُنقل الشاشات
        install(Auth)
    }

    /**
     * رمز الجلسة الحالية على Supabase، أو null إن لم يكن هناك جلسة بعد.
     *
     * كل نداء إلى البوابة يرسل هذا الرمز إن وُجد؛ وإن لم يوجد يرسل رمز
     * Firebase، لأن البوابة تقبل النوعين خلال الانتقال.
     */
    suspend fun accessTokenOrNull(): String? = try {
        client.auth.currentSessionOrNull()?.accessToken
    } catch (e: Exception) {
        null
    }

    /**
     * ينتظر انتهاء تهيئة مصادقة Supabase قبل أي قراءة للجلسة.
     *
     * currentSessionOrNull() تُرجع null ما دامت الحالة Initializing، أي أن
     * «لم تُقرأ الجلسة بعد» و«لا جلسة» كانا الجواب نفسه — ومنه جاء وميض
     * بوابة الدخول على إقلاع بارد لمن هو داخل. awaitInitialization ينتظر حتى
     * تصبح الحالة Authenticated أو NotAuthenticated أو RefreshError، أي جواباً
     * حقيقياً. السقف الزمني: انتظار بلا نهاية أسوأ من جواب لا يُنتظر.
     */
    suspend fun awaitAuthReady(timeoutMs: Long = 5_000L) {
        try {
            kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                client.auth.awaitInitialization()
            }
        } catch (e: Exception) {
            // تُترك القراءة بعدها تُرجع ما هو متاح
        }
    }

    /** معرّف الحساب في Supabase، أو null إن لم تكن هناك جلسة بعد. */
    suspend fun currentUserIdOrNull(): String? = try {
        client.auth.currentSessionOrNull()?.user?.id
    } catch (e: Exception) {
        null
    }

    /** بريد الحساب في Supabase من الجلسة نفسها. */
    suspend fun currentUserEmailOrNull(): String? = try {
        client.auth.currentSessionOrNull()?.user?.email
    } catch (e: Exception) {
        null
    }

    /**
     * نفس القراءة السابقة لكن بلا suspend: الجلسة المحمّلة تُقرأ كما هي.
     * تُستخدم في المواضع غير التفاعلية (الإقلاع، المزامنة) التي لا تستطيع
     * الانتظار، و`null` فيها يعني «لا جلسة بعد» لا «لا حساب».
     */
    fun cachedUserIdOrNull(): String? = try {
        client.auth.currentSessionOrNull()?.user?.id
    } catch (e: Exception) {
        null
    }

    /** بريد الجلسة المحمّلة، بلا suspend. */
    fun cachedUserEmailOrNull(): String? = try {
        client.auth.currentSessionOrNull()?.user?.email
    } catch (e: Exception) {
        null
    }
}
