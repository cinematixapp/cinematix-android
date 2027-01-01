package com.cinematixapp.app.data

import android.content.Context
import android.os.Build
import com.cinematixapp.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * تشخيص طبقة البيانات: ما هو مربوط فعلاً، وكم وصل، ومتى، وبأي خطأ.
 *
 * الغرض الوحيد: أن يُقرأ الفشل من الجهاز بدل تخمينه. لا يغيّر أي سلوك —
 * يقرأ الحقول التي تكتبها الطبقة نفسها، ويكتب نصاً واحداً يُنسخ أو يُحفظ.
 */
object Diagnostics {

    private const val MAX_LINES = 240
    private const val FILE_NAME = "last-crash.txt"

    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines

    private val _openRequest = MutableStateFlow(0)

    /** طلب فتح اللوحة: عدّاد لا عَلَم، فطلبٌ ثانٍ لا يُبتلع لأنه يشبه الأول. */
    val openRequest: StateFlow<Int> = _openRequest

    fun requestOpen() {
        _openRequest.value = _openRequest.value + 1
    }

    /** اسم التنفيذ المربوط فعلاً في DataSource */
    @Volatile
    var source: String = "-"

    /** PAYLOAD أو CONTENT أو UNKNOWN */
    @Volatile
    var catalogMode: String = "UNKNOWN"

    /** ما خدم الكتالوج آخر مرة */
    @Volatile
    var servedPath: String = "-"

    /** عدد المستندات الواصلة من المصدر */
    @Volatile
    var documents: Int = -1

    /** عدد ما بقي بعد الفلترة */
    @Volatile
    var visible: Int = -1

    /** عدد لقطات المستمع */
    @Volatile
    var snapshots: Int = 0

    /** آخر انبعاث ناجح للكتالوج */
    @Volatile
    var lastEmitAt: Long = 0L

    /** آخر خطأ، بنصّه الكامل */
    @Volatile
    var lastError: String = "-"

    @Volatile
    var authUid: String = "-"

    @Volatile
    var authError: String = "-"

    @Volatile
    var downloads: String = "-"

    /**
     * حالة طاقم العمل آخر مرة: عدد الأسماء، أو «لا شيء»، أو نصّ الفشل كما وصل.
     * القسم يختفي حين لا يوجد طاقم، فالفرق بين «لا يوجد» و«فشل الطلب» لا يُرى
     * على الشاشة — وهذا السطر هو الفرق.
     */
    @Volatile
    var cast: String = "-"

    /** عدد محاولات جلب الكتالوج في هذه الجلسة. */
    @Volatile
    var catalogAttempts: Int = 0

    /** وقت المحاولة القادمة بالمللي ثانية، أو 0 إن لم تكن هناك محاولة مجدولة. */
    @Volatile
    var nextRetryAt: Long = 0L

    private val _catalogProblem = MutableStateFlow<Int?>(null)

    /**
     * سبب فشل الكتالوج بجملة عربية واحدة، تُعرض على الشاشة الفارغة مع زر
     * إعادة المحاولة. نصّ قصير مقصود: التفاصيل الكاملة في [lastError] والسجل.
     */
    val catalogProblem: StateFlow<Int?> = _catalogProblem

    fun catalogProblem(res: Int?) {
        _catalogProblem.value = res
    }

    private var appContext: Context? = null

