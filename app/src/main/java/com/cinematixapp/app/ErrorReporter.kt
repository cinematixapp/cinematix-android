package com.cinematixapp.app

import android.content.Context
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** ما يُعرض على الشاشة: سطر قصير للعين، ونصّ كامل للقطة الشاشة. */
internal data class ErrorSurfaceModel(
    val line: String,
    val details: String,
    /** النصّ الكامل للنسخ: بلا اقتطاع التتبّع */
    val copyText: String = details,
    /** معرّف سطر العنوان: يُحلّ عند الرسم فيأخذ لغة التطبيق وقت العرض */
    val lineRes: Int? = null,
    val lineArg: String? = null
)

/**
 * مسؤول الأخطاء الوحيد.
 *
 * ثلاث وظائف، ولا رابعة: يمسك ما لم يُمسك ويُبلّغ Crashlytics، ويكتب ملفاً
 * نصياً يظهر في الإقلاع التالي، ويرفع سطحاً على الشاشة يمكن تصويره.
 *
 * لا يخفي انهياراً: بعد الإبلاغ يُستدعى المعالج السابق كما هو، فإن كان
 * التطبيق سيموت يموت.
 */
internal object ErrorReporter {

    private const val TAG = "CinematixError"
    private const val LOG_NAME = "last_error.txt"
    private const val MAX_LOG_CHARS = 60_000
    private const val STACK_LINES = 18
    private const val SEPARATOR = "\n===8<===\n"

    /** الشاشة الحالية، يضعها MainActivity من الـback stack */
    @Volatile
    var route: String = "-"

    /** المكدس كاملاً عند آخر تنقّل */
    @Volatile
    var backStack: String = "-"

    private val _current = MutableStateFlow<ErrorSurfaceModel?>(null)
    val current: StateFlow<ErrorSurfaceModel?> = _current

    private var installed = false
    private var appContext: Context? = null

    // سجل التنقّل: آخر ما طلبه الـNavController فعلاً، ليُقرأ من الجهاز
    private val navHistory = ArrayDeque<String>()
    private const val NAV_HISTORY_MAX = 8

    @Volatile
    private var lastShownRoute: String? = null

    @Volatile
    private var lastShownAt: Long = 0L

    /** كل تغيير وجهة: الشاشة والمكدس كاملاً */
    fun noteNavigation(route: String, stack: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        synchronized(navHistory) {
            navHistory.addLast("$stamp  →  $route   [$stack]")
            while (navHistory.size > NAV_HISTORY_MAX) navHistory.removeFirst()
        }
    }

    /** شاشة رُكِّبت فعلاً. تُنادى من `composable(...)` بعد التركيب */
    fun noteScreenShown(route: String) {
        lastShownRoute = route
        lastShownAt = System.currentTimeMillis()
    }

    /** هل رُكِّبت هذه الشاشة بعد هذه اللحظة؟ الفرق بين «التنقّل تمّ» و«الشاشة ظهرت» */
    fun screenShownSince(route: String, sinceMs: Long): Boolean =
        lastShownRoute == route && lastShownAt >= sinceMs

    // سجل البيانات: من أصدر ومن صمت. مقيَّد العدد حتى لا يملأه تدفّق ثرثار
    private val dataHistory = ArrayDeque<String>()
    private const val DATA_HISTORY_MAX = 40

    fun noteData(line: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        synchronized(dataHistory) {
            dataHistory.addLast("$stamp  $line")
            while (dataHistory.size > DATA_HISTORY_MAX) dataHistory.removeFirst()
        }
    }

    fun dataHistoryText(): String = synchronized(dataHistory) {
        if (dataHistory.isEmpty()) "-" else dataHistory.joinToString("\n")
    }

    // الوجهات المركَّبة الآن: أكثر من واحدة = دفن، لا انتقال
    private val liveDestinations = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun enterDestination(route: String) {
        liveDestinations.merge(route, 1) { a, b -> a + b }
        if (liveDestinations.size > 1) {
            noteData("COMPOSING together: " + liveDestinations.keys.joinToString(", "))
        }
    }

    fun exitDestination(route: String) {
        val n = liveDestinations.merge(route, -1) { a, b -> a + b } ?: 0
        if (n <= 0) liveDestinations.remove(route)
        noteData("DISPOSED $route live=[" + liveDestinations.keys.joinToString(", ") + "]")
    }

    fun liveDestinationsText(): String =
        liveDestinations.keys.joinToString(", ").ifEmpty { "-" }

    fun navHistoryText(): String = synchronized(navHistory) {
        if (navHistory.isEmpty()) "-" else navHistory.joinToString("\n")
    }

