package com.cinematixapp.app.data

import android.net.Uri
import android.util.Log
import coil.intercept.Interceptor
import coil.network.HttpException
import com.google.firebase.crashlytics.FirebaseCrashlytics
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.size.pxOrElse
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException

/**
 * يمرّر كل صورة بعيدة عبر [ImageUrls] بعرض الشريحة التي تُرسم فيها فعلاً.
 *
 * لماذا اعتراض بدل تعديل كل موضع: هناك خمسة وعشرون ملفاً يرسم صوراً، وأي موضع
 * جديد يُنسى يبقى بطيئاً بلا أن يلاحظه أحد. هنا كل طلب يمرّ من نفس النقطة،
 * والمقاس يأتي من Coil نفسه (مقاس الشريحة بالبكسل) لا من رقم مكتوب بيد.
 *
 * الكاش: الرابط النهائي (دلو TMDB أو غلاف wsrv) هو مفتاح الكاش على القرص وفي
 * الذاكرة، لأن Coil يقرأ الكاش بعد هذا الاعتراض لا قبله.
 *
 * [proxyEnabled] من Remote Config ويتحكم بوكيل wsrv وحده: مقاس TMDB يُطبَّق
 * دائماً لأنه لا يمرّ بخدمة خارجية. إطفاء الوكيل لا يمنع تحسيناً مجانياً.
 *
 * الفشل: محاولة ثانية واحدة بعد مهلة قصيرة على الرابط الأصلي، ثم يُترك الفشل
 * يظهر كعنصر نائب. Coil لا يعيد المحاولة من نفسه، فبلا هذا تبقى البطاقة فارغة
 * حتى تُعاد دورة العرض.
 *
 * الزمن: للوكيل سقف خاص به أقصر من مهلة عميل الصور (30 ثانية). خدمة تقبل
 * الطلب ثم تسكت ليست أسوأ من خدمة ساقطة فقط، بل أسوأ: كل صورة تنتظر السقف
 * قبل أن تعود إلى أصلها.
 *
 * القاطع: يُحتسب فيه سقوط الوكيل فقط — تعذّر الاتصال به (خطأ اتصال أو DNS أو
 * TLS) أو 5xx منه. لا يُحتسب 4xx (الصورة هي الميتة)، ولا المهلة (الشبكة بطيئة
 * لا الوكيل ساقط).
 */
