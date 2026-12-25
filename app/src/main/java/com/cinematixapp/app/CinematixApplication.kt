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
            setupCoil()

            try {
                FirebaseMessaging.getInstance().subscribeToTopic("all_users")
            } catch (e: Exception) {
                Log.e("CinematixApp", "Failed to subscribe to FCM topic: ${e.message}")
            }

            AdController.provider.initialize(this@CinematixApplication, "")
            AdController.provider.loadRewarded(this@CinematixApplication)
            DownloadsRepository.init(applicationContext)

            // أول رسم من القرص: لا ننتظر الشبكة على مسار الفتح
            DataSource.get()
            ContentRepository.getInstance().warmUp()

            DISCOVER_CATEGORIES.forEach { category ->
                val request = ImageRequest.Builder(this@CinematixApplication).data(category.imageUrl).build()
                Coil.imageLoader(this@CinematixApplication).enqueue(request)
            }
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