package com.cinematixapp.app.data

import android.content.Context
import android.content.ContextWrapper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.cinematixapp.app.network.PlayerNetworkManager
import androidx.media3.datasource.okhttp.OkHttpDataSource
import java.io.File

@UnstableApi
object CinematixCacheManager {
    private var simpleCache: SimpleCache? = null
    // التعديل: تقليل المساحة لـ 130 ميجابايت لتقليل تضخم مساحة التطبيق
    private const val CACHE_SIZE: Long = 130 * 1024 * 1024 // 130 MB

    @Synchronized
    fun getCache(context: Context): SimpleCache {
        if (simpleCache == null) {
            val cacheDirectory = File(context.cacheDir, "exoplayer_media_cache")
            val evictor = LeastRecentlyUsedCacheEvictor(CACHE_SIZE)

            // إجبار المشغل على كتابة قاعدة البيانات في الـ Cache الديركتوري
            // باستخدام ContextWrapper عشان لو اتمسح الكاش، الداتا بيز تتمسح معاه
            val contextWrapper = object : ContextWrapper(context) {
                override fun getDatabasePath(name: String): File {
                    return File(cacheDir, name)
                }
            }

            val databaseProvider = StandaloneDatabaseProvider(contextWrapper)
            simpleCache = SimpleCache(cacheDirectory, evictor, databaseProvider)
        }
        return simpleCache ?: throw IllegalStateException("SimpleCache was released")
    }

    @Synchronized
    fun releaseCache() {
        simpleCache?.release()
        simpleCache = null
    }

    /**
     * ‎userAgent الفارغ يعني: لا تُرسل رأس User-Agent إطلاقاً، فيبقى ما يضعه العميل
     * نفسه — يُستعمل لمصادر يوتيوب، فرابط googlevideo لا يخصّ CDN التطبيق.
     */
    fun getCacheDataSourceFactory(
        context: Context,
        headers: Map<String, String>,
        userAgent: String? = null
    ): DataSource.Factory {
        val resolvedUserAgent = userAgent
            ?: headers["User-Agent"]
            ?: headers["user-agent"]
            ?: "TDMuaNEW999"

        val cleanHeaders = headers.filterKeys { !it.equals("User-Agent", ignoreCase = true) }

        var okHttpDataSourceFactory = OkHttpDataSource.Factory(PlayerNetworkManager.okHttpClient)
            .setDefaultRequestProperties(cleanHeaders)
        if (resolvedUserAgent.isNotEmpty()) {
            okHttpDataSourceFactory = okHttpDataSourceFactory.setUserAgent(resolvedUserAgent)
        }

        val networkFactory = DefaultDataSource.Factory(context, okHttpDataSourceFactory)

        // طبقة قراءة فقط فوق كاش التنزيلات، فتُشغَّل النسخة المنزّلة دون اتصال،
        // ولا يُكتب فيها بث عادي حتى لا تتضخم.
        val downloadCache = DownloadsRepository.getCache()
        val downloadsFirst: DataSource.Factory = if (downloadCache != null) {
            CacheDataSource.Factory()
                .setCache(downloadCache)
                .setCacheWriteDataSinkFactory(null)
                .setUpstreamDataSourceFactory(networkFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            networkFactory
        }

        return CacheDataSource.Factory()
            .setCache(getCache(context))
            .setUpstreamDataSourceFactory(downloadsFirst)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}