class RemoteImageInterceptor(
    private val proxyEnabled: Boolean = true
) : Interceptor {

    private val consecutiveFailures = AtomicInteger(0)

    /** سقف أثر الأخطاء في الجلسة: بضعة أسطر تكفي، والملصق السيئ يظهر كسطر لا كبطاقة فارغة */
    private val breadcrumbs = AtomicInteger(0)
    private val disabledUntil = AtomicLong(0L)

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request

        val url = when (val data = request.data) {
            is String -> data
            is Uri -> data.toString()
            else -> null
        }

        val width = chain.size.width.pxOrElse { ImageUrls.DEFAULT_WIDTH }
        val proxyAllowed = proxyEnabled && System.currentTimeMillis() >= disabledUntil.get()
        val target = url?.let { ImageUrls.resolve(it, width, proxyAllowed) }

        // مفتاح واحد للصورة عند هذه الشريحة، أيّاً كان الطريق: الوكيل أو الأصل
        val cacheKey = url?.let { ImageUrls.cacheKey(it, width) }.orEmpty()

        val first = if (target != null) {
            request.newBuilder()
                .data(target)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .build()
        } else {
            request
        }
        val firstIsProxy = target != null && ImageUrls.isProxyUrl(target)

        val firstResult: ImageResult? = if (firstIsProxy) {
            withTimeoutOrNull(WSRV_TIMEOUT_MS) { chain.proceed(first) }
        } else {
            chain.proceed(first)
        }

        if (firstResult != null && firstResult !is ErrorResult) {
            consecutiveFailures.set(0)
            return firstResult
        }

        // فشل (أو سكت الوكيل حتى السقف): لا يُحتسب في القاطع إلا سقوط حقيقي
        if (firstIsProxy && firstResult != null) {
            if (isProxyDown(firstResult.throwable)) onFailure() else consecutiveFailures.set(0)
        }
        Log.w(TAG, "image failed, one retry: ${firstResult?.throwable?.message ?: "timeout"}")
        logBreadcrumb(url, firstResult?.throwable)

        // محاولة ثانية واحدة بعد مهلة قصيرة: قد يكون الفشل عابراً، وCoil لا
        // يعيد المحاولة بنفسه فيبقى العنصر نائباً بلا سبب ظاهر
        delay(RETRY_DELAY_MS)
        // الإعادة على الرابط الأصلي بنفس مفتاح الكاش: بلا هذا تُخزَّن الصورة
        // تحت مفتاح ثانٍ فيعود الطلب من الشبكة كلما عُرضت البطاقة
        val retry = request.newBuilder()
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .build()
        val second = chain.proceed(retry)
        if (second !is ErrorResult) consecutiveFailures.set(0)
        return second
    }

    /**
     * هل الخطأ يعني أن الوكيل ساقط، لا أن الصورة نفسها مفقودة ولا أنه بطيء؟
     *
     * الفحص الصريح لـ HttpException هو ما يمنع 4xx من العدّ: في coil-base
     * 2.7.0 يرث RuntimeException لا IOException، فلو «بُسِّط» هذا لاحقاً إلى
     * فحص IOException عام لسقط تصنيف 5xx بلا أن يلاحظ أحد. والمهلة (وبطء القراءة)
     * لا تُعدّ سقوطاً: السقف الزمني يتكفّل بها.
     */
    private fun isProxyDown(error: Throwable?): Boolean {
        var cause: Throwable? = error
        var depth = 0
        while (cause != null && depth < 5) {
            val current = cause
            when {
                current is HttpException -> return current.response.code in 500..599
                current is ConnectException -> return true
                current is UnknownHostException -> return true
                current is NoRouteToHostException -> return true
                current is SSLException -> return true
            }
            cause = current.cause.takeIf { it !== current }
            depth++
        }
        return false
    }

    /**
     * سطر واحد في تقرير الأعطال لكل صورة تفشل، بسقف في الجلسة. يُكتب من خيط
     * الصور لا من الخيط الرئيسي، ولا يُسقط الصورة إن غاب Firebase.
     */
    private fun logBreadcrumb(url: String?, error: Throwable?) {
        if (url.isNullOrEmpty()) return
        if (breadcrumbs.incrementAndGet() > MAX_BREADCRUMBS) return
        try {
            val reason = error?.let { it::class.java.simpleName } ?: "timeout"
            FirebaseCrashlytics.getInstance().log("image failed: ${url.take(120)} :: $reason")
        } catch (e: Exception) {
            // تسجيل الأعطال لا يُسقط الصور أبداً
        }
    }

    private fun onFailure() {
        if (consecutiveFailures.incrementAndGet() < FAILURES_BEFORE_DISABLE) return
        consecutiveFailures.set(0)
        disabledUntil.set(System.currentTimeMillis() + DISABLE_MS)
        Log.w(TAG, "wsrv unreachable; original URLs for ${DISABLE_MS / 60_000} minutes")
    }

    private companion object {
        const val TAG = "RemoteImage"

        /** أقصر من مهلة عميل الصور (30 ثانية) بفارق واضح */
        const val WSRV_TIMEOUT_MS = 8_000L

        /** مهلة المحاولة الثانية: عابرة تكفي، وطويلة تكفي لشبكة بطيئة */
        const val RETRY_DELAY_MS = 400L

        /** بضعة أسطر في الجلسة: يكفي لرؤية ملصق سيئ، ولا يغرق التقرير */
        const val MAX_BREADCRUMBS = 5

        const val FAILURES_BEFORE_DISABLE = 3
        const val DISABLE_MS = 10 * 60 * 1000L
    }
}
