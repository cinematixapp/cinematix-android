package com.cinematixapp.app

import android.app.Application
import android.util.Log
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.cinematixapp.app.ads.AdController
import com.cinematixapp.app.data.ContentRepository
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.DownloadsRepository
import com.cinematixapp.app.data.RemoteImageInterceptor
import com.cinematixapp.app.data.WatchlistSync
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

        // لغة العملية مرة واحدة، على الخيط الرئيسي: wrap لا يكتبها بعد الآن
        com.cinematixapp.app.util.AppLanguage.applyDefaultLocale(this)

        // مسؤول الأخطاء أولاً: أي انهيار من هذه اللحظة يُبلَّغ ويُكتب
        ErrorReporter.install(this)
        // يقرأ رقم النسخة وينظّف ما يجب قبل أن يُفتح Firestore
        val deepClean = runCatching { StorageMaintenance.begin(this) }.getOrDefault(false)

        applicationScope.launch {
            // بعد تحديث النسخة مرة واحدة: الكاش كله يُبنى من جديد، قبل
            // Coil وقبل المشغّل حتى لا يُحذف تحت أيديهما
            if (deepClean) {
                step("storage") { StorageMaintenance.wipeCaches(this@CinematixApplication) }
            }
            // الكتالوج أولاً: هو ما يرسم أول إطار، وكل خطوة معزولة حتى لا
            // يُسقط فشل واحد (إعلانات، صور، إشعارات) بقية الإقلاع
            step("catalog") {
                DataSource.get()
                ContentRepository.getInstance().warmUp(this@CinematixApplication)
            }
            // فهرس الحلقة في كوروتين خاص به لا في الطابور المتسلسل: وضعه في
            // الطابور كان يُؤخّر Coil وشاشة أولى لا علاقة لها به
            // هجرة معرّفات الحلقات: بعد أن يصبح الفهرس جاهزاً، يُعاد كتابة
            // سجلّات المشاهدة بالمعرّف الدقيق بدل المقصوص
            launch {
                runCatching {
                    val row = com.cinematixapp.app.data.remote.SupabaseContentRow
                    var waited = 0L
                    while (!row.isEpisodeIndexReady() && waited < 20_000L) {
                        kotlinx.coroutines.delay(250)
                        waited += 250
                    }
                    row.episodeIndexSnapshot()?.let { index ->
                        com.cinematixapp.app.PreferencesManager
                            .getInstance(this@CinematixApplication)
                            .migrateEpisodeIds(index)
                    }
                }
            }
            // مسار الكاش فقط. البناء نفسه يبدأ من onPayloadApplied بعد أن
            // يصبح builtAt معروفاً: بناء قبل ذلك كان يُنتج ملفاً لا يُقرأ
            step("episode-index-path") {
                com.cinematixapp.app.data.remote.SupabaseContentRow.initCache(
                    java.io.File(cacheDir, "episode-index.tsv"),
                    com.cinematixapp.app.data.ContentRepository.getInstance().appliedBuiltAt()
                )
            }
            // خروج لم تكتمل تصفيته على الخادم: يُعاد هنا، لا عند فتح
            // صفحة الحساب فقط — من لا يفتحها كانت جلسةه تبقى حيّة للأبد
            step("signout-cleanup") {
                com.cinematixapp.app.data.SignOutCleanup.resumeIfPending(this@CinematixApplication)
            }
            step("coil") { setupCoil() }
            // انهيارات الإقلاع السابق: تُرسل مرة واحدة هنا، وما لا يُرسل يبقى
            // في الملف حتى الإقلاع التالي
            // في كوروتين خاص بها، لا في هذا الطابور المتسلسل: الإرسال ينتظر
            // الشبكة حتى عشرة ثوانٍ للسجل الواحد، وكان يؤخّر الجلسة وFCM
            // والإعلانات خلفه بلا سبب — ولا شيء منها يعتمد عليه
            applicationScope.launch {
                step("crashes") {
                    com.cinematixapp.app.data.CrashUploader.flush(this@CinematixApplication)
                }
            }
            // تسجيل هذا الجهاز في جلسات الحساب أو نبضه. لا يمنع شيئاً ولا
            // يُعطّل الإقلاع: الخادم قد يكون غير متاح، والدخول لا يمرّ من هنا
            step("session") {
                com.cinematixapp.app.data.remote.PlayEndpoint.attach(this@CinematixApplication)
                // الإطلاق خارج أي شرط: من يدخل أثناء التشغيل يجب أن يلحق بالحلقة
                applicationScope.launch {
                    com.cinematixapp.app.data.SessionRegistry.heartbeat(this@CinematixApplication)
                    // نبضة دورية بنفس إيقاع تجديد الرمز تقريباً. تعمل ما دامت
                    // العملية حيّة، وتتخطى النبضة حين لا جلسة
                    while (true) {
                        kotlinx.coroutines.delay(45 * 60 * 1000L)
                        if (!com.cinematixapp.app.data.remote.GatewayClient.hasSession()) continue
                        com.cinematixapp.app.data.SessionRegistry.heartbeat(this@CinematixApplication)
                    }
                }
            }
            step("fcm") { FirebaseMessaging.getInstance().subscribeToTopic("all_users") }
            step("ads") {
                AdController.provider.initialize(this@CinematixApplication, "")
                AdController.provider.loadRewarded(this@CinematixApplication)
            }
            step("downloads") { DownloadsRepository.init(applicationContext) }
            // مسار التهيئة الوحيد للملفات: ملف الجهاز القديم يصير ملفاً محلياً
            // مرة واحدة، ثم تُجلب ملفات الحساب إن كان هناك حساب. يسبق هجرة
            // القائمة لأنها تحتاج ملفاً نشطاً
            // قبل أي قراءة للهوية: علامة الخروج المخزّنة تُغلق الباب، وإلا أحيت
            // جلسة نجت من انهيار الحساب عند أول إقلاع.
            step("session-marker") {
                try {
                    val marked = com.cinematixapp.app.PreferencesManager
                        .getInstance(this@CinematixApplication).signedOutMarker()
                    com.cinematixapp.app.data.AccountSession.restoreSignedOutBlock(marked)
                } catch (e: Exception) {
                    Log.w("CinematixApp", "sign-out marker unreadable: ${e.message}")
                }
            }
            step("profiles") {
                try {
                    com.cinematixapp.app.data.ProfileRepository.getInstance().bootstrap(
                        this@CinematixApplication,
                        com.cinematixapp.app.data.AccountSession.cachedUid()
                    )
                } catch (e: Exception) {
                    Log.w("CinematixApp", "Profile bootstrap skipped: ${e.message}")
                }
            }
            // هجرة قائمة الجهاز إلى الحساب مرة واحدة في عمر الجهاز (انظر WatchlistSync)
            step("watchlist") {
                applicationScope.launch {
                    try {
                        WatchlistSync.migrateIfNeeded(
                            PreferencesManager.getInstance(applicationContext),
                            DataSource.get()
                        )
                    } catch (e: Exception) {
                        Log.w("CinematixApp", "Watchlist migration skipped: ${e.message}")
                    }
                }
            }
            // لا تسخين لصور شاشة الاكتشاف: عرضها يُحسب من الشبكة ثلاثية الأعمدة
            // ويتغيّر مع الكثافة، وتسخينها بعرض ثابت يخطئ الدلو على أجهزة كاملة
            // فينزّل صوراً لشاشة قد لا يفتحها المستخدم
        }
    }

    private inline fun step(name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e("CinematixApp", "Init step '$name' failed: ${e.message}")
        }
    }

    /**
     * وكيل الصور مفعّل ما لم تُضبط القيمة في اللوحة على false.
     * بلا قيمة في اللوحة (VALUE_SOURCE_STATIC) يبقى مفعّلاً: هو الافتراضي،
     * والإطفاء قرار يُتخذ هناك لا في الكود.
     */
    private fun imageProxyEnabled(): Boolean = try {
        val rc = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
        val value = rc.getValue(KEY_USE_IMAGE_PROXY)
        if (value.source ==
            com.google.firebase.remoteconfig.FirebaseRemoteConfig.VALUE_SOURCE_STATIC
        ) {
            true
        } else {
            rc.getBoolean(KEY_USE_IMAGE_PROXY)
        }
    } catch (e: Exception) {
        Log.w("CinematixApp", "Image proxy flag unreadable, assuming on: ${e.message}")
        true
    }

    private fun setupCoil() {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            // بلا هذا الرأس يقدّم TMDB صيغة jpeg: 37,889 بايت مقابل 26,482
            // لنفس الصورة بصيغة webp. Coil لا يرسل Accept من نفسه
            .addInterceptor { chain ->
                val request = chain.request()
                if (request.header("Accept") != null) {
                    chain.proceed(request)
                } else {
                    chain.proceed(
                        request.newBuilder()
                            .header("Accept", "image/webp,image/*;q=0.9")
                            .build()
                    )
                }
            }
            .build()

        val imageLoader = ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            // كل صورة بعيدة تمرّ من هنا: العرض والتحويل إلى wsrv في مكان واحد
            .components {
                // مقاس TMDB يُطبَّق دائماً؛ مفتاح Remote Config يتحكم بوكيل wsrv
                // وحده، فسوق يقيّد wsrv لا ينتظر إصداراً ولا يخسر التحسين المجاني
                add(RemoteImageInterceptor(proxyEnabled = imageProxyEnabled()))
            }
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.40).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    // التعديل: تقليل المساحة إلى 50 ميجابايت بدلاً من 100 لتقليل التضخم
                    .maxSizeBytes(50 * 1024 * 1024)
                    .build()
            }
            // الملصقات ثابتة المحتوى: تُستبدل بصورة جديدة لا تُعدَّل في مكانها،
            // وسياسة الأصل (تخزين Firebase الافتراضية تمنع الكاش) كانت تجعل
            // كل عودة إلى البطاقة تنزيلاً جديداً
            .respectCacheHeaders(false)
            .crossfade(true)
            // بلا عنصر نائب وبلا صورة خطأ: المساحة تبقى فارغة بلون البطاقة
            // نفسها حتى تصل الصورة. أي شيء نرسمه هنا يُقرأ كخطأ أو كتحميل
            // مصطنع، والبطاقة الفارغة أصدق من رمز
            .build()
        Coil.setImageLoader(imageLoader)
    }

    private companion object {
        const val KEY_USE_IMAGE_PROXY = "use_image_proxy"
    }
}