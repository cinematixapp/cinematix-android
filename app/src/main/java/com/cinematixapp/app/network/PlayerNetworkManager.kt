package com.cinematixapp.app.network

import okhttp3.ConnectionSpec
import okhttp3.JavaNetCookieJar
import okhttp3.OkHttpClient
import java.net.CookieManager
import java.net.CookiePolicy
import java.util.concurrent.TimeUnit

/**
 * عميل الشبكة المستخدم في تشغيل الفيديو.
 *
 * ملاحظة أمنية: كان هذا العميل سابقاً يقبل أي شهادة TLS (trust-all + hostnameVerifier
 * يعيد true دائماً)، أي أن أي طرف على الشبكة كان يستطيع حقن المحتوى. أُزيل ذلك
 * بالكامل وأصبح التحقق من الشهادات هو التحقق الافتراضي للنظام.
 */
object PlayerNetworkManager {
    private val cookieManager = CookieManager().apply {
        setCookiePolicy(CookiePolicy.ACCEPT_ALL)
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(JavaNetCookieJar(cookieManager))
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectionSpecs(
                listOf(
                    ConnectionSpec.MODERN_TLS,
                    ConnectionSpec.COMPATIBLE_TLS,
                    ConnectionSpec.CLEARTEXT
                )
            )
            .build()
    }
}
