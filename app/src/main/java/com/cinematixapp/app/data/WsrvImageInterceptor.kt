package com.cinematixapp.app.data

import android.net.Uri
import android.util.Log
import coil.intercept.Interceptor
import coil.network.HttpException
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.size.pxOrElse
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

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
 * الفشل: 4xx يعني أن هذه الصورة بالذات ميتة، فلا يُحتسب في القاطع. يُحتسب
 * IOException و5xx فقط، أي أن الوكيل نفسه هو المتعطّل. وبعد ثلاثة إخفاقات
 * متتالية يتوقف اللفّ عشر دقائق.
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
            // إلغاء المهلة يلغي نداء OkHttp نفسه، فلا يبقى طلب معلّق في الخلفية
            onFailure()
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
            // الوكيل ردّ (4xx): هو حيّ، وهذه الصورة هي الميتة
            consecutiveFailures.set(0)
        }
        Log.w(TAG, "wsrv failed, original URL instead: ${result.throwable.message}")
        return chain.proceed(request)
    }

    /** هل الخطأ يعني أن الوكيل ساقط، لا أن الصورة نفسها مفقودة؟ */
    private fun isProxyDown(error: Throwable?): Boolean {
        var cause: Throwable? = error
        var depth = 0
        while (cause != null && depth < 5) {
            // قبل IOException: HttpException يرثها، و4xx منها ليس سقوطاً
            if (cause is HttpException) return cause.response.code in 500..599
            if (cause is IOException) return true
            cause = cause.cause.takeIf { it !== cause }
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
