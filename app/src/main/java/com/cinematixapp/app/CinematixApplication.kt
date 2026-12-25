package com.cinematixapp.app

import android.app.Application
import android.util.Log
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.cinematixapp.app.ads.AdController
import com.cinematixapp.app.data.ContentRepository
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.DownloadsRepository
import com.cinematixapp.app.data.ImageUrls
import com.cinematixapp.app.data.WsrvImageInterceptor
import com.cinematixapp.app.ui.search.DISCOVER_CATEGORIES
import com.google.android.gms.security.ProviderInstaller
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class CinematixApplication : Application() {
    private val applicationScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()

        applicationScope.launch {
            // الكتالوج أولاً: هو ما يرسم أول إطار، وكل خطوة معزولة حتى لا
            // يُسقط فشل واحد (إعلانات، صور، إشعارات) بقية الإقلاع
            step("catalog") {
                DataSource.get()
                ContentRepository.getInstance().warmUp(this@CinematixApplication)
            }
            step("coil") { setupCoil() }
            step("fcm") { FirebaseMessaging.getInstance().subscribeToTopic("all_users") }
            step("ads") {
                AdController.provider.initialize(this@CinematixApplication, "")
                AdController.provider.loadRewarded(this@CinematixApplication)
            }
            step("downloads") { DownloadsRepository.init(applicationContext) }
            step("images") {
                DISCOVER_CATEGORIES.forEach { category ->
                    // بعرض بطاقة الاكتشاف لا بعرض الشاشة: هذه صور تُرسم مربعة
                    // في شبكة، وتسخينها بحجم الشاشة يستهلك ذاكرةً وشبكةً بلا فائدة
                    val request = ImageRequest.Builder(this@CinematixApplication)
                        .data(ImageUrls.wrap(category.imageUrl, ImageUrls.WIDTH_POSTER) ?: category.imageUrl)
                        .size(ImageUrls.WIDTH_POSTER)
                        .build()
                    Coil.imageLoader(this@CinematixApplication).enqueue(request)
                }
            }
        }
    }

    private inline fun step(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e("CinematixApp", "Init step '$name' failed: ${e.message}")
        }
    }

    private fun setupCoil() {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val imageLoader = ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            // كل صورة بعيدة تمرّ من هنا: العرض والتحويل إلى wsrv في مكان واحد
            .components { add(WsrvImageInterceptor()) }
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.40).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    // التعديل: تقليل المساحة إلى 50 ميجابايت بدلاً من 100 لتقليل التضخم
                    .maxSizeBytes(50 * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)
    }
}