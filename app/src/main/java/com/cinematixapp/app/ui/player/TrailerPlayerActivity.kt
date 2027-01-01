// =====================================================================
// TrailerPlayer.kt
// In-app trailer player:
//   1) YouTube  -> YouTube's own embed player inside a WebView
//   2) Direct   -> any mp4 / webm / mov / m3u8 URL via Media3 (ExoPlayer)
// Ported from Karawan Cinema app v1.15 (Flutter) to plain Kotlin.
// Tested layout: landscape, black, 16:9 box that fits the screen.
// =====================================================================

// ===== [S0] package + imports =====
package com.cinematixapp.app.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import java.io.File
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.net.HttpURLConnection
import java.net.URL
import java.util.regex.Pattern
import kotlin.concurrent.thread

/**
 * خلفية النافذة: الملصق نفسه بمقاس النافذة (centerCrop) — نفس تحجيم طبقة
 * الملصق التي تُرسم فوقه، فلا يتحرك شيء ولا يتبدّل بين أول إطار والمحتوى.
 */
private class PosterBackdropDrawable(private val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0 || bitmap.isRecycled) return
        val scale = maxOf(b.width() / bitmap.width.toFloat(), b.height() / bitmap.height.toFloat())
        if (scale <= 0f) return
        val w = b.width() / scale
        val h = b.height() / scale
        src.set(
            ((bitmap.width - w) / 2f).toInt().coerceAtLeast(0),
            ((bitmap.height - h) / 2f).toInt().coerceAtLeast(0),
            ((bitmap.width + w) / 2f).toInt().coerceAtMost(bitmap.width),
            ((bitmap.height + h) / 2f).toInt().coerceAtMost(bitmap.height)
        )
        dst.set(0f, 0f, b.width().toFloat(), b.height().toFloat())
        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.clipRect(dst)
        canvas.drawBitmap(bitmap, src, dst, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Drawable")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

// ===== [S1] constants + how the app opens the player =====
class TrailerPlayerActivity : Activity() {

    companion object {
        private const val EXTRA_TRAILER = "trailer"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_POSTER = "poster"

        /** Mobile Chrome UA. A desktop UA makes YouTube show "browser not supported". */
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        /**
         * نطاق التطبيق الحقيقي. الصفحة التي نحمّلها بـ loadDataWithBaseURL تحمل هذا
         * العنوان، فيشتقّ منها المشغّل الـ Referer والـ Origin لكل طلب. لا يصحّ أن
         * يكون youtube.com: يوتيوب يرى إطاراً يستضيف نفسه ويرفض بالخطأ 152/153.
         */
        private const val SITE = "https://cinematixnow.vercel.app"

        private const val CHROME_HIDE_MS = 2_000L   // our back chip fades after 2 s
        private const val POSTER_DELAY_MS = 160L    // no poster flash on fast loads
        private const val POSTER_CAP_MS = 8_000L    // poster can never stick (direct path)
        private const val WATCHDOG_MS = 22_000L     // page never loaded -> fail
        private const val WRAPPER_WATCHDOG_MS = 14_000L  // our own page never reported ready
        private const val STALL_MS = 12_000L        // ready but never started playing
        private const val FADE_MS = 320L

        /** لون دوّار المشغّل في التطبيق (PlayerAccentBlue) — نفسه هنا */
        private val PLAYER_ACCENT = Color.parseColor("#00A7F8")

        /** Open the player. trailer = YouTube id / YouTube URL / direct video URL. */
        fun start(activity: Activity, trailer: String, title: String, poster: String? = null) {
            activity.startActivity(
                Intent(activity, TrailerPlayerActivity::class.java)
                    .putExtra(EXTRA_TRAILER, trailer)
                    .putExtra(EXTRA_TITLE, title)
                    .putExtra(EXTRA_POSTER, poster)
            )
        }

        /** ملصقات محمّلة مسبقاً، بمفتاح رابطها: أول إطار بلا انتظار */
        private val posterCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()
        private val YT_ID = Pattern.compile("(?:youtu\\.be/|/embed/|/shorts/|v=)([A-Za-z0-9_-]{11})")

        fun prefetched(url: String?): Bitmap? = url?.let { posterCache[it] }

        /** ملف الملصق على القرص: يُقرأ متزامناً قبل setContentView */
        private fun diskFile(context: Context, url: String): File =
            File(File(context.cacheDir, "trailer-poster"), posterKey(url) + ".jpg")

        /**
         * مفتاح الملصق: أول ٢٠ حرفاً من SHA-256 للرابط. hashCode() كان
         * يجعل تريلرين يتقاسمان ملفاً واحداً، فيُعرض ملصق غير هذا الفيلم
         * من القرص بلا أي خطأ ظاهر
         */
        private fun posterKey(url: String): String = try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(url.toByteArray(Charsets.UTF_8))
            digest.joinToString("") { "%02x".format(it) }.take(20)
        } catch (_: Exception) {
            // احتياط: الطول والبادئة يقلّلان التصادم، ولا يكسران شيئاً
            (url.length.toString(16) + "_" + url.take(24).replace(Regex("[^A-Za-z0-9]"), "_"))
        }

        /**
         * قراءة متزامنة: الذاكرة أولاً ثم القرص. بها يكون أول إطار للمشغّل
         * الصورة حتى لو أُعيد تشغيل العملية أو كان هذا أول فتح
         */
        fun prefetchedSync(context: Context, url: String?): Bitmap? {
            if (url.isNullOrBlank()) return null
            posterCache[url]?.let { return it }
            val f = diskFile(context, url)
            if (!f.exists()) return null
            val bmp = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() ?: return null
            posterCache[url] = bmp
            return bmp
        }

        /**
         * تحميل ملصق المشغّل قبل فتحه: صفحة التفاصيل تعرف الرابط قبل اللمس،
         * فتُحمّل الصورة هنا كي يكون أول إطار للمشغّل هو الصورة لا أسود
         */
        fun prefetch(context: Context, trailer: String?, poster: String?) {
            val raw = trailer?.trim().orEmpty()
            val id = when {
                raw.isEmpty() -> null
                Regex("^[A-Za-z0-9_-]{11}$").matches(raw) -> raw
                else -> YT_ID.matcher(raw).let { if (it.find()) it.group(1) else null }
            }
            val url = if (id != null) "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            else poster?.takeIf { it.startsWith("http") }
            if (url.isNullOrBlank() || posterCache.containsKey(url)) return
            thread(isDaemon = true) {
                var bmp: Bitmap? = null
                try {
                    val c = URL(url).openConnection() as HttpURLConnection
                    c.connectTimeout = 6000
                    c.readTimeout = 6000
                    c.instanceFollowRedirects = true
                    c.inputStream.use { bmp = BitmapFactory.decodeStream(it) }
                    c.disconnect()
                } catch (_: Exception) { }
                bmp?.let {
                    posterCache[url] = it
                    // على القرص أيضاً: الفتح التالي لا يعتمد على الشبكة
                    runCatching {
                        val f = diskFile(context, url)
                        f.parentFile?.mkdirs()
                        java.io.FileOutputStream(f).use { out ->
                            it.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        }
                    }
                }
            }
        }

        /**
         * من سياق التطبيق لا من Activity: المشغّل يُفتح من ViewModel، والسياق هناك
         * سياق تطبيق، فيحتاج علم مهمة جديدة وإلا رفض النظام startActivity.
         */
        fun startFrom(context: Context, trailer: String, title: String, poster: String? = null) {
            context.startActivity(
                Intent(context, TrailerPlayerActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(EXTRA_TRAILER, trailer)
                    .putExtra(EXTRA_TITLE, title)
                    .putExtra(EXTRA_POSTER, poster)
            )
        }
    }

    // ===== [S2] trailer value parser =====
    /**
     * Accepts:
     *   - a bare YouTube id              dQw4w9WgXcQ
     *   - any YouTube URL form           youtu.be/ID, watch?v=ID, /embed/ID, /shorts/ID
     *   - any other https URL            treated as a direct video file (mp4/m3u8/...)
     */
    private data class Src(val direct: String?, val youtubeId: String?) {
        val isEmpty: Boolean get() = direct == null && youtubeId == null
    }

    private fun parseSrc(raw: String?): Src {
        val v = raw?.trim().orEmpty()
        if (v.isEmpty()) return Src(null, null)
        if (v.startsWith("http://") || v.startsWith("https://")) {
            val u = Uri.parse(v)
            val host = u.host ?: return Src(null, null)
            if (YT_HOST.matcher(host).find()) {
                val id = youTubeId(u) ?: return Src(null, null)
                return Src(null, id)
            }
            return Src(v, null)            // a real URL that is not YouTube = video file
        }
        if (!v.contains(' ') && !v.contains('/')) return Src(null, v)   // bare id
        return Src(null, null)
    }

    private fun youTubeId(u: Uri): String? {
        if (u.host?.lowercase()?.endsWith("youtu.be") == true) {
            return u.pathSegments?.firstOrNull { it.isNotEmpty() }
        }
        u.getQueryParameter("v")?.let { if (it.isNotEmpty()) return it }
        val segs = u.pathSegments.orEmpty()
        for (key in listOf("embed", "shorts", "v", "live")) {
            val i = segs.indexOf(key)
            if (i >= 0 && i + 1 < segs.size && segs[i + 1].isNotEmpty()) return segs[i + 1]
        }
        return null
    }

    // ===== [S3] state + onCreate =====
    private val ui = Handler(Looper.getMainLooper())

    private lateinit var root: RootLayout
    private lateinit var backChip: ImageButton
    private lateinit var posterLayer: FrameLayout
    private lateinit var posterImage: ImageView

    private var src = Src(null, null)
    private var title = ""
    private var posterUrl: String? = null

    // YouTube path
    private var web: WebView? = null
    private var attempt = 0
    private var pageLoading = true
    private var failed = false
    private var lastLog = ""
    private var firstCode = ""
    private val chainLog = StringBuilder()
    private var posterShown = false
    private var posterBitmapAsked = false
    private var indicator: TrailerIndicator? = null
    private var chromeVisible = true

    // Direct path
    private var player: ExoPlayer? = null
    private var videoLayer: View? = null

    private var errorView: View? = null

    private val watchdog = Runnable { if (pageLoading && !failed) fail(lastLog.ifEmpty { "timeout" }) }
    private val chromeHide = Runnable { setChrome(false) }
    private val posterShow = Runnable { showPoster() }
    private val posterCap = Runnable { hidePoster() }
    private val firstFrame = object : Runnable {
        override fun run() {
            val p = player ?: return
            if (p.isPlaying && p.currentPosition > 0) { hidePoster(); return }
            if (!failed) ui.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        src = parseSrc(intent.getStringExtra(EXTRA_TRAILER))
        title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        posterUrl = intent.getStringExtra(EXTRA_POSTER)

        // خلفية النافذة قبل أي محتوى: نظام الرسم يرسم خلفية النافذة أولاً،
        // فحين تكون هي الملصق نفسه لا يوجد إطار واحد يسبقه لون التطبيق.
        // كانت خلفية الثيم #141B29 هي أول ما يُرى. بلا ملصق محمّل مسبقاً
        // تبقى سوداء — لون المشغّل — لا حلي.
        window.setBackgroundDrawable(
            TrailerPlayerActivity.prefetchedSync(this, primaryPosterUrl())
                ?.let { PosterBackdropDrawable(it) }
                ?: ColorDrawable(Color.BLACK)
        )

        root = RootLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            onDown = { showChrome() }          // any tap brings our chip back
        }
        setContentView(root)

        buildPosterLayer()                     // added first, sits above the video
        buildBackChip()                        // added second, sits above the poster

        // الصورة من الإطار الأول: ما حُمّل مسبقاً يُركَّب قبل أول رسم، وإلا
        // يُطلب الآن ويُركَّب عند وصوله — والمؤشر الواحد فوقه دائماً
        TrailerPlayerActivity.prefetchedSync(this, primaryPosterUrl())?.let { posterImage.setImageBitmap(it) }
        showPoster()

        when {
            src.direct != null -> startDirect(src.direct!!)
            src.youtubeId != null -> startYoutube()
            else -> showError("Trailer link is not valid", null)
        }
    }

    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null)
        web?.let { it.stopLoading(); it.destroy() }
        web = null
        player?.release()
        player = null
        super.onDestroy()
    }

    // ===== [S4] layout: 16:9 box + small auto-hiding back chip =====
    private fun buildBackChip() {
        backChip = ImageButton(this).apply {
            // أيقونة رجوع من موارد النظام: ic_menu_back ليست في android.R
            setImageResource(android.R.drawable.ic_menu_revert)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(115, 0, 0, 0))              // 45% black
            }
            contentDescription = "close"
            setOnClickListener { finish() }
        }
        val size = dp(34)
        root.addView(
            backChip,
            FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.START).apply {
                leftMargin = dp(6); topMargin = dp(6)
            }
        )
        // keep clear of a notch / camera cutout
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            (backChip.layoutParams as FrameLayout.LayoutParams).apply {
                leftMargin = dp(6) + cut.left
                topMargin = dp(6) + cut.top
            }
            backChip.requestLayout()
            insets
        }
        showChrome()
    }

    private fun showChrome() = setChrome(true)

    private fun setChrome(visible: Boolean) {
        chromeVisible = visible
        backChip.animate().alpha(if (visible) 1f else 0f).setDuration(200).start()
        backChip.isClickable = visible
        ui.removeCallbacks(chromeHide)
        if (visible) ui.postDelayed(chromeHide, CHROME_HIDE_MS)
    }

    /** A frame that measures itself as 16:9 and never crops. */
    private class AspectBox(context: Context, private val ratio: Float) : FrameLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val availW = View.MeasureSpec.getSize(widthMeasureSpec)
            val availH = View.MeasureSpec.getSize(heightMeasureSpec)
            var w = availW
            var h = (availW / ratio).toInt()
            if (h > availH) { h = availH; w = (availH * ratio).toInt() }
            super.onMeasure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
            )
        }
    }

    /** Root that reports every touch down, so a tap anywhere shows our chip. */
    private class RootLayout(context: Context) : FrameLayout(context) {
        var onDown: (() -> Unit)? = null
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) onDown?.invoke()
            return super.dispatchTouchEvent(ev)
        }
    }

    // ===== [S5] loading layer: thumbnail + spinner, fades on real playback =====
    private fun buildPosterLayer() {
        // ظاهرة من الإطار الأول: كانت GONE وشفافة وتُظهر بعد ١٦٠ مللي،
        // فيرى أسود ثم صورة. لا شيء قبل الصورة الآن
        posterLayer = FrameLayout(this).apply {
            visibility = View.VISIBLE
            alpha = 1f
            setBackgroundColor(Color.BLACK)
            isClickable = false
        }
        posterImage = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        posterLayer.addView(posterImage, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        // مؤشر واحد فقط، ٥٧dp (نحو ٣٠٪ أكبر من ٤٤dp). كان هنا مؤشران فوق
        // بعضهما — حلقة ثم دوّار — فيُرى دورانان متتاليان
        val indicator = TrailerIndicator(this)
        this.indicator = indicator
        posterLayer.addView(indicator, FrameLayout.LayoutParams(dp(57), dp(57), Gravity.CENTER))
        root.addView(posterLayer, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    /**
     * المؤشر الوحيد: قوس يدور على حلقة خافتة، ٥٧dp، بلون المشغل #00A7F8.
     * يبقى حتى يرسم الفيديو إطاره، ثم يختفي مع طبقة الملصق كلها
     */
    private inner class TrailerIndicator(context: Context) : View(context) {
        private val track = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = dp(3).toFloat()
            color = Color.argb(13, 255, 255, 255)
        }
        private val arc = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = dp(3).toFloat()
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = PLAYER_ACCENT
        }
        private var angle = 0f
        private val spin = object : Runnable {
            override fun run() {
                angle = (angle + 7f) % 360f
                invalidate()
                postDelayed(this, 16L)
            }
        }

        init { post(spin) }

        fun start() { removeCallbacks(spin); post(spin) }

        fun stop() { removeCallbacks(spin) }

        override fun onDetachedFromWindow() {
            removeCallbacks(spin)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            val r = (minOf(width, height) - arc.strokeWidth) / 2f
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawCircle(cx, cy, r, track)
            canvas.drawArc(cx - r, cy - r, cx + r, cy + r, angle, 100f, false, arc)
        }
    }

    private fun showPoster() {
        if (failed) return
        posterShown = true
        posterLayer.visibility = View.VISIBLE
        posterLayer.alpha = 1f
        indicator?.start()
        // في مسار يوتيوب يبقى الملصق حتى "playing"، لا مؤقتاً — وإلا ظهر المشغّل
        // فارغاً أو سوداء في المنتصف أثناء التحميل
        if (src.youtubeId == null) {
            ui.removeCallbacks(posterCap)
            ui.postDelayed(posterCap, POSTER_CAP_MS)
        }

        if (posterBitmapAsked) return
        posterBitmapAsked = true
        val primary = primaryPosterUrl()
        if (primary.isNullOrEmpty()) return                    // black + indicator only
        // صورة التحميل المسبق مركّبة بالفعل: لا تُطلب مرة ثانية، يكفي الأكبر
        if (posterImage.drawable != null) {
            if (src.youtubeId != null) {
                loadBitmap("https://i.ytimg.com/vi/${src.youtubeId}/maxresdefault.jpg") { hi ->
                    if (hi != null) posterImage.setImageBitmap(hi)
                }
            }
            return
        }
        // hq أولاً: موجود لكل فيديو وصغير، فيصل قبل أول رسم. ثم الأكبر إن وُجد
        loadBitmap(primary) { bmp ->
            if (bmp != null) posterImage.setImageBitmap(bmp)
            if (src.youtubeId == null) return@loadBitmap
            loadBitmap("https://i.ytimg.com/vi/${src.youtubeId}/maxresdefault.jpg") { hi ->
                if (hi != null) posterImage.setImageBitmap(hi)
            }
        }
    }

    private fun primaryPosterUrl(): String? =
        if (src.youtubeId != null) "https://i.ytimg.com/vi/${src.youtubeId}/hqdefault.jpg"
        else posterUrl

    private fun hidePoster() {
        ui.removeCallbacks(posterCap)
        if (!posterShown) return
        posterShown = false
        // المؤشر يتوقف مع اختفاء الملصق: كان يدور في الخفاء طول التشغيل
        indicator?.stop()
        posterLayer.animate().alpha(0f).setDuration(FADE_MS).withEndAction {
            posterLayer.visibility = View.GONE
        }.start()
    }

    private fun loadBitmap(url: String, done: (Bitmap?) -> Unit) {
        thread(isDaemon = true) {
            var bmp: Bitmap? = null
            try {
                // نفس مسار بقية الصور: يُطلب المقاس الذي يُرسم به لا الأصل،
                // ويُعلن WebP. كان هذا الموضع يقرأ الرابط الخام بلا مقاس
                // وبلا ترويسة، فينزل ملصق المشغل بحجمه الكامل
                val target = com.cinematixapp.app.data.ImageUrls.resolve(
                    url,
                    resources.displayMetrics.widthPixels.coerceAtLeast(720),
                    allowProxy = false
                ) ?: url
                val c = URL(target).openConnection() as HttpURLConnection
                c.setRequestProperty("Accept", "image/webp,image/*;q=0.9")
                c.connectTimeout = 8000
                c.readTimeout = 8000
                c.instanceFollowRedirects = true
                c.inputStream.use { bmp = BitmapFactory.decodeStream(it) }
                c.disconnect()
            } catch (_: Exception) { }
            runOnUiThread { done(bmp) }
        }
    }

    // ===== [S6] YouTube path: official embed page as the WebView's main URL =====
    @SuppressLint("SetJavaScriptEnabled")
    private fun startYoutube() {
        // ملء الشاشة لا صندوق ١٦:٩: على شاشة ٢٠:٩ كان الصندوق ١٦:٩ يُقاس بالارتفاع
        // فيضيق عن العرض وتظهر صورة الملصق على الجانبين. مشغل يوتيوب نفسه يضع
        // الأشرطة السوداء داخل الإطار الممتلئ، فلا يُقصّ شيء
        val box = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        // في الفهرس ٠ تحت طبقة الملصق والدوّار: كانت تُضاف بعده فتُغطّيها،
        // فلا يُرى تحضير أصلاً — يبدأ الفيديو ويظهر الملصق عند الرجوع فقط
        root.addView(box, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT, Gravity.CENTER))

        val w = WebView(this)
        box.addView(w, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        web = w

        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false   // autoplay without a first tap
            useWideViewPort = false                    // render 1:1, no zoom-out fit
            loadWithOverviewMode = false               // do not shrink the page to fit
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            userAgentString = UA
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        }
        w.setBackgroundColor(Color.BLACK)
        w.addJavascriptInterface(bridge, "KWN")
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!failed) pageLoading = true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (attempt > 0) {
                    view?.evaluateJavascript(FIT_JS, null)
                    ui.postDelayed({ inspect() }, 2000)
                }
            }

            override fun onReceivedError(
                view: WebView?, request: WebResourceRequest?, error: WebResourceError?
            ) {
                if (request == null || request.isForMainFrame) {
                    fail(error?.description?.toString() ?: "neterr")
                }
            }

            override fun onReceivedHttpError(
                view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?
            ) {
                val code = errorResponse?.statusCode ?: 0
                if (code >= 400) fail("http $code")
            }
        }

        openAttempt(0)
        showPoster()
    }

    /**
     * المحاولات بالترتيب الذي جاء في دليل التصحيح:
     *   0) صفحة نكتبها نحن على نطاق التطبيق، وداخلها iframe المشغّل الرسمي — هذه هي الحلّ
     *   1) رابط الـ embed مباشرة كصفحة رئيسية
     *   2) نفس الرابط على youtube-nocookie (بلا كوكيز ولا موافقة)
     *   3) شاشة الخطأ، وفيها «فتح في يوتيوب»
     * كل محاولة تُسجّل بالكود الذي رجع منها، والكود الأول هو الذي يُعرض للمستخدم.
     */
    private fun openAttempt(n: Int) {
        val w = web ?: return
        attempt = n
        pageLoading = true
        failed = false
        lastLog = ""
        ui.removeCallbacks(watchdog)
        when (n) {
            0 -> w.loadDataWithBaseURL(
                "$SITE/", wrapperHtml(src.youtubeId.orEmpty()), "text/html", "utf-8", null
            )
            1 -> w.loadUrl(embedUrl("www.youtube.com"))
            else -> w.loadUrl(embedUrl("www.youtube-nocookie.com"))
        }
        ui.postDelayed(watchdog, if (n == 0) WRAPPER_WATCHDOG_MS else WATCHDOG_MS)
        // كل محاولة تبدأ بالملصق والدوّار: المحاولة التالية بعد فشل كانت تبدأ
        // سوداء بلا شيء، و«إعادة المحاولة» تعيد الشاشة فارغة
        showPoster()
        showChrome()
    }

    /** المشغّل الرسمي مُخاطَباً مباشرةً — للمحاولتين ١ و٢ فقط. */
    private fun embedUrl(host: String): String =
        "https://$host/embed/${src.youtubeId}" +
            "?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=0" +
            "&iv_load_policy=3&cc_load_policy=0&enablejsapi=1" +
            "&origin=" + Uri.encode(SITE)

    /**
     * صفحتنا نحن: iframe المشغّل الرسمي وحده. عنوان الصفحة نطاق التطبيق، فكل طلب
     * يخرج من الإطار يحمل Referer و Origin صالحين — وهذا ما يمنع 152/153. هيدر
     * Referer على loadUrl لا يُصلح شيئاً لأن المشغّل يشتقّه من عنوان الصفحة.
     */
    private fun wrapperHtml(id: String): String = """
        <!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
        <style>html,body{margin:0;padding:0;height:100%;background:#000;overflow:hidden}
        #p,#p iframe{position:absolute;top:0;left:0;width:100%;height:100%;border:0}</style>
        </head><body><div id="p"></div>
        <script>
         function post(m){ try { KWN.postMessage(m); } catch(e) {} }
         var tag = document.createElement('script');
         tag.src = "https://www.youtube.com/iframe_api";
         tag.onerror = function(){ post('api_error'); };
         document.head.appendChild(tag);
         function onYouTubeIframeAPIReady(){
           new YT.Player('p', {
             videoId: "$id",
             playerVars: { autoplay:1, playsinline:1, rel:0, modestbranding:1, fs:0,
                           iv_load_policy:3, cc_load_policy:0, origin:"$SITE" },
             events: {
               onReady: function(e){ post('ready'); try { e.target.playVideo(); } catch(_){} },
               onStateChange: function(e){ if (e.data === 1) post('playing'); },
               onError: function(e){ post('error:' + e.data); }
             }
           });
         }
         document.addEventListener('click', function(){ post('tap'); }, true);
        </script></body></html>
    """.trimIndent()

    /** JS -> Kotlin. Called from the wrapper page and from the injected script. */
    private val bridge = object {
        @JavascriptInterface
        fun postMessage(msg: String) {
            runOnUiThread { onPlayerEvent(msg) }
        }
    }

    private fun onPlayerEvent(msg: String) {
        when {
            msg == "tap" -> showChrome()
            msg == "playing" -> {
                ui.removeCallbacks(watchdog)
                pageLoading = false
                hidePoster()
                showChrome()
            }
            // المشغّل جاهز: نُبقي الملصق والسبينر حتى تصل "playing"
            msg == "ready" -> {
                ui.removeCallbacks(watchdog)
                ui.postDelayed(watchdog, STALL_MS)
            }
            msg == "api_error" -> fail("api")
            msg.startsWith("error:") -> fail("yt" + msg.removePrefix("error:").trim())
        }
    }

    /** Injected on the direct-embed attempts: no zoom, no scroll, tap + playback state. */
    private val FIT_JS = """
        (function(){
          var c='width=device-width,initial-scale=1,maximum-scale=1,minimum-scale=1,user-scalable=no';
          var m=document.querySelector('meta[name=viewport]');
          if(!m){m=document.createElement('meta');m.setAttribute('name','viewport');
                 document.head.appendChild(m);}
          m.setAttribute('content',c);
          document.documentElement.style.margin='0';
          document.documentElement.style.padding='0';
          document.documentElement.style.overflow='hidden';
          if(document.body){document.body.style.margin='0';
            document.body.style.padding='0';document.body.style.overflow='hidden';}
          try{document.addEventListener('click',function(){KWN.postMessage('tap');},true);}catch(e){}
          try{
            var n=0;
            var t=setInterval(function(){
              n++;
              var p=document.getElementById('movie_player');
              if(p&&typeof p.getPlayerState==='function'&&p.getPlayerState()===1){
                KWN.postMessage('playing');clearInterval(t);
              }
              if(n>75)clearInterval(t);
            },400);
          }catch(e){}
        })();
    """.trimIndent()

    /** Reads the page text on the direct attempts: YouTube prints its refusal code there. */
    private fun inspect() {
        val w = web ?: return
        if (failed || attempt == 0) return
        w.evaluateJavascript("document.body?document.body.innerText:''") { raw ->
            val txt = unquote(raw).lowercase()
            val code = Regex("error\\s*([0-9]{2,3}(?:-[0-9]+)?)").find(txt)?.groupValues?.get(1)
            if (code != null) { fail("yt$code"); return@evaluateJavascript }
            val blocked = listOf(
                "playback on other websites",
                "video unavailable",
                "sign in to confirm",
                "is not available",
                "an error occurred"
            ).any { txt.contains(it) }
            if (blocked) { fail("blocked"); return@evaluateJavascript }
            ui.removeCallbacks(watchdog)
            pageLoading = false
        }
    }

    /** المحاولات ٠ ← ١ ← ٢، ثم شاشة الخطأ بالكود الحقيقي بدل رسالة عامة. */
    private fun fail(why: String) {
        ui.removeCallbacks(watchdog)
        if (failed) return
        lastLog = why
        if (firstCode.isEmpty()) firstCode = why
        chainLog.append("a$attempt:$why ")
        android.util.Log.d("TrailerPlayer", "attempt $attempt -> $why")
        if (attempt < 2) { openAttempt(attempt + 1); return }
        failed = true
        pageLoading = false
        hidePoster()
        val code = firstCode.ifEmpty { lastLog.ifEmpty { "timeout" } }
        android.util.Log.d("TrailerPlayer", "all attempts failed: $chainLog")
        val friendly = when {
            code.startsWith("yt101") || code.startsWith("yt150") -> "This video cannot be embedded"
            code == "blocked" -> "This video cannot be embedded"
            code.startsWith("yt100") -> "This video is not available"
            else -> "Could not load the video"
        }
        showError(friendly, "embed:$code")
    }

    // ===== [S7] direct video path: Media3 / ExoPlayer, no WebView =====
    private fun startDirect(url: String) {
        videoLayer?.let { root.removeView(it) }

        val pv = PlayerView(this).apply {
            useController = true
            controllerShowTimeoutMs = CHROME_HIDE_MS.toInt()
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT   // fit, never crop
            setBackgroundColor(Color.BLACK)
        }
        // تحت طبقة الملصق: الملصق والدوّار أوّل ما يُرى، ويُرفع عند أول إطار
        root.addView(pv, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        videoLayer = pv

        val exo = ExoPlayer.Builder(this).build()
        player = exo
        pv.player = exo
        exo.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
        exo.prepare()
        exo.playWhenReady = true

        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                hidePoster()
                failed = true
                showError("Could not play the video", error.message)
            }
        })

        showPoster()
        ui.removeCallbacks(firstFrame)
        ui.postDelayed(firstFrame, 250)
    }

    // ===== [S8] error screen: open in YouTube / retry =====
    // UI strings are English placeholders - move them to your strings.xml.
    private fun showError(message: String, detail: String?) {
        errorView?.let { root.removeView(it) }
        setChrome(true)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(Color.argb(235, 0, 0, 0))
        }
        col.addView(TextView(this).apply {
            text = message
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
        })
        if (!detail.isNullOrEmpty()) {
            col.addView(TextView(this).apply {
                text = detail
                setTextColor(Color.parseColor("#9AA0A6"))
                textSize = 10f
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            })
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        }
        if (src.youtubeId != null) {
            row.addView(button("Open in YouTube") { openInYoutube() })
        }
        row.addView(button("Retry") { retry() })
        col.addView(row)

        root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        errorView = col
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 13f
        background = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(Color.argb(48, 255, 255, 255))
        }
        setPadding(dp(18), dp(8), dp(18), dp(8))
        setOnClickListener { onClick() }
    }

    private fun openInYoutube() {
        val id = src.youtubeId ?: return
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id"))
            )
        } catch (_: ActivityNotFoundException) { }
    }

    private fun retry() {
        errorView?.let { root.removeView(it) }
        errorView = null
        failed = false
        firstCode = ""
        chainLog.setLength(0)
        posterShown = false
        posterLayer.visibility = View.GONE
        posterLayer.alpha = 0f
        if (src.youtubeId != null) openAttempt(0) else startDirect(src.direct ?: return)
    }

    // ===== [S9] helpers =====
    private val YT_HOST =
        Pattern.compile("(^|\\.)(youtube\\.com|youtube-nocookie\\.com|youtu\\.be)$",
            Pattern.CASE_INSENSITIVE)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /** evaluateJavascript returns a JSON string literal ("...") - strip the quotes. */
    private fun unquote(raw: String?): String {
        if (raw == null || raw == "null") return ""
        val s = raw.trim()
        if (s.length < 2 || !s.startsWith("\"")) return s
        val body = s.substring(1, s.length - 1)
        return body.replace("\\\"", "\"").replace("\\n", " ")
            .replace("\\/", "/").replace("\\u003c", "<").replace("\\u003e", ">")
    }
}


/**
 * هل هذا الرابط يوتيوب؟ يُستخدم في مسار التريلر ليذهب إلى هذا المشغّل، وكل رابط
 * آخر يبقى على المشغّل الحالي كما هو.
 *
 * المعرّف العاري (١١ حرفاً) يُعدّ يوتيوب أيضاً، لأن parseSrc يقبله كذلك.
 */
fun isYouTubeTrailer(raw: String?): Boolean {
    val v = raw?.trim().orEmpty()
    if (v.isEmpty()) return false
    val lower = v.lowercase()
    if (lower.contains("youtube.com") || lower.contains("youtu.be")) return true
    if (lower.startsWith("http://") || lower.startsWith("https://")) return false
    return Regex("^[A-Za-z0-9_-]{11}$").matches(v)
}