    fun attach(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    /** سطر في السجل الحيّ */
    fun note(tag: String, text: String) {
        val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        _lines.value = (_lines.value + "$stamp [$tag] $text").takeLast(MAX_LINES)
    }

    /** خطأ: يُسجَّل، ويُحفظ على الجهاز فوراً، فلا يضيع مع إعادة التشغيل */
    fun error(tag: String, text: String) {
        lastError = "$tag: $text"
        note(tag, text)
        appContext?.let { dump(it, "error") }
    }

    /** انبعاث كتالوج ناجح: العدد والوقت */
    fun emitted(count: Int, fromCache: Boolean) {
        documents = count
        lastEmitAt = System.currentTimeMillis()
        note("emit", "catalog n=$count cache=$fromCache")
    }

    private fun ago(ms: Long): String {
        if (ms <= 0L) return "-"
        val delta = System.currentTimeMillis() - ms
        return when {
            delta < 60_000L -> "${delta / 1000}s ago"
            delta < 3_600_000L -> "${delta / 60_000L}m ago"
            else -> "${delta / 3_600_000L}h ago"
        }
    }

    /** تثبيت جديد أم تحديث: أول تثبيت يساوي آخر تحديث في التثبيت الجديد */
    private fun installKind(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val first = info.firstInstallTime
        val last = info.lastUpdateTime
        if (last - first > 60_000L) {
            "تحديث التطبيق — آخر تحديث ${ago(last)}"
        } else {
            "تثبيت جديد للتطبيق — ${ago(first)}"
        }
    }.getOrDefault("-")

    /** النص الكامل: كتلة الإصدار ثم حالة البيانات ثم السجل */
    fun report(context: Context? = appContext): String {
        val ctx = context ?: appContext
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        var authText = "غير مسجّل"
        var authErr = authError
        try {
            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            if (user != null) {
                authText = user.uid + (if (user.isAnonymous) " (مجهول)" else "")
            }
        } catch (t: Throwable) {
            authErr = t.javaClass.simpleName + ": " + t.message
        }
        val text = StringBuilder()
        text.append("=== CineMatrix diagnostics ===\n")
        text.append("الوقت: ").append(now).append('\n')
        text.append("الإصدار: ").append(BuildConfig.VERSION_NAME)
            .append(" (").append(BuildConfig.VERSION_CODE).append(") / ")
            .append(BuildConfig.GIT_SHA).append('\n')
        text.append("الجهاز: ").append(Build.MODEL).append(" (").append(Build.MANUFACTURER).append(")\n")
        text.append("أندرويد: ").append(Build.VERSION.RELEASE)
            .append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n")
        text.append("التثبيت: ").append(if (ctx != null) installKind(ctx) else "-").append('\n')
        text.append("--- البيانات ---\n")
        text.append("المصدر المربوط: ").append(source).append('\n')
        text.append("وضع الكتالوج: ").append(catalogMode).append('\n')
        text.append("المسار المخدوم: ").append(servedPath).append('\n')
        text.append("عدد المستندات: ").append(if (documents < 0) "-" else documents.toString()).append('\n')
        text.append("بعد الفلترة: ").append(if (visible < 0) "-" else visible.toString()).append('\n')
        text.append("لقطات المستمع: ").append(snapshots).append('\n')
        text.append("آخر انبعاث ناجح: ")
            .append(if (lastEmitAt == 0L) "لا شيء" else ago(lastEmitAt)).append('\n')
        text.append("المستخدم: ").append(authText).append('\n')
        text.append("خطأ المصادقة: ").append(authErr).append('\n')
        text.append("التحميلات: ").append(downloads).append('\n')
        // «كم جولة جلب بدأت لهذه الفتحة»: الرقم القديم كان يُصفَّر عند كل
        // بداية، فيقول ١ بينما السجل يعرض ثلاث بدايات
        text.append("جولات الجلب لهذه الفتحة: ").append(catalogAttempts).append('\n')
        text.append("طاقم العمل (آخر طلب): ").append(cast).append('\n')
        val retryIn = if (nextRetryAt <= 0L) {
            "-"
        } else {
            "بعد ${((nextRetryAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)}s"
        }
        text.append("المحاولة القادمة: ").append(retryIn).append('\n')
        val problemText = _catalogProblem.value?.let {
            appContext?.let { c -> com.cinematixapp.app.util.AppLanguage.wrap(c).getString(it) }
        }
        text.append("سبب التعطّل: ").append(problemText ?: "-").append('\n')
        text.append("آخر خطأ: ").append(lastError).append('\n')
        text.append("--- السجل ---\n")
        val log = _lines.value
        text.append(if (log.isEmpty()) "-" else log.joinToString("\n"))
        text.append('\n')
        return text.toString()
    }

    /** يكتب النص كاملاً في مجلد ملفات التطبيق الخارجي، فيبقى بعد إعادة التشغيل */
    fun dump(context: Context, reason: String) {
        runCatching {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, FILE_NAME).writeText(report(context))
            if (reason.isNotEmpty()) note("file", "last-crash.txt written ($reason)")
        }.onFailure {
            note("file", "write failed: ${it.message}")
        }
    }
}