    /**
     * يُركَّب في Application.onCreate قبل أي شيء آخر. يحفظ المعالج السابق
     * ويستدعيه بعد الإبلاغ، فلا يُبتلع انهيار أبداً.
     */
    fun install(context: Context) {
        if (installed) return
        installed = true
        appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val model = build(error, "خطأ غير ملتقط في الخيط ${thread.name}")
                appContext?.let { writeLog(it, model) }
                FirebaseCrashlytics.getInstance().recordException(error)
                // سجل الأخطاء في اللوحة: طابور في ملف يُرسل في الإقلاع التالي،
                // لأن العملية تموت الآن وطلب الشبكة من هنا لا يُضمن
                appContext?.let {
                    com.cinematixapp.app.data.CrashUploader.enqueue(it, error, route, backStack)
                }
            } catch (inner: Throwable) {
                Log.e(TAG, "reporter failed: ${inner.message}")
            } finally {
                if (previous != null) {
                    previous.uncaughtException(thread, error)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                }
            }
        }
    }

    /** خطأ مُمسوك: يُعرض ويُبلَّغ ويُكتب، بلا رمي */
    fun report(error: Throwable, where: String) {
        val model = build(error, where)
        appContext?.let { writeLog(it, model) }
        runCatching { FirebaseCrashlytics.getInstance().recordException(error) }
        _current.value = model
    }

    fun show(line: String, details: String) {
        _current.value = ErrorSurfaceModel(line, details)
    }

    fun dismiss() {
        _current.value = null
    }

    /**
     * خطأ الجلسة السابقة: يُقرأ مرة واحدة ويُمحى، فلا يتكرّر مع كل إقلاع.
     * هذه هي الحالة التي يقع فيها الخطأ قبل أن تقوم الواجهة.
     */
    fun consumePending(context: Context) {
        val f = File(context.applicationContext.filesDir, LOG_NAME)
        if (!f.exists()) return
        val text = runCatching { f.readText() }.getOrNull()
        runCatching { f.delete() }
        if (text.isNullOrBlank()) return
        val last = text.substringAfterLast(SEPARATOR).trim()
        if (last.isEmpty()) return
        _current.value = ErrorSurfaceModel(
            "خطأ في التشغيل السابق — اضغط للتفاصيل",
            last,
            lineRes = R.string.error_surface_previous
        )
    }

    private fun build(error: Throwable, where: String): ErrorSurfaceModel {
        val type = error.javaClass.name
        val message = error.message?.take(400) ?: "(بلا رسالة)"
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        // رقم الإصدار وحده لا يفرّق بين بناءين (1.0.3 (2) على كل بناء)،
        // وGIT_SHA مولَّد من git وقت البناء: هو ما يعرّف الكوميت بالضبط
        val version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) / ${BuildConfig.GIT_SHA}"
        val fullStack = error.stackTraceToString()
        val stack = fullStack.lineSequence().take(STACK_LINES).joinToString("\n")
        val details = buildString {
            append("النوع: ").append(type).append('\n')
            append("الرسالة: ").append(message).append('\n')
            append("الموضع: ").append(where).append('\n')
            append("الشاشة: ").append(route).append('\n')
            append("المكدس: ").append(backStack).append('\n')
            append("الإصدار: ").append(version).append('\n')
            append("الوقت: ").append(time).append('\n')
            append("سجل التنقّل:\n").append(navHistoryText()).append('\n')
            append("سجل البيانات:\n").append(dataHistoryText()).append('\n')
            append("الوجهات المركَّبة الآن: ").append(liveDestinationsText()).append('\n')
            append("--- أول ").append(STACK_LINES).append(" سطراً ---\n")
            append(stack)
        }
        val shortName = type.substringAfterLast('.')
        // النسخ يأخذ كل شيء: التتبّع كاملاً وسجل التنقّل، لا ما يعرضه السطح
        val copyText = details.substringBefore("--- أول $STACK_LINES سطراً ---") +
            "--- التتبّع كاملاً ---\n" + fullStack
        return ErrorSurfaceModel(
            "خطأ: $shortName — اضغط للتفاصيل",
            details,
            copyText,
            lineRes = R.string.error_surface_headline,
            lineArg = shortName
        )
    }

    private fun writeLog(context: Context, model: ErrorSurfaceModel) {
        runCatching {
            val f = File(context.filesDir, LOG_NAME)
            val old = if (f.exists()) f.readText().takeLast(MAX_LOG_CHARS / 2) else ""
            f.writeText(old + SEPARATOR + model.details)
        }
    }
}
