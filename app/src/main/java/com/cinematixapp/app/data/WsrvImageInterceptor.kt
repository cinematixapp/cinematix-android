package com.cinematixapp.app.data

import android.net.Uri
import android.util.Log
import coil.intercept.Interceptor
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.size.pxOrElse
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
 * الكاش: الرابط الملفوف هو مفتاح الكاش على القرص وفي الذاكرة، لأن Coil يقرأ
 * الكاش بعد هذا الاعتراض لا قبله.
 *
 * الزمن: للوكيل سقف خاص به أقصر من مهلة عميل الصور (30 ثانية). خدمة تقبل
 * الطلب ثم تسكت ليست أسوأ من خدمة ساقطة فقط، بل أسوأ: كل صورة تنتظر السقف
 * قبل أن تعود إلى أصلها.
 *
 * القاطع: يُحتسب فيه سقوط الوكيل فقط — تعذّر الاتصال به (خطأ اتصال أو DNS أو
 * TLS) أو 5xx منه. لا يُحتسب 4xx (الصورة هي الميتة)، ولا المهلة (الشبكة بطيئة
 * لا الوكيل ساقط). إطفاء الوكيل على شبكة بطيئة يجعل التطبيق ينزّل الأصول
 * الكاملة، وهو أسوأ ما يمكن فعله بها.
 */
class WsrvImageInterceptor : Interceptor {

    private val consecutiveFailures = AtomicInteger(0)
    private val disabledUntil = AtomicLong(0L)

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        if (System.currentTimeMillis() < disabledUntil.get()) return chain.proceed(request)

        val url = when (val data = request.data) {
            is String -> data
            is Uri -> data.toString()
            else -> null
        } ?: return chain.proceed(request)

        val width = chain.size.width.pxOrElse { ImageUrls.DEFAULT_WIDTH }
        val wrapped = ImageUrls.wrap(url, width) ?: return chain.proceed(request)

        val result = withTimeoutOrNull(WSRV_TIMEOUT_MS) {
            chain.proceed(request.newBuilder().data(wrapped).build())
        }
        if (result == null) {
            // بطء لا سقوط: لا يُحتسب في القاطع. إلغاء المهلة يلغي نداء OkHttp
            // نفسه، فلا يبقى طلب معلّق في الخلفية
            Log.w(TAG, "wsrv timed out after ${WSRV_TIMEOUT_MS}ms, original URL instead")
            return chain.proceed(request)
        }
        if (result !is ErrorResult) {
            consecutiveFailures.set(0)
            return result
        }
        if (isProxyDown(result.throwable)) {
            onFailure()
        } else {
            // الوكيل ردّ أو تأخّر: ليس سقوطاً، ويُصفّر العدّاد لأنه حيّ
            consecutiveFailures.set(0)
        }
        Log.w(TAG, "wsrv failed, original URL instead: ${result.throwable.message}")
        return chain.proceed(request)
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

    private fun onFailure() {
        if (consecutiveFailures.incrementAndGet() < FAILURES_BEFORE_DISABLE) return
        consecutiveFailures.set(0)
        disabledUntil.set(System.currentTimeMillis() + DISABLE_MS)
        Log.w(TAG, "wsrv unreachable; original URLs for ${DISABLE_MS / 60_000} minutes")
    }

    private companion object {
        const val TAG = "WsrvImage"

        /** أقصر من مهلة عميل الصور (30 ثانية) بفارق واضح */
        const val WSRV_TIMEOUT_MS = 8_000L

        const val FAILURES_BEFORE_DISABLE = 3
        const val DISABLE_MS = 10 * 60 * 1000L
    }
}
