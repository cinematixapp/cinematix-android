package com.cinematixapp.app.data

import android.net.Uri
import android.util.Log
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.size.pxOrElse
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
 * الفشل: إن لم يستجب wsrv تُعاد الصورة الأصلية، فلا تظهر شاشة فارغة. وبعد
 * ثلاثة إخفاقات متتالية يتوقف اللفّ عشر دقائق، حتى لا يدفع كل جهاز محجوب
 * ثمن محاولة فاشلة مع كل صورة.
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

        val result = chain.proceed(request.newBuilder().data(wrapped).build())
        if (result !is ErrorResult) {
            consecutiveFailures.set(0)
            return result
        }

        // wsrv لم يستجب: الأصلية بدل لا شيء
        onFailure()
        Log.w(TAG, "wsrv failed, original URL instead: ${result.throwable.message}")
        return chain.proceed(request)
    }

    private fun onFailure() {
        if (consecutiveFailures.incrementAndGet() < FAILURES_BEFORE_DISABLE) return
        consecutiveFailures.set(0)
        disabledUntil.set(System.currentTimeMillis() + DISABLE_MS)
        Log.w(TAG, "wsrv unreachable; original URLs for ${DISABLE_MS / 60_000} minutes")
    }

    private companion object {
        const val TAG = "WsrvImage"
        const val FAILURES_BEFORE_DISABLE = 3
        const val DISABLE_MS = 10 * 60 * 1000L
    }
}
