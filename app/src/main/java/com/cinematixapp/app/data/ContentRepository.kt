package com.cinematixapp.app.data

import com.cinematixapp.app.data.remote.SupabaseRevision
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.cinematixapp.app.data.local.HomeCatalogCache
import com.cinematixapp.app.ErrorReporter
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.remote.GatewayClient
import com.cinematixapp.app.data.remote.SupabaseClient
import com.cinematixapp.app.utils.SearchUtils
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.realtime.selectAsFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import com.cinematixapp.app.R

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ContentRepository private constructor() {

    /**
     * الكتالوج محفوظاً على الجهاز: **بديل عند فشل الطلب، لا أول إطار**.
     * الترتيب المطلوب: يُطلب الكتالوج كله من الشبكة أولاً، ويُعرض مؤشر قصير
     * أثناء الطلب، وإن فشل الطلب عُرضت هذه النسخة مع تنبيه بأن المحتوى لم
     * يُحدَّث. لا تُعرض نسخة قديمة قبل المحاولة.
     */
    private var catalogCache: HomeCatalogCache? = null

    /**
     * حكم نسخة الجهاز مقابل رقم الخادم. ثلاث حالات لا اثنتان:
     * Current ما أثبت الرقم أنه حاليه، وUnverified ما لم يُقرأ الرقم عنه،
     * وKnownStale ما أثبت الرقم أنه قديم. القديم المعروف لا يُرسم أبداً،
     * ولو طال الطلب دقيقة: المراقبات كانت ترسمه بعد ست ثوانٍ وتسميه «قديماً»،
     * وهو نفس ما رآه المستخدم.
     */
    private enum class CopyVerdict { Current, Unverified, KnownStale }

    @Volatile
    private var copyVerdict: CopyVerdict = CopyVerdict.Unverified

    /**
     * هل وصلت نتيجة جلب ووُضعت على الشاشة؟ بعدها لا يكتب أحد سواها: قراءة
     * الرقم قد تنتهي بعد الجلب، وكانت ترسم نسخة القرص فوق نتيجة أحدث منها.
     * الجلب هو الكاتب الوحيد، والرقم إذن لا بوابة
     */
    @Volatile
    private var fetchApplied = false

    /** متى بدأت المحاولة الجارية: سقف «بطيء» يُقاس منها لا من أول فشل. */
    @Volatile
    private var attemptStartedAt = 0L

    @Volatile
    private var cachedCatalog: List<Content>? = null
    companion object {
        /** إعادة قراءة الإعدادات ما دام أحد يستمع: ثلاث دقائق تكفي ليظهر تعديل البانل بلا مقبس دائم */
        private const val SETTINGS_REFRESH_MS = 3 * 60 * 1000L

        @Volatile
        private var instance: ContentRepository? = null

        fun getInstance(): ContentRepository {
            return instance ?: synchronized(this) {
                instance ?: ContentRepository().also { instance = it }
            }
        }

        // سقف النافذة. الترتيب بمعرّف الوثيقة لا بتاريخ التحديث: كل وثيقة لها
        // معرّف فلا تُسقط ترتيبٌ وثيقةً ينقصها updatedAt. والنافذة لا تُستخدم
        // إطلاقاً ما دام عدد الوثائق داخل السقف، فيبقى المستمع كاملاً وحياً.
        private const val CATALOG_LIMIT = 1500L

        // الحمولة الواحدة: الكتالوج كله في وثيقة واحدة، قراءة واحدة لكل إقلاع
        private const val HOME_PAYLOAD_COLLECTION = "app_status"
    // مهلة انتظار الكتالوج لحساب «المشابه»: بعدها يُعدّ غيابه فشل قراءة لا فراغاً
    private const val SIMILAR_WAIT_MS = 5_000L
    // ملف تفضيلات الانتقال: علامات النسخة، تُمسح عند الخروج
    private const val WATCHLIST_PREFS = "watchlist_migration"
        private const val HOME_PAYLOAD_DOC = "home_payload"
        // مهلة قصيرة: الوثيقة الغائبة يردّ بها Firestore في رحلة واحدة، والمهلة
        // هنا فقط لقطع قراءة معلّقة — لا انتظار سخي على حساب أول إطار
        private const val PAYLOAD_READ_TIMEOUT_MS = 1200L
        private const val PAYLOAD_POLL_MS = 5L * 60L * 1000L

        // عمر يُعتبر بعده builtAt نبضةً متوقفة. الكاتب صار كروناً يومياً على
        // Vercel، فالنافذة 72 ساعة تعني ثلاثة أيام بلا نبضة واحدة — وهذا يعتمد
        // على وجود ذلك الكرون فعلاً
        private const val CARDS_FRESH_MS = 72L * 60L * 60L * 1000L

        // تسامح انحراف الساعة: builtAt في المستقبل بأكثر من هذا يُرفض
        private const val CLOCK_SKEW_MS = 5L * 60L * 1000L

        // تراجع المحاولات: فشل DNS واحد في الإقلاع البارد لم يعد يُفرغ
        // الجلسة كلها. أول محاولة قد تسبق جاهزية الشبكة بعشرات الأجزاء من
        // الثانية، فالثانية تكفي، ثم تتضاعف حتى دقيقة
        private val RETRY_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 30_000L, 60_000L)
        private const val RETRY_MAX_ATTEMPTS = 12

        // سقف جلب المستندات الناقصة داخل combine: بلا سقف، شبكة ميتة تُبقي
        // الصف كله معلّقاً قبل أول انبعاث. الصف يُعرض بما هو معروف، والناقص يُترك
        private const val FETCH_EXTRAS_TIMEOUT_MS = 700L

        // سقف كتابة فايربيز: await() لا ينتهي بلا شبكة، فيبقى دوّار الحفظ يدور
        private const val WRITE_TIMEOUT_MS = 10_000L

        // بعد هذا الانتظار تُعرض نسخة الجهاز إن وُجدت، بدل هيكل عظمي صامت.
        // طلب الحمولة على شبكة بطيئة يأخذ ثواني، والهيكل الفارغ أثناءها
        // أسوأ من كتالوج قديم مع تنبيه أنه لم يُحدَّث
        private const val PAYLOAD_SLOW_MS = 6_000L

        /**
         * سقف «شبكة موجودة لكنها بطيئة»: الهيكل يبقى حتى هذه المدة قبل أن
         * يُعرض زر إعادة المحاولة. الفشل الفوري للشبكة المقطوعة، لا للبطيئة
         */
        private const val SLOW_CAP_MS = 12_000L

        // سقف كاش Firestore المستمر (الافتراضي 100MB ولا يصغر أبداً)
        private const val FIRESTORE_CACHE_BYTES = 32L * 1024 * 1024
        // قرار النافذة يُحفظ بين التشغيلات حتى لا ينتظر أول إطار عدّاداً على الشبكة
        private const val PREFS_NAME = "catalog_state"
        private const val KEY_WINDOWED = "windowed"
        private const val KEY_HAD_SNAPSHOT = "had_snapshot"

        private val firestoreInstance: FirebaseFirestore by lazy {
            FirebaseFirestore.getInstance().apply {
                try {
                    val settings = FirebaseFirestoreSettings.Builder()
                        // الافتراضي 100MB: كاش مستندات ينمو مع كل قراءة
                        // ولا يعود يصغر. سقف صريح يجعل الأقدم يخرج
                        .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                .setSizeBytes(FIRESTORE_CACHE_BYTES)
                                .build()
                        )
                        .build()
                    firestoreSettings = settings
                } catch (_: IllegalStateException) {}
            }
        }
    }

    private val firestore by lazy { firestoreInstance }
    // بلا معالج، أي استثناء غير ملتقط في هذا النطاق يمر إلى معالج أندرويد
    // الافتراضي ويقتل العملية. نفس العلة التي أُغلقت في appWriteScope
    private val repositoryScope = CoroutineScope(
        Dispatchers.IO + SupervisorJob() +
            CoroutineExceptionHandler { _, t ->
                android.util.Log.e("ContentRepository", "Uncaught error: ${t.message}")
            }
    )
    private val okHttpClient = OkHttpClient()

    private val sectionCache = java.util.concurrent.ConcurrentHashMap<String, List<Content>>()
    private val heroCache = java.util.concurrent.ConcurrentHashMap<String, List<Content>>()
    private val snapshotCache = java.util.concurrent.ConcurrentHashMap<String, DocumentSnapshot>()
    
    // New Centralized Memory Caches
    private val contentMemoryCache = java.util.concurrent.ConcurrentHashMap<String, Content>()
    private val episodesMemoryCache = java.util.concurrent.ConcurrentHashMap<String, List<Episode>>()

    private var allContentWithSnapshots: Pair<List<Content>, List<DocumentSnapshot>>? = null

    fun getContentFromCache(id: String): Content? {
        return contentMemoryCache[id]
    }

    /** نسخة العمل المخزّنة محلياً (ذاكرة أو لقطة Firestore المخزّنة) بدون أنواع Firestore. */
    /**
     * اسم العمل الذي تنتمي إليه هذه الحلقة، من الذاكرة وحدها: قائمة الحلقات
     * المحمّلة تعرف معرّف العمل، والعمل المحفوظ يعرف اسمه. لا شبكة ولا Firestore.
     */
    fun seriesTitleForEpisode(episodeId: String): String? {
        if (episodeId.isBlank()) return null
        val seriesId = episodesMemoryCache.entries.firstOrNull { (_, list) ->
            list.any { it.safeId == episodeId }
        }?.key ?: return null
        return getContentByIdFromCache(seriesId)?.title?.takeIf { it.isNotBlank() }
    }

    fun getContentByIdFromCache(id: String): Content? {
        contentMemoryCache[id]?.let { return it }
        return snapshotCache[id]?.toObject(Content::class.java)?.apply { this.id = id }
            ?: allContentWithSnapshots?.second?.find { it.id == id }?.toObject(Content::class.java)?.apply { this.id = id }
    }

    fun getEpisodesFromCache(seriesId: String): List<Episode>? {
        return episodesMemoryCache[seriesId]
    }

    fun clearCache(keepSections: Boolean = false) {
        // الريفريش يمرّر keepSections: صفوف اللوحة المحسوبة تبقى حتى يصل
        // بديلها، فلا تُنشر صفحة نصف مبنية في الطريق
        if (!keepSections) sectionCache.clear()
        heroCache.clear()
        contentMemoryCache.clear()
        episodesMemoryCache.clear()
        allContentWithSnapshots = null
    }

    /**
     * Explicitly fetch specific documents from the settings collection using Source.SERVER.
     * This helps in getting the latest Hero/Top10 configuration before showing the UI.
     */
    /** الوثيقة المثبتة للصفحة (Hero) بدون تسريب أنواع Firestore للواجهة. */
    suspend fun fetchPinnedDocumentFromServer(): PinnedDocument? {
        // Supabase أولاً: نفس الجدول الذي تكتب فيه اللوحة، وقراءة واحدة.
        // أي فشل أو وثيقة فارغة يعيد المسار القديم كما هو.
        // سوبابيز وحدها: الاحتياطي كان settings/pinned في Firestore، وهي المرآة
        // القديمة نفسها التي أظهرت قسماً مخفياً على الرئيسية
        return com.cinematixapp.app.data.remote.SupabaseSettings.pinned()
    }

    /** قائمة Top 10 للصفحة بدون تسريب أنواع Firestore للواجهة. */
    suspend fun fetchTop10DocumentFromServer(): Top10Document? {
        // سوبابيز وحدها، كما في الأقسام والإعدادات
        return com.cinematixapp.app.data.remote.SupabaseSettings.top10()
    }

    /**
     * Explicitly fetch home sections from the server.
     *
     * سوبابيز وحدها مصدراً. كان هنا احتياطي يقرأ مجموعة home_sections في
     * Firestore عند فشل قراءة سوبابيز، وهي نسخة قديمة من الصفوف نفسها: تعرض
     * صفوفاً محذوفة أو مخفية في المصدر. صاحب الحساب رأى «المنصات» مع أنها
     * مخفية في سوبابيز، ولا طريق آخر يمكن أن تصل منه. الفشل الآن يعني فراغاً،
     * فيبقى آخر ما عُرف معروضاً أو تُبنى الصفوف الافتراضية — لا مصدر ثانٍ.
     */
    suspend fun fetchHomeSectionsFromServer(pageLocation: String): List<HomeSection> {
        return com.cinematixapp.app.data.remote.SupabaseSettings.homeSections(pageLocation)
            ?: emptyList()
    }

    /**
     * Fetch multiple content items by ID from the server.
     */
    suspend fun fetchContentItemsFromServer(ids: List<String>): List<Content>? {
        if (ids.isEmpty()) return emptyList()
        return try {
            // Firestore whereIn limit is 30
            val snapshot = firestore.collection("content")
                .whereIn(FieldPath.documentId(), ids.take(30))
                .get(Source.SERVER)
                .await()
            val list = snapshot.documents.mapNotNull { doc ->
                doc.toObject(Content::class.java)?.apply { 
                    this.id = doc.id
                    contentMemoryCache[doc.id] = this // Update memory cache too
                }
            }
            list
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "fetchContentItemsFromServer failed: ${e.message}")
            null
        }
    }

    /**
     * المصدر الوحيد لبيانات الكتالوج.
     *
     * مستمع واحد فقط على مجموعة content، مرتّب ومحدود من السيرفر، وكل الشاشات
     * وViewModels تقرأ من هذه الحالة المشتركة بدلاً من فتح مستمع لكل شاشة.
     */
    private val _catalog = MutableStateFlow<DataWithMetadata<List<Content>>?>(null)

    @Volatile
    private var catalogListener: ListenerRegistration? = null

    /** هل الكتالوج أكبر من السقف؟ يُحفظ بين التشغيلات، ويُصحَّح بعدّاد في الخلفية. */
    @Volatile
    private var catalogWindowed = false

    @Volatile
    private var catalogPrefs: android.content.SharedPreferences? = null

    /**
     * مصدر الكتالوج: وثيقة الحمولة، أو مستندات المحتوى مباشرة.
     *
     * كان ثالثاً هو `content_cards` — نسخة مشتقة من المحتوى بلا منتج تلقائي،
     * فبقيت ٦٢٩ عملاً وصفر كروت والتطبيق يقرأ مجموعة فارغة. النسخة المشتقة
     * التي لا مولّد لها تنحرف عن أصلها دائماً، فحُذفت من التطبيق.
     */
    private enum class CatalogMode { UNKNOWN, CONTENT, PAYLOAD, SUPABASE }

    /**
     * نتيجة محاولة مصدر واحد.
     *
     * [ABSENT] جواب قاطع بأن هذا المصدر لا يحمل حمولة الآن: يُنزل إلى الذي
     * بعده. [TRANSIENT] عطل عارض (شبكة، مهلة، 429): يُعاد بعد تراجع، ولا
     * يُنزل إلى مستمع المجموعة — عطل شبكة ليس سبباً لدفع ٦٢٩ قراءة.
     */
    private enum class SourceOutcome {
        SERVED,
        TRANSIENT,
        ABSENT,
        /** حمولة بإصدار إسقاط آخر: انتظار إعادة بناء، لا قراءة مستندات. */
        SCHEMA_MISMATCH
    }

    /**
     * راية الأطفال: قيمة واحدة يقرأها الرسم والملاحة معاً.
     *
     * مصدرها شيئان لا ثالث: الملف النشط إذا كان طفلاً، ومفتاح الوضع الآمن
     * الذي يضبطه الـPIN. كانت الراية تُكتب في سجل الملف وتُقرأ للشارة فقط،
     * ثم تُهمل: الطفل يدخل الرئيسية ويرى الكتالوج كاملاً. الفلترة هنا في
     * طبقة الكتالوج، فتغطي الرئيسية والبحث وقائمتي والتفاصيل والمشغل
     * والشبكة المرسومة من النسخة المحفوظة — كلها تمر من هذا الموضع.
     */
    private val _kidsOnly = kotlinx.coroutines.flow.MutableStateFlow(false)
    val kidsOnlyFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _kidsOnly

    /**
     * معرّفات ما يستطيع ملف الطفل فتحه الآن، من نفس الترشيح الذي يرسم الشبكة.
     * شاشتا التنزيلات والإشعارات تستعملانها: عمل لا يُفتح لا يُعرض لطفل كأنه
     * متاح، فلا يضغطه ثم يصطدم بصفحة «لا يوجد محتوى».
     */
    fun kidsSafeContentIdsFlow(isAdmin: Boolean = false): Flow<Set<String>> =
        getAllActiveContentFlow(isAdmin).map { wrapper ->
            wrapper.data.asSequence().filter { it.isKidsSafe() }
                .mapNotNull { it.id?.toString() }.toSet()
        }

    /**
     * الوضع الآمن وحده (PIN)، لا ملف الطفل. الاثنان يفلتران المحتوى، لكن
     * الوضع الآمن وحده هو الذي يُقفل الهيكل: شريطه وشاشته وحارسه. ملف طفل
     * داخل التطبيق العادي يستخدم التطبيق كله بحرية، والمحتوى وحده يختلف.
     */
    private val _kidsLocked = kotlinx.coroutines.flow.MutableStateFlow(false)
    val kidsLockedFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _kidsLocked

    fun kidsOnlyActive(): Boolean = _kidsOnly.value

    /**
     * إعادة قراءة راية الأطفال بعد تغييرها من داخل التطبيق (PIN دخل أو خرج).
     * كانت تُقرأ عند الإقلاع وحده، فمن فعّل الوضع الآمن من الشاشة بقي يرى
     * الكتالوج كاملاً حتى يعيد تشغيل التطبيق.
     */
    fun refreshKidsMode() = refreshKidsOnly()

    private fun refreshKidsOnly() {
        val context = appContext ?: return
        val manager = PreferencesManager.getInstance(context)
        val profileKids = runCatching {
            ProfileRepository.getInstance().activeProfile(manager)?.isKids == true
        }.getOrDefault(false)
        val pinMode = runCatching { manager.isKidsModeActive() }.getOrDefault(false)
        _kidsOnly.value = profileKids || pinMode
        _kidsLocked.value = pinMode
    }

    @Volatile
    private var catalogMode = CatalogMode.UNKNOWN

    /** أي مسار خدَم الكتالوج فعلاً: يُكتب في اللوج مرة عند كل تغيير. */
    @Volatile
    private var servedPath: String? = null

    /** builtAt للحمولة المطبَّقة، ليعرف الاستطلاع هل تغيّرت. */
    @Volatile
    private var appliedPayloadBuiltAt = 0L

    /** مفتاح كاش فهرس الحلقات: يتغيّر مع كل حمولة، فتُبطَل معها */
    fun appliedBuiltAt(): Long = appliedPayloadBuiltAt

    /**
     * انتهى أول طلب للحمولة، نجح أو فشل.
     *
     * المراقب كان يعرض نسخة الجهاز بعد ست ثوانٍ والطلب ما زال حياً، فيرى
     * المستخدم القديم ثم الجديد. لا تُعرض النسخة قبل أن ينتهي الطلب.
     */
    @Volatile
    private var firstAttemptSettled = false

    /**
     * محاولة الحمولة الجارية. لا يُربط مستمع المجموعة (٦٢٩ قراءة) قبل أن
     * تنتهي: بلا هذا القفل يسبق أولُ جامع للكتالوج طلبَ الحمولة، فتُدفع
     * القراءات التي جاء هذا المسار ليُلغيها.
     */
    @Volatile
    private var payloadAttempt: CompletableDeferred<Unit>? = null

    /** المحاولة الجارية للكتالوج: واحدة فقط، وتُلغى وتُستأنف عند الحاجة. */
    private var catalogAttemptJob: Job? = null

    /** آخر فشل في حمولة فايربيز: عارض (شبكة/429) أم قاطع (وثيقة غائبة/رفض مخطط) */
    @Volatile
    private var payloadFailureTransient = false

    private var connectivityManager: ConnectivityManager? = null
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    /** المحاولة توقفت لأن الشبكة غير موجودة: عودتها تُطلق محاولة فوراً. */
    @Volatile
    private var awaitingNetwork = false

    /**
     * جواب قاطع بأن لا حمولة في أي مصدر. مستمع المجموعة يُربط فقط بعده:
     * محاولة انتهت بفشل عارض ليست إذناً بدفع ٦٢٩ قراءة، وكان جامع ينتظر
     * القفل يربطه بمجرد أن يُكمل القفل، حتى في مسار الاستسلام.
     */
    @Volatile
    private var payloadAbsent = false

    private var payloadPollJob: Job? = null

    /** معرّفات فشل جلبها في هذه الجلسة: لا نعيد المحاولة عليها كل لقطة. */
    private val missingFetchFailed: MutableSet<String> =
        java.util.concurrent.ConcurrentHashMap.newKeySet()

    private val _catalogStale = MutableStateFlow(false)

    /** كتالوج من القرص بلا مستمع حي: يُعرض في الواجهة بدل الصمت. */
    fun catalogStaleFlow(): StateFlow<Boolean> = _catalogStale

    /**
     * نفس إشارة «قد تكون قديمة» للأقسام. الكتالوج كان يملكها وحده، فكانت
     * الشاشة التي ترسم صفوف البانل تعرض صفوفاً لم يُتحقّق من رقمها كأنها
     * حالية. نفس الحالة الثالثة، ونفس العلامة الهادئة، لا لافتة
     */
    private val _sectionsStale = MutableStateFlow(false)
    fun sectionsStaleFlow(): StateFlow<Boolean> = _sectionsStale

    /**
     * فشل بلا نسخة على الجهاز: لا لقطة ولا كاش، فلا شيء يُعرض. الراية تُعلَّم
     * مرة عند الفشل وتُمسح عند أول نجاح أو إعادة محاولة، فتعرف الواجهة أن
     * تُبدّل الهيكل العظمي برسالة صريحة وزر إعادة محاولة.
     */
    private val _catalogFailed = MutableStateFlow(false)

    fun catalogFailedFlow(): StateFlow<Boolean> = _catalogFailed

    /**
     * لقطة من الخادم بمحتوى صفر: ليست تحميلاً ولا فشلاً. تُقرأ من الردّ نفسه
     * لا من غياب القيمة، لأن الغياب في أول إطلاق لا يعني أن الكتالوج فارغ.
     */
    private val _catalogEmpty = MutableStateFlow(false)

    fun catalogEmptyFlow(): StateFlow<Boolean> = _catalogEmpty

    @Volatile
    private var catalogSnapshots = 0

    @Volatile
    private var catalogRetried = false

    /**
     * استعلام واحد يستخدمه المستمع وقراءة القرص معاً، فلا يمكن أن يعرض
     * القرصُ وثائقَ لن يحتفظ بها المستمع.
     */
    private fun catalogQuery(): Query {
        val base = firestore.collection("content")
        return if (catalogWindowed) {
            base.orderBy(FieldPath.documentId()).limit(CATALOG_LIMIT)
        } else {
            base
        }
    }

    /**
     * يملأ نسخة الطوارئ من مخزن Firestore المحلي على القرص — بلا أي طلب
     * شبكة وبلا رسم. لا يُعرض شيء من هنا: النسخة التي تُرسم أولاً هي نسخة
     * الحمولة على القرص ([HomeCatalogCache])، وهذه لا تُلمس إلا إن غابت.
     */
    private suspend fun seedCatalogFromDisk() {
        if (cachedCatalog?.isNotEmpty() == true) return

        // نسخة القرص من مستندات المحتوى نفسها، بنفس الإسقاط الذي يخدم الشبكة
        try {
            val snapshot = catalogQuery()
                .get(Source.CACHE)
                .await()
            if (snapshot.isEmpty) return
            val list = snapshot.documents.mapNotNull { doc ->
                try {
                    val data = doc.data
                    val content = if (data != null) {
                        ContentCard.fromData(doc.id, data)
                            .copy(v = ContentCard.PROJECTION_VERSION)
                            .toContent()
                    } else {
                        doc.toObject(Content::class.java)?.apply { id = doc.id }
                    }
                    content?.also { contentMemoryCache[doc.id] = it }
                } catch (e: Exception) {
                    null
                }
            }
            if (list.isNotEmpty() && cachedCatalog.isNullOrEmpty()) {
                cachedCatalog = list
                android.util.Log.d(
                    "ContentRepository",
                    "Fallback catalog read from disk: ${list.size} items"
                )
            }
        } catch (e: Exception) {
            android.util.Log.d("ContentRepository", "No catalog on disk yet: ${e.message}")
        }
    }

    private fun ensureCatalogListener() {
        // الحمولة خدَمت الكتالوج: لا مستمع على المجموعة إطلاقاً، وإلا لدفعنا
        // آلاف القراءات بعد قراءة واحدة
        if (catalogMode == CatalogMode.PAYLOAD || catalogMode == CatalogMode.SUPABASE) return
        if (catalogListener != null) return
        // الحمولة لم تُحاول بعد: الربط الآن يدفع ٦٢٩ قراءة قبل أن يصل الطلب
        // الواحد الذي جاء هذا المسار ليُلغيها. يُنتظر انتهاء المحاولة ثم
        // يُعاد السؤال، وقرارها هو الذي يقرر: حمولة أو مستمع
        val pending = payloadAttempt
        if (pending != null && !pending.isCompleted) {
            repositoryScope.launch {
                pending.await()
                ensureCatalogListener()
            }
            return
        }
        // محاولة انتهت بلا جواب قاطع (فشل عارض أو استسلام): لا مستمع.
        // الربط مسموح فقط بعد ABSENT، أو حين لم تُحاول الحمولة قط
        if (pending != null && !payloadAbsent) return
        synchronized(this) {
            if (catalogListener != null) return
            attachContentListener()
        }
        armListenerWatchdog()
    }

    /**
     * مستمع مستندات المحتوى: المصدر الوحيد للكتالوج حين لا توجد حمولة.
     *
     * كل مستند يُمرَّر على إسقاط الكارت نفسه ([ContentCard.fromData])، فما
     * يعرضه التطبيق من الخام ومن الحمولة سواء.
     */
    private fun attachContentListener() {
        // فايربيس للإشعارات فقط: مستمع مجموعة content لا يُفتح.
        //
        // هذا آخر مستمع كان يعمل في الرئيسية، وردّه PERMISSION_DENIED هو ما
        // أسقط التطبيق في 1.0.36. الكتالوج كله من Supabase (الحمولة ثم
        // المستند)، وغياب الحمولة يعني «الكتالوج غير متاح» لا «اقرأه من فايربيس»
        Diagnostics.note("catalog", "content listener disabled: Firebase is notifications only")
    }


    /** يحفظ الكتالوج على الجهاز بعد نجاح الطلب، ويجعله أول إطار في التشغيل التالي. */
    /**
     * [revision] رقم الخادم الذي جُلبت عنده هذه الكروت، ويُمرَّر كوسيط لا
     * كحقل مشترك: كتابتان متوازيتان كانتا تُوسمان محتوى قديماً برقم أحدث،
     * فيبدو حالياً في التشغيل التالي إلى الأبد
     */
    private fun rememberCatalog(items: List<Content>, revision: Long?) {
        if (items.isEmpty()) return
        cachedCatalog = items
        // نسخة بلا رقم لا تُكتب: التشغيل التالي كان يحجبها ويجلب من جديد
        // بهيكل عظمي — عقوبة سرعة على كل إقلاع، من الآلية التي وُضعت لتُسرّع.
        // مسار لا يعرف رقمه لا يمسح النسخة الموسومة، بل يتركها كما هي
        if (revision == null) {
            Diagnostics.note("cache", "not written: this path has no revision to stamp")
            return
        }
        // لا يُكتب إلا كتالوج وصل من مصدر مرّ بفحوصه: الحمولة المقبولة أو لقطة
        // المجموعة. الوسم بإصدار الإسقاط يمنع نسخة قديمة من أن تُرسم بعد رفعه
        repositoryScope.launch { catalogCache?.write(items, ContentCard.PROJECTION_VERSION, revision) }
    }

    private fun paintDeviceCopy(copy: HomeCatalogCache.Payload, verdict: String) {
        if (fetchApplied) {
            Diagnostics.note("look", "device copy NOT painted: a fetch already served this open")
            return
        }
        copyVerdict = when (verdict) {
            "current" -> CopyVerdict.Current
            "unverified" -> CopyVerdict.Unverified
            else -> CopyVerdict.KnownStale
        }
        if (copyVerdict == CopyVerdict.KnownStale) return
        _catalog.value = DataWithMetadata(copy.items, true)
        Diagnostics.note(
            "warmup",
            "device copy painted ${copy.items.size} items v${copy.version} ($verdict) " +
                "age=${(System.currentTimeMillis() - copy.savedAtMs) / 60_000L}m"
        )
    }

    /**
     * الرقم لم يُقرأ: يُعاد السؤال في الخلفية. إن طابق ما على الجهاز فالنسخة
     * حالية ويُرفع علم «غير متحقّقة»؛ وإن خالفه فالنسخة قديمة فيُجلب الجديد
     * بدل أن يبقى القديم معروضاً على أنه صحيح.
     */
    private suspend fun awaitRevisionThenDecide(stored: Long?) {
        repeat(4) { attempt ->
            kotlinx.coroutines.delay(5_000L * (attempt + 1))
            val server = SupabaseRevision.read() ?: return@repeat
            if (stored != null && server == stored) {
                _catalogStale.value = false
                Diagnostics.note("warmup", "device copy confirmed current on retry $attempt")
            } else {
                copyVerdict = CopyVerdict.KnownStale
                Diagnostics.note("warmup", "device copy stale on retry $attempt: refetching")
                retryCatalog()
            }
            return
        }
    }

    private fun markHadSnapshot() {
        if (catalogPrefs?.getBoolean(KEY_HAD_SNAPSHOT, false) != true) {
            catalogPrefs?.edit()?.putBoolean(KEY_HAD_SNAPSHOT, true)?.apply()
        }
    }

    /**
     * تنبيه فقط، وبلا فصل للمستمع: أول لقطة في تثبيت جديد هي الكتالوج كله،
     * وهي أبطأ لقطة في عمر التطبيق. فصلها وإعادة ربطها كان يرميها ويبدأ من
     * جديد. لذلك نترك المستمع مربوطاً ونعلّم الحالة، واللقطة تصل متى وصلت.
     * ولا يُسلَّح المؤقّت إلا لعملية لم تنجح لها لقطة قط (تثبيت أول أو بيانات
     * ممسوحة)؛ من نجحت له لقطة قبل اليوم يُفترض بطء أول لقطة عنده.
     */
    private fun armListenerWatchdog() {
        if (catalogRetried) return
        // كان يُتخطى لمن نجحت له لقطة قبل اليوم، فيبقى من ضاع مستمعه بلا
        // انبعاث وبلا هيكل عظمي إلى الأبد. المراقب يُسلَّح دائماً
        catalogRetried = true
        repositoryScope.launch {
            // مؤشر قصير لا دوّار بلا نهاية.
            // بلا نسخة على الجهاز لا شيء ينتظر: أربع ثوانٍ ثم رسالة صريحة.
            // ومع نسخة، لا تُعرض وهي قديمة والطلب حيّ: يُنتظر انتهاء أول طلب
            // (نجح أو فشل)، وبعدها تُعرض معلَّمة بأنها لم تُحدَّث. عرضها في
            // منتصف الطلب هو بالضبط «القديم ثم الجديد» الذي يُشتكى منه، وسقف
            // الانتظار عشرون ثانية حتى لا يبقى الهيكل العظمي بلا نهاية.
            // لا ساعة إيقاف هنا: الشريط يظهر حين تنتهي المحاولة الأولى بالفشل،
            // لا بعد مدة نختارها. كل مدة كانت تُخطئ في اتجاه: أربع ثوانٍ
            // أعلنت الفشل على تحميل سليم، وخمس وعشرون أعلنته على تحميل يحتاج
            // خمساً وثلاثين. الانتظار الآن على نتيجة المحاولة نفسها، ومهلتها
            // هي السقف الوحيد
            while (!firstAttemptSettled && catalogSnapshots == 0) {
                delay(250)
            }
            if (catalogSnapshots > 0) return@launch
            _catalogStale.value = true
            // القديم المعروف لا يُرسم هنا ولا في أي مراقب
            if (_catalog.value == null && copyVerdict != CopyVerdict.KnownStale) {
                val fallback = cachedCatalog
                _catalog.value = DataWithMetadata(fallback ?: emptyList(), fallback != null)
            }
            if (cachedCatalog == null) _catalogFailed.value = true
            // «لا لقطة» بينما محاولة حيّة ليست فشلاً: هي بطء. تسجيلها كخطأ
            // كان يملأ سجل الأعطال على كل إقلاع بارد سليم
            if (catalogAttemptJob?.isActive == true) {
                Diagnostics.note(
                    "watchdog",
                    "no snapshot yet but an attempt is still running; not recording a failure"
                )
                return@launch
            }
            Diagnostics.error(
                "watchdog",
                "no catalog snapshot within the wait; device copy=${cachedCatalog?.size ?: 0}"
            )
            android.util.Log.w(
                "ContentRepository",
                "No catalog snapshot yet; showing ${if (cachedCatalog != null) "the device copy" else "an empty catalog"}"
            )
        }
    }

    /**
     * إعادة محاولة يدوية من شريط «تعذّر تحديث المحتوى»: يفصل المستمع ويعيد
     * ربطه، ويعيد تسليح المراقب. المحتوى المعروض لا يُمسح، فإن فشلت المحاولة
     * بقي ما يراه المستخدم ولم تتحول الشاشة إلى فراغ.
     */
    /**
     * التطبيق في المقدمة أو لا. الاستطلاع الدوري لا يعمل في الخلفية: لا يحمل
     * حالة تُبنى من جديد، فإيقافه توفير صافٍ بلا كلفة إعادة ربط.
     */
    fun setForeground(foreground: Boolean) {
        if (foreground) {
            // تسخين عند العودة: رقم واحد صغير. تحرّك الرقم يعني أن ما على
            // الجهاز قديم، فيُجلب قبل أن يفتح هو الشاشة — لا بعدها
            repositoryScope.launch {
                val server = SupabaseRevision.read() ?: return@launch
                val known = catalogCache?.read()?.revision
                if (known == null || known != server) {
                    copyVerdict = CopyVerdict.KnownStale
                    Diagnostics.note("warm", "resume: revision $server != device $known; refetching")
                    startCatalogAttempt("revision")
                }
            }
            if (catalogMode == CatalogMode.PAYLOAD || catalogMode == CatalogMode.SUPABASE) {
                startPayloadPolling()
            } else if (catalogSnapshots == 0) {
                // لم يخدم شيء بعد: العودة إلى المقدمة محاولة جديدة فوراً
                startCatalogAttempt("foreground")
            }
        } else {
            payloadPollJob?.cancel()
            payloadPollJob = null
        }
    }

    fun retryCatalog() {
        catalogRetried = false
        _catalogFailed.value = false
        payloadPollJob?.cancel()
        payloadPollJob = null
        servedPath = null
        synchronized(this) {
            catalogListener?.remove()
            catalogListener = null
        }
        if (catalogMode == CatalogMode.PAYLOAD || catalogMode == CatalogMode.SUPABASE) {
            catalogMode = CatalogMode.UNKNOWN
        }
        // محاولة جديدة: يُقفل المستمع حتى تنتهي، فلا تُدفع ٦٢٩ قراءة في طريق
        // المحاولة التي قد تنجح من طلب واحد
        Diagnostics.catalogProblem(null)
        startCatalogAttempt("retry")
    }

    /** حمولة الكتالوج الواحدة كما تصل: البطاقات ووقت بنائها وهل هي قديمة. */
    private data class HomePayload(
        val cards: List<Content>,
        val builtAtMs: Long,
        val stale: Boolean = false
    )

    /**
     * الحمولة من Supabase: المصدر الأول للكتالوج.
     *
     * طلب HTTPS واحد يقرأ صفاً واحداً مهما كبر الكتالوج، في مقابل ٦٢٩ قراءة
     * محسوبة على فايربيز — وهي التي استنفدت الحد المجاني وأفرغت الشاشات.
     * كل رفض أو فشل يُكتب في لوحة التشخيص بنصّه الكامل، والانتقال إلى فايربيز
     * لا يحدث إلا بعده.
     */
    private suspend fun trySupabaseOnce(): SourceOutcome {
        // الرقم قبل قراءة الكتالوج لا بعدها، ويُمرَّر كوسيط: وسم محتوى
        // أقدم برقم أحدث يجعله يبدو حالياً في التشغيل التالي
        val revisionForThisFetch = SupabaseRevision.read()
        if (!SupabaseCatalogPayload.isConfigured()) {
            Diagnostics.error(
                "supabase",
                "CATALOG_SUPABASE_URL / CATALOG_SUPABASE_KEY فارغان في BuildConfig"
            )
            Diagnostics.catalogProblem(R.string.catalog_problem_config)
            return SourceOutcome.ABSENT
        }
        val started = System.currentTimeMillis()
        val payload = try {
            withContext(Dispatchers.IO) {
                SupabaseCatalogPayload.fetch(CARDS_FRESH_MS, CLOCK_SKEW_MS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SupabaseCatalogPayload.PayloadException) {
            val text = e.message ?: "unknown"
            Diagnostics.error("supabase", text)
            if (e.schemaMismatch) {
                // الحمولة موجودة لكن بإصدار آخر: الشاشات تنتظر إعادة البناء،
                // ولا تُقرأ ٦٣٤ وثيقة (١٠٫٩ ميجا) بدلاً منها
                return SourceOutcome.SCHEMA_MISMATCH
            }
            if (e.transient) {
                Diagnostics.catalogProblem(catalogProblemFor(text))
                return SourceOutcome.TRANSIENT
            }
            return SourceOutcome.ABSENT
        } catch (e: Exception) {
            val text = "${e.javaClass.name}: ${e.message}"
            Diagnostics.error("supabase", text)
            Diagnostics.catalogProblem(catalogProblemFor(text))
            return SourceOutcome.TRANSIENT
        }
        val totalMs = System.currentTimeMillis() - started
        Diagnostics.note(
            "supabase",
            "ok http=${payload.elapsedMs}ms total=${totalMs}ms ${payload.bytes}B " +
                "cards=${payload.cards.size} builtAtMs=${payload.builtAtMs} " +
                "age=${(System.currentTimeMillis() - payload.builtAtMs) / 60_000L}m"
        )
        serveCatalog(
            HomePayload(payload.cards.map { it.toContent() }, payload.builtAtMs, payload.stale),
            "supabase",
            CatalogMode.SUPABASE,
            revisionForThisFetch
        )
        return SourceOutcome.SERVED
    }

    /** حمولة فايربيز: يُسجَّل فشلها، ويُقال هل كان عارضاً أم قاطعاً. */
    private suspend fun tryFirestorePayloadOnce(): SourceOutcome {
        payloadFailureTransient = false
        val payload = readHomePayload() ?: return if (payloadFailureTransient) {
            SourceOutcome.TRANSIENT
        } else {
            SourceOutcome.ABSENT
        }
        serveCatalog(payload, "payload", CatalogMode.PAYLOAD)
        return SourceOutcome.SERVED
    }

    /**
     * جملة عربية واحدة تشرح سبب تعطّل الكتالوج على الشاشة الفارغة. النص
     * الكامل يبقى في اللوحة؛ هذه للعين لا للتشخيص.
     */
    private fun catalogProblemFor(text: String): Int = when {
        text.contains("Unable to resolve host") ||
            text.contains("UnknownHost") ||
            text.contains("Failed to connect") ||
            text.contains("ConnectException") ||
            text.contains("SocketTimeout") ||
            text.contains("timeout", ignoreCase = true) ->
            R.string.catalog_problem_offline
        text.contains("HTTP 401") || text.contains("HTTP 403") ->
            R.string.catalog_problem_key_rejected
        text.contains("HTTP 404") ->
            R.string.catalog_problem_table_missing
        text.contains("HTTP 429") || text.contains("HTTP 5") ->
            R.string.catalog_problem_busy
        text.contains("RESOURCE_EXHAUSTED") ->
            R.string.catalog_problem_quota
        text.contains("PERMISSION_DENIED") ->
            R.string.catalog_problem_rules
        else -> R.string.catalog_problem_generic
    }

    /** 429 وUNAVAILABLE والمهل عارضة؛ رفض الصلاحية قاطع. */
    private fun firestoreFailureIsTransient(e: Exception): Boolean {
        val message = e.message.orEmpty()
        if (message.contains("PERMISSION_DENIED") || message.contains("NOT_FOUND")) return false
        if (message.contains("INVALID_ARGUMENT") || message.contains("FAILED_PRECONDITION")) return false
        return true
    }

    /**
     * تسليم الكتالوج من مصدره: الحالة والمسار والعدّاد في مكان واحد، فلا
     * يخدم مصدرٌ الكتالوج ولوحة التشخيص تقول غيره.
     */
    private fun serveCatalog(
        payload: HomePayload,
        path: String,
        mode: CatalogMode,
        revision: Long? = null
    ) {
        fetchApplied = true
        Diagnostics.note("fetch", "served from $path (${payload.cards.size} cards)")
        catalogMode = mode
        Diagnostics.catalogMode = if (mode == CatalogMode.SUPABASE) "SUPABASE" else "PAYLOAD"
        appliedPayloadBuiltAt = payload.builtAtMs
        catalogSnapshots++
        markHadSnapshot()
        // حمولة قديمة تُخدَم معلَّمة، لا تُرفض. والراية تُضبط من الحمولة نفسها
        _catalogStale.value = payload.stale
        // نجاح الحمولة يعني أن مستمع المجموعة لم يبقَ له سبب: إن كان قد
        // رُبط في محاولة سابقة يزال الآن، وإلا دفعنا قراءات لا تُقرأ
        synchronized(this) {
            catalogListener?.remove()
            catalogListener = null
        }
        _catalogFailed.value = false
        _catalogEmpty.value = payload.cards.isEmpty()
        // الكروت تدخل ذاكرة المحتوى: شاشة التفاصيل تقرأ منها، وبلا هذا كانت
        // تعتمد على فايربيز وحده فتفشل حين يفشل
        payload.cards.forEach { contentMemoryCache[it.safeId] = it }
        _catalog.value = DataWithMetadata(payload.cards, false)
        // الحمولة طُبِّقت: مفتاح فهرس الحلقة يصبح builtAt الحقيقي، وحمولة
        // مختلفة تُسقط الفهرس. (clearEpisodeIndex وحدها كانت تترك الملف)
        com.cinematixapp.app.data.remote.SupabaseContentRow.onPayloadApplied(payload.builtAtMs)
        Diagnostics.emitted(payload.cards.size, false)
        rememberCatalog(payload.cards, revision)
        logServedPath(path, payload.cards.size)
        Diagnostics.catalogProblem(null)
        startPayloadPolling()
    }

    /**
     * نسخة الجهاز بعد ست ثوانٍ من الانتظار، معلَّمة بأنها لم تُحدَّث.
     *
     * نفس سلوك مراقب المستمع، لكن لمحاولة الحمولة: بلا نسخة على الجهاز لا
     * شيء يُعرض، فالانتظار يكمل حتى يصل رد أو يفشل الطلب.
     */
    private fun armPayloadWatchdog() {
        val cached = cachedCatalog ?: return
        if (catalogSnapshots > 0) return
        repositoryScope.launch {
            delay(PAYLOAD_SLOW_MS)
            if (catalogSnapshots > 0) return@launch
            if (_catalog.value != null) return@launch
            if (copyVerdict == CopyVerdict.KnownStale) {
                Diagnostics.note("watchdog", "device copy NOT shown: the revision says it is stale")
                return@launch
            }
            _catalogStale.value = true
            _catalog.value = DataWithMetadata(cached, true)
            Diagnostics.note(
                "watchdog",
                "device copy shown after ${PAYLOAD_SLOW_MS}ms while the payload request was in flight"
            )
        }
    }

    /**
     * رفض حمولة فايربيز: يُسجَّل بنصّه في اللوحة. الرفض الصامت هو ما كان
     * يُسقط التطبيق على مستمع المجموعة بلا أن يعرف أحد السبب.
     *
     * [transient] يفرّق عطلاً عارضاً عن جواب قاطع: الوثيقة الغائبة أو رفض
     * المخطط يعني «لا حمولة هنا»، أما 429 أو انقطاع الشبكة فيعني «أعد لاحقاً».
     */
    private fun rejectFirestorePayload(reason: String, transient: Boolean = false) {
        android.util.Log.d("ContentRepository", "Home payload rejected: $reason")
        Diagnostics.error("payload", reason)
        payloadFailureTransient = transient
        if (transient) Diagnostics.catalogProblem(catalogProblemFor(reason))
    }

    /**
     * وقت بناء حمولة فايربيز: `builtAtMs` الرقمي، ثم `builtAt` كـTimestamp،
     * ثم `builtAt` كنص ISO. الثلاثة مقبولة، فالحمولة التي يكتبها خط الأنابيب
     * الجديد لا تُرفض لاختلاف ترميز الوقت.
     */
    private fun payloadBuiltAtMs(snapshot: DocumentSnapshot): Long {
        val fromMs = (snapshot.get("builtAtMs") as? Number)?.toLong() ?: 0L
        if (fromMs > 0L) return fromMs
        val stamp = snapshot.getTimestamp("builtAt")?.toDate()?.time ?: 0L
        if (stamp > 0L) return stamp
        val text = snapshot.get("builtAt") as? String ?: return 0L
        return SupabaseCatalogPayload.parseIsoMillis(text)
    }

    /**
     * الحمولة من صفّ `app_status/home_payload` في Supabase.
     *
     * نفس شروط Firestore بالضبط: نسخة مخطط معروفة، وقت بناء موجود، عدد بطاقات
     * يطابق `cardCount`، ونسخة معروفة على كل بطاقة. أي شرط لا يتحقق يعيد null
     * ليعمل المسار القديم — لا تُستخدم حمولة نصف صالحة.
     */
    private suspend fun readHomePayloadFromSupabase(): HomePayload? {
        val data = com.cinematixapp.app.data.remote.SupabaseContent.fetchCataloguePayload()
            ?: return null
        val schemaVersion = data.optInt("schemaVersion", -1)
        if (schemaVersion != ContentCard.PROJECTION_VERSION) {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: schemaVersion $schemaVersion")
            return null
        }
        val builtAt = data.optLong("builtAtMs", 0L).takeIf { it > 0L } ?: run {
            val iso = data.optString("builtAt")
            if (iso.isBlank()) 0L else parseDate(iso)
        }
        if (builtAt <= 0L) {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: no builtAt")
            return null
        }
        val raw = data.optJSONArray("cards") ?: run {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: no cards array")
            return null
        }
        val maps = ArrayList<Any?>(raw.length())
        for (i in 0 until raw.length()) {
            val card = raw.optJSONObject(i) ?: return null
            maps.add(com.cinematixapp.app.data.remote.SupabaseContent.toMap(card))
        }
        val cards = parsePayloadCards(maps) ?: run {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: unreadable card")
            return null
        }
        if (cards.isEmpty()) return null
        if (cards.any { it.v != ContentCard.PROJECTION_VERSION }) {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: unknown card version")
            return null
        }
        val declared = data.optInt("cardCount", -1)
        if (declared != cards.size) {
            android.util.Log.d("ContentRepository", "Supabase payload rejected: cardCount $declared vs ${cards.size}")
            return null
        }
        val stale = (System.currentTimeMillis() - builtAt) > CARDS_FRESH_MS
        return HomePayload(cards.map { it.toContent() }, builtAt, stale)
    }

    /**
     * الكتالوج كوثيقة واحدة: `app_status/home_payload` في فايربيز.
     *
     * تُقرأ بعد Supabase، وإن وُجدت صحيحة فالكتالوج هو هي ولا تُقرأ المجموعة
     * إطلاقاً — قراءة واحدة لكل إقلاع مهما كبر الكتالوج. وأي حالة غير مكتملة
     * (وثيقة غائبة، نسخة مخطط أخرى، مصفوفة فارغة، عدد لا يطابق `cardCount`،
     * بطاقة بنسخة لا نعرفها) تُعيد null ليعمل المسار القديم كما هو: لا تُستخدم
     * حمولة نصف صالحة، لأن نصف كتالوج يخفي محتوى بصمت.
     */
    private suspend fun readHomePayload(): HomePayload? {
        // Supabase أولاً: الصفّ الذي يبنيه الموقع بعد كل حفظ. نفس الفحوص أدناه
        // تُطبَّق على ما يصل منه، وأي نقص فيه يُسقطه ويعود مسار Firestore كما هو
        readHomePayloadFromSupabase()?.let { return it }

        val snapshot = try {
            withTimeoutOrNull(PAYLOAD_READ_TIMEOUT_MS) {
                firestore.collection(HOME_PAYLOAD_COLLECTION)
                    .document(HOME_PAYLOAD_DOC)
                    .get(Source.SERVER)
                    .await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            rejectFirestorePayload(
                "unreadable: ${e.javaClass.name}: ${e.message}",
                transient = firestoreFailureIsTransient(e)
            )
            return null
        } ?: run {
            rejectFirestorePayload(
                "no response within ${PAYLOAD_READ_TIMEOUT_MS}ms",
                transient = true
            )
            return null
        }

        if (!snapshot.exists()) {
            rejectFirestorePayload("document app_status/home_payload does not exist")
            return null
        }

        val schemaVersion = (snapshot.get("schemaVersion") as? Number)?.toInt() ?: -1
        if (schemaVersion != ContentCard.PROJECTION_VERSION) {
            rejectFirestorePayload(
                "schemaVersion $schemaVersion != ${ContentCard.PROJECTION_VERSION}"
            )
            return null
        }

        // العمر قبل الأجزاء: حمولة قديمة لا تستحق قراءة أجزائها
        val builtAt = payloadBuiltAtMs(snapshot)
        if (builtAt <= 0L) {
            rejectFirestorePayload("no builtAt and no builtAtMs")
            return null
        }
        // العمر لا يرفض الحمولة: تُخدَم معلَّمة بأنها قديمة، وهو أفضل من
        // النزول إلى مستمع المجموعة على حساب حدّ مستنفد
        val stale = (System.currentTimeMillis() - builtAt) > CARDS_FRESH_MS

        // شكلان: مستند واحد يحمل cards، أو فهرس يحمل parts وأجزاءه في
        // app_status/home_payload_p0..pN
        val single = snapshot.get("cards") as? List<*>
        val cards: List<ContentCard> = if (single != null) {
            parsePayloadCards(single) ?: run {
                rejectFirestorePayload("a card in the single-document cards array is unreadable")
                return null
            }
        } else {
            readPayloadParts(snapshot) ?: run {
                // جزء لم يُقرأ: الأغلب أنه 429 أو مهلة، فيُعاد ولا يُنزل
                // إلى المستمع. حمولة ناقصة أسوأ من انتظار
                rejectFirestorePayload("index document with parts is incomplete", transient = true)
                return null
            }
        }
        if (cards.isEmpty()) {
            rejectFirestorePayload("payload carries no cards")
            return null
        }
        if (cards.any { it.v != ContentCard.PROJECTION_VERSION }) {
            rejectFirestorePayload("a card carries an unknown projection version")
            return null
        }
        // العدد المعلن شرط لا معلومة: عنصر تالف في المنتصف يُسقط البطاقة، فتبقى
        // حمولة تُقرأ بلا خطأ وتعرض كتالوجاً ناقصاً بصمت
        val declared = (snapshot.get("cardCount") as? Number)?.toInt() ?: -1
        if (declared != cards.size) {
            rejectFirestorePayload("cardCount $declared vs ${cards.size} present")
            return null
        }
        return HomePayload(cards.map { it.toContent() }, builtAt, stale)
    }

    /**
     * بطاقات مصفوفة واحدة — من المستند الواحد أو من أحد الأجزاء.
     * عنصر تالف واحد يُسقط المصفوفة كلها: الحمولة لا تُعرض ناقصة.
     */
    private fun parsePayloadCards(raw: List<*>): List<ContentCard>? {
        if (raw.isEmpty()) return null
        val cards = raw.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            @Suppress("UNCHECKED_CAST")
            val data = map as Map<String, Any?>
            try {
                ContentCard.fromData((data["id"] as? String).orEmpty(), data)
            } catch (e: Exception) {
                null
            }
        }
        return if (cards.size == raw.size) cards else null
    }

    /**
     * الحمولة المجزأة: الفهرس صغير ويحمل cardCount وpartCount وقائمة parts،
     * والبطاقات في أجزاء منفصلة تحت سقف مستند واحد.
     *
     * تُقرأ الأجزاء كلها معاً لا واحدة بعد أخرى، وتُجمَّع بالترتيب الذي تعطيه
     * القائمة. وغياب جزء واحد أو فشل قراءته يُسقط الحمولة كلها: حمولة ناقصة
     * أسوأ من المجموعة، لأنها تبدو كتالوجاً كاملاً.
     */
    private suspend fun readPayloadParts(index: DocumentSnapshot): List<ContentCard>? {
        val partCount = (index.get("partCount") as? Number)?.toInt() ?: -1
        val parts = index.get("parts") as? List<*> ?: return null
        if (partCount <= 0 || parts.size != partCount) {
            android.util.Log.d(
                "ContentRepository",
                "Payload rejected: partCount $partCount vs ${parts.size} parts"
            )
            return null
        }
        val ids = parts.mapIndexed { position, value ->
            when (value) {
                // الاسم قد يصل كاملاً أو لاحقة فقط: «p0» تعني home_payload_p0
                is String -> {
                    val name = value.trim()
                    when {
                        name.isEmpty() -> "${HOME_PAYLOAD_DOC}_p$position"
                        name.startsWith(HOME_PAYLOAD_DOC) -> name
                        else -> "${HOME_PAYLOAD_DOC}_$name"
                    }
                }
                is Number -> "${HOME_PAYLOAD_DOC}_p${value.toInt()}"
                else -> "${HOME_PAYLOAD_DOC}_p$position"
            }
        }
        val collection = firestore.collection(HOME_PAYLOAD_COLLECTION)
        val docs = coroutineScope {
            ids.map { id ->
                async {
                    try {
                        withTimeoutOrNull(PAYLOAD_READ_TIMEOUT_MS) {
                            collection.document(id).get(Source.SERVER).await()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.d(
                            "ContentRepository",
                            "Payload part $id unreadable: ${e.message}"
                        )
                        null
                    }
                }
            }.awaitAll()
        }
        val cards = ArrayList<ContentCard>()
        docs.forEachIndexed { position, doc ->
            if (doc == null || !doc.exists()) {
                android.util.Log.d("ContentRepository", "Payload rejected: part $position missing")
                return null
            }
            val data = doc.data ?: return null
            // اسم حقل البطاقات في الجزء غير مثبت في العقد: يُقبل أي حقل يحمل
            // مصفوفة من كائنات، والعدد المعلن في الفهرس يكشف أي خطأ
            val list = data.values.firstOrNull { value ->
                value is List<*> && value.isNotEmpty() && value.all { it is Map<*, *> }
            } as? List<*> ?: run {
                android.util.Log.d("ContentRepository", "Payload rejected: part $position has no cards")
                return null
            }
            val parsed = parsePayloadCards(list) ?: return null
            cards.addAll(parsed)
        }
        return cards
    }

    /** يُكتب مرة عند أول خدمة، ومرة أخرى إن تغيّر المسار. */
    private fun logServedPath(path: String, count: Int) {
        if (servedPath == path) return
        servedPath = path
        Diagnostics.servedPath = path
        Diagnostics.note("served", "$path ($count items)")
        android.util.Log.i("ContentRepository", "Catalog served by $path ($count items)")
    }

    /**
     * عمر الحمولة من الفهرس وحده، بلا أجزاء. يُستخدم في الاستطلاع: خمس دقائق
     * بين كل قراءة وأخرى، وقراءة واحدة لا 1+N.
     */
    private suspend fun readPayloadBuiltAt(): Long {
        val snapshot = try {
            withTimeoutOrNull(PAYLOAD_READ_TIMEOUT_MS) {
                firestore.collection(HOME_PAYLOAD_COLLECTION)
                    .document(HOME_PAYLOAD_DOC)
                    .get(Source.SERVER)
                    .await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return 0L
        if (!snapshot.exists()) return 0L
        return payloadBuiltAtMs(snapshot)
    }

    /**
     * استطلاع خفيف بعد خدمة الحمولة: قراءة واحدة كل خمس دقائق للوثيقة نفسها،
     * فإن تغيّر `builtAt` تُستبدل القائمة في مكانها. بلا هذا لا يظهر محتوى
     * جديد أُضيف أثناء الجلسة حتى يُعاد فتح التطبيق.
     */
    private fun startPayloadPolling() {
        if (payloadPollJob?.isActive == true) return
        payloadPollJob = repositoryScope.launch {
            while (isActive) {
                delay(PAYLOAD_POLL_MS)
                when (catalogMode) {
                    // Supabase يخدم: فحص حقل واحد، والحمولة تُقرأ فقط إذا
                    // تغيّر builtAtMs فعلاً
                    CatalogMode.SUPABASE -> refreshFromSupabaseInPlace()
                    // فايربيز يخدم: الفهرس وحده أولاً، والأجزاء لا تُقرأ إلا
                    // إذا تغيّر builtAt
                    CatalogMode.PAYLOAD -> refreshFromFirestoreInPlace()
                    else -> return@launch
                }
            }
        }
    }

    /** تحديث في مكانه من Supabase: فحص رخيص، ثم الحمولة إن تغيّر وقت بنائها. */
    private suspend fun refreshFromSupabaseInPlace() {
        val stamp = try {
            withContext(Dispatchers.IO) { SupabaseCatalogPayload.probeBuiltAtMs() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Diagnostics.error(
                "supabase-poll",
                (e as? SupabaseCatalogPayload.PayloadException)?.message
                    ?: "${e.javaClass.name}: ${e.message}"
            )
            return
        }
        if (stamp <= 0L) return
        if (stamp == appliedPayloadBuiltAt) return
        // وقت البناء تغيّر: الحمولة تُقرأ كاملة وتُطبَّق في مكانها
        val fresh = try {
            withContext(Dispatchers.IO) {
                SupabaseCatalogPayload.fetch(CARDS_FRESH_MS, CLOCK_SKEW_MS)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Diagnostics.error(
                "supabase-poll",
                (e as? SupabaseCatalogPayload.PayloadException)?.message
                    ?: "${e.javaClass.name}: ${e.message}"
            )
            return
        }
        if (fresh.builtAtMs <= 0L) return
        if (fresh.builtAtMs == appliedPayloadBuiltAt) return
        appliedPayloadBuiltAt = fresh.builtAtMs
        com.cinematixapp.app.data.remote.SupabaseContentRow.onPayloadApplied(fresh.builtAtMs)
        val cards = fresh.cards.map { it.toContent() }
        cards.forEach { contentMemoryCache[it.safeId] = it }
        _catalog.value = DataWithMetadata(cards, false)
        rememberCatalog(cards, null)
        Diagnostics.note("supabase", "payload refreshed in place (${cards.size} items)")
    }

    /** تحديث في مكانه من فايربيز: نفس السلوك السابق، منقولاً بلا تغيير. */
    private suspend fun refreshFromFirestoreInPlace() {
        // الفهرس وحده أولاً: قراءة واحدة كل خمس دقائق، لا قراءة لكل جزء.
        // الأجزاء لا تُقرأ إلا إذا تغيّر builtAt فعلاً
        val stamp = readPayloadBuiltAt()
        if (stamp <= 0L) return
        if (stamp == appliedPayloadBuiltAt) return
        val fresh = readHomePayload() ?: return
        // بلا builtAt لا شيء يُطبَّق: وإلا لأُعيد تطبيق الحمولة وكتابتها
        // على القرص كل خمس دقائق بلا نهاية
        if (fresh.builtAtMs <= 0L) return
        if (fresh.builtAtMs == appliedPayloadBuiltAt) return
        appliedPayloadBuiltAt = fresh.builtAtMs
        com.cinematixapp.app.data.remote.SupabaseContentRow.onPayloadApplied(fresh.builtAtMs)
        _catalog.value = DataWithMetadata(fresh.cards, false)
        rememberCatalog(fresh.cards, null)
        android.util.Log.i(
            "ContentRepository",
            "Home payload refreshed in place (${fresh.cards.size} items)"
        )
    }

    /**
     * محاولة واحدة كاملة، بالترتيب الصريح:
     *
     * ١. صف Supabase — طلب HTTPS واحد، لا قراءة محسوبة.
     * ٢. وثيقة الحمولة في فايربيز — قراءة واحدة (وأجزاؤها إن كانت مجزأة).
     * ٣. مستندات المحتوى — المستمع الكامل، آخر مسار وأغلاه.
     *
     * الانتقال من مسار إلى الذي بعده لا يحدث إلا بفشل مسجَّل في اللوحة بنصّه.
     * يُستدعى من الإقلاع ومن «إعادة المحاولة».
     */
    private suspend fun loadCatalogOnce(gate: CompletableDeferred<Unit>) {
        try {
            attemptStartedAt = System.currentTimeMillis()
            // الرقم يُقرأ داخل مسار الجلب نفسه (trySupabaseOnce) ويُمرَّر
            // كوسيط إلى الكتابة، لا كحقل مشترك بين كوروتين
            armPayloadWatchdog()
            var attempt = 0
            while (true) {
                // ١. بلا شبكة لا يُرسل طلب أصلاً: يُنتظر بدل أن يفشل.
                //    فشل DNS في الإقلاع البارد كان يقع قبل جاهزية الشبكة
                if (!hasNetwork()) {
                    attempt++
                    awaitingNetwork = true
                    Diagnostics.catalogProblem(R.string.catalog_problem_no_network)
                    Diagnostics.note("net", "no network; attempt $attempt skipped")
                    // بلا شبكة لا معنى للانتظار الطويل: محاولة سماح واحدة
                    // (قد تسبق جاهزية الشبكة بجزء من الثانية) ثم تُقال الحالة
                    if (attempt >= 2) {
                        Diagnostics.error("net", "no network; giving up after $attempt attempts")
                        markCatalogFailedIfEmpty()
                        return
                    }
                    awaitRetry(attempt)
                    continue
                }

                attempt++
                awaitingNetwork = false
                var schemaMismatch = false

                // ٢. Supabase أولاً
                when (trySupabaseOnce()) {
                    SourceOutcome.SERVED -> return
                    SourceOutcome.TRANSIENT -> {
                        // عطل عارض متكرر: تُجرَّب وثيقة فايربيز أيضاً — قراءة
                        // واحدة، لا ٦٢٩ — بدل الانتظار حتى نهاية التراجع.
                        // من المحاولة الثالثة: الأولى قد تكون سبق الشبكة
                        if (attempt >= 3) {
                            when (tryFirestorePayloadOnce()) {
                                SourceOutcome.SERVED -> return
                                SourceOutcome.ABSENT -> break
                                SourceOutcome.TRANSIENT -> Unit
                                // إصدار آخر: لا سقوط إلى المستندات، بل انتظار
                                SourceOutcome.SCHEMA_MISMATCH -> Unit
                            }
                        }
                    }
                    SourceOutcome.ABSENT -> {
                        // ٣. جواب قاطع: يُجرَّب صف الحمولة في فايربيز
                        when (tryFirestorePayloadOnce()) {
                            SourceOutcome.SERVED -> return
                            SourceOutcome.ABSENT -> break
                            SourceOutcome.TRANSIENT -> Unit
                            SourceOutcome.SCHEMA_MISMATCH -> Unit
                        }
                    }
                    SourceOutcome.SCHEMA_MISMATCH -> {
                        // وثيقة فايربيز تحمل الحقل نفسه: محاولة واحدة، ثم انتظار.
                        // لا سقوط إلى مستندات المحتوى بسبب إصدار
                        schemaMismatch = true
                        if (tryFirestorePayloadOnce() == SourceOutcome.SERVED) return
                    }
                }

                if (schemaMismatch) {
                    firstAttemptSettled = true
                    Diagnostics.error(
                        "payload",
                        "schema mismatch: waiting for a rebuild, not reading documents"
                    )
                    if (attempt >= RETRY_MAX_ATTEMPTS) {
                        markCatalogFailedIfEmpty()
                        return
                    }
                    awaitRetry(attempt)
                    continue
                }

                // أول محاولة انتهت بنتيجة: من هنا يجوز للمراقب أن يعرض
                // نسخة الجهاز معلَّمة بأنها لم تُحدَّث
                firstAttemptSettled = true

                if (attempt >= RETRY_MAX_ATTEMPTS) {
                    Diagnostics.error(
                        "catalog",
                        "gave up after $attempt attempts; no collection listener on a transient failure"
                    )
                    markCatalogFailedIfEmpty()
                    return
                }
                awaitRetry(attempt)
            }

            // ٤. لا حمولة في أي مصدر بجواب قاطع: مستندات المحتوى
            payloadAbsent = true
            logServedPath("content", 0)
            seedCatalogFromDisk()
            // من هنا لا حمولة: يُفتح الباب للمستمع قبل ربطه، وإلا انتظر نفسه
            gate.complete(Unit)
            ensureCatalogListener()
        } finally {
            // كل جامع للكتالوج كان ينتظر هذه المحاولة يصله الإذن الآن
            gate.complete(Unit)
            Diagnostics.nextRetryAt = 0L
            // كل خروج من هذه الدالة ينهي المحاولة، بما فيه استثناء لم يمسكه
            // أحد (تحليل ١٫٢ ميجابايت، OOM، خطأ في الخدمة نفسها). بلا هذا
            // بقي المراقب ينتظر علماً لا يُرفع أبداً، فبقيت الشاشة على الهيكل
            // بلا شريط ولا إعادة محاولة إلى آخر عمر العملية.
            // والشرط على catalogSnapshots لا على مسار النجاح: الصفّ الذي خُدم
            // يرفع العدّاد، فلا يُعلَن فشل على تحميل نجح
            // محاولة أُلغيت ليست محاولة فشلت: كانت تُعلِم المراقب «انتهت»
            // فيستيقظ ويكتب انهياراً كاذباً بينما الجلب الذي خلفها ناجح
            val cancelled = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false
            if (!cancelled) {
                if (!firstAttemptSettled) {
                    firstAttemptSettled = true
                    if (catalogSnapshots == 0) markCatalogFailedIfEmpty()
                }
            }
        }
    }

    /** تراجع قبل المحاولة التالية، مع نشر وقتها في اللوحة. */
    private suspend fun awaitRetry(attempt: Int) {
        val delayMs = retryDelayMs(attempt)
        Diagnostics.nextRetryAt = System.currentTimeMillis() + delayMs
        // بلا نسخة على الجهاز لا شيء يُعرض: تُقال الحالة صراحةً بدل هيكل أبدي.
        // من المحاولة الثانية، لا الأولى: الأولى قد تسبق جاهزية الشبكة بجزء
        // من الثانية، ووميض خطأ ثم محتوى أسوأ من هيكل لحظة
        // شبكة موجودة والطلب بطيء: يُنتظر حتى السقف قبل أن يُعرض الزر،
        // فالانتظار على اتصال بطيء أفضل من إعلان فشل على اتصال يعمل
        val elapsed = System.currentTimeMillis() - attemptStartedAt
        if (elapsed >= SLOW_CAP_MS || !hasNetwork()) markCatalogFailedIfEmpty()
        delay(delayMs)
        Diagnostics.nextRetryAt = 0L
    }

    private fun retryDelayMs(attempt: Int): Long {
        val index = (attempt - 1).coerceIn(0, RETRY_DELAYS_MS.size - 1)
        return RETRY_DELAYS_MS[index]
    }

    /** الشاشة الفارغة: لا شيء معروض ولا نسخة على الجهاز. */
    private fun markCatalogFailedIfEmpty() {
        if (_catalog.value != null) return
        // نسخة محجوبة لأن الرقم أثبت أنها قديمة = لا شيء يُعرض. كانت تُحسب
        // «لدينا نسخة» فيمتنع إعلان الفشل، ويبقى المستخدم أمام هيكل عظمي
        // بلا رسالة ولا زر — نفس الشكوى التي قالها عن صفحة الحساب
        if (cachedCatalog != null && copyVerdict != CopyVerdict.KnownStale) return
        _catalogFailed.value = true
    }

    /**
     * محاولة كتالوج واحدة جارية. تُلغى الجارية وتُستأنف عند عودة الشبكة أو
     * عودة التطبيق إلى المقدمة، فلا يبقى فشل إقلاع بارد سجين الجلسة.
     */
    private fun startCatalogAttempt(reason: String) {
        val running = catalogAttemptJob
        if (running?.isActive == true) {
            // المحاولة الجارية تُلغى فقط حين يطلب المستخدم محاولة فورية أو
            // تعود الشبكة بعد غيابها. أما «عودة التطبيق إلى المقدمة» فلا
            // تُلغي محاولة قائمة: أول ON_START يصل بعد الإقلاع مباشرة، وكان
            // يلغي محاولة warmUp ويعيد إرسال الطلب قبل أن تجهز الشبكة —
            // أي أنه هو نفسه سبب فشل DNS في أول ثانية
            // الإلغاء للمستخدم وحده (زر إعادة المحاولة) ولعودة الشبكة.
            // «revision» و«foreground» لا تُلغي محاولة حيّة: وصل رقم متغيّر
            // بينما الجلب جارٍ يعني أن الجلب نفسه سيحمل الجديد — إلغاؤه
            // وبدء آخر كان يصنع ثلاثة طلبات لفتحة واحدة
            if (reason == "retry" || reason == "network") {
                running.cancel()
            } else {
                Diagnostics.note("catalog", "attempt ($reason) skipped: one is already in flight")
                return
            }
        }
        // عدّاد «كم جولة جلب بدأت لهذه الفتحة»: يزيد عند كل بداية ولا
        // يُصفَّر هنا — تصفيره عند كل بداية كان يجعل الرأس يقول ١ بينما
        // السجل يعرض ثلاث بدايات، وهو رقم لا يُقرأ
        Diagnostics.catalogAttempts += 1
        Diagnostics.nextRetryAt = 0L
        _catalogFailed.value = false
        payloadAbsent = false
        // قفل المستمع يُنشأ هنا قبل الإطلاق، فلا يرى جامعٌ قديماً قفلاً منتهياً
        val gate = CompletableDeferred<Unit>()
        payloadAttempt = gate
        Diagnostics.note("catalog", "attempt started ($reason)")
        catalogAttemptJob = repositoryScope.launch { loadCatalogOnce(gate) }
    }

    /**
     * مراقبة الشبكة: عودتها محاولة جديدة فوراً. لا شيء يُطلب بلا شبكة،
     * ولا يُترك الفشل حتى يُعاد فتح التطبيق.
     */
    private fun registerConnectivity(context: android.content.Context) {
        if (connectivityCallback != null) return
        val manager = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return
        connectivityManager = manager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // فقط إن كانت المحاولة توقفت لغياب الشبكة: لا محاولة زائدة
                // عند الإقلاع حيث الشبكة موجودة أصلاً
                if (awaitingNetwork && catalogSnapshots == 0) {
                    startCatalogAttempt("network")
                }
            }
        }
        try {
            manager.registerDefaultNetworkCallback(callback)
            connectivityCallback = callback
        } catch (e: Exception) {
            Diagnostics.note("net", "callback not registered: ${e.message}")
        }
    }

    /** هل هناك شبكة الآن؟ عند الشك تُحاول: المنع الخاطئ أسوأ من محاولة تفشل. */
    private fun hasNetwork(): Boolean {
        val manager = connectivityManager ?: return true
        return try {
            val active = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(active) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            true
        }
    }

    /** الحالة المشتركة للكتالوج. أول قراءة تبدأ المستمع مرة واحدة فقط. */
    private val catalogFlow: Flow<DataWithMetadata<List<Content>>> by lazy {
        ensureCatalogListener()
        _catalog.filterNotNull()
    }

    /**
     * يُستدعى مرة واحدة من التطبيق.
     * مسار الفتح لا ينتظر الشبكة: قرار النافذة يُقرأ من التخزين المحلي،
     * والقراءة القرصية والمستمع يستخدمان نفس الاستعلام، ثم يأتي العدّاد
     * في الخلفية ويعدّل القرار إن تغيّر.
     */
    /**
     * سياق التطبيق، يُحفظ مرة واحدة في [warmUp]. تحتاجه الكتابات التي صارت
     * تمرّ بالبوابة لأنها ترسل معرّف الملف النشط من التفضيلات لا من الشاشة.
     */
    private var appContext: android.content.Context? = null

    /** الملف النشط: هوية الكتابة عند البوابة. فارغ يعني لا كتابة عن بُعد. */
    private fun activeProfileId(): String = try {
        appContext?.let { PreferencesManager.getInstance(it).activeProfileId() }.orEmpty()
    } catch (e: Exception) {
        ""
    }

    fun warmUp(context: android.content.Context) {
        appContext = context.applicationContext
        catalogPrefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        // نسخة الجهاز تُقرأ للطوارئ فقط: لا تُعرض قبل محاولة الشبكة
        Diagnostics.attach(context.applicationContext)
        Diagnostics.note("warmup", "start")
        refreshKidsOnly()
        catalogCache = HomeCatalogCache(context.applicationContext)
        // النسخة المقبولة من التشغيل السابق تُرسم أولاً، قبل أي محاولة شبكة:
        // قراءة الملف متزامنة ومحلية، فلا تقف خلف مهلة أول نتيجة (٣٠ ثانية).
        // وهي غير مرشَّحة، فالترشيح يجري عند الرسم كما يجري على رد الشبكة.
        val deviceCopy = catalogCache?.read()
        cachedCatalog = deviceCopy?.items
        if (deviceCopy != null && deviceCopy.items.isNotEmpty()) {
            // النسخة لا تُرسم لأنها موجودة، بل إذا أثبت الرقم أنها الحالية.
            // «ارسم القديم ثم صحّحه» هو بالضبط ما رآه: يفتح فيرى محتوى قبل
            // يومين ثم يتبدّل. السؤال واحد صغير، وهو يحكم قبل أي رسم
            repositoryScope.launch {
                val server = SupabaseRevision.read()
                val stored = deviceCopy.revision
                when {
                    server == null -> {
                        // لا نعرف: تُرسم النسخة، وتُعلَن غير متحقّقة، ويُعاد
                        // السؤال. لا تُقدَّم على أنها حالية أبداً
                        _catalogStale.value = true
                        paintDeviceCopy(deviceCopy, "unverified")
                        awaitRevisionThenDecide(stored)
                    }
                    stored != null && server == stored -> {
                        paintDeviceCopy(deviceCopy, "current")
                    }
                    else -> {
                        // قديمة: لا تُرسم. الشاشة على هيكلها حتى يصل الجديد
                        copyVerdict = CopyVerdict.KnownStale
                        Diagnostics.note(
                            "warmup",
                            "device copy withheld: stored revision ${stored ?: "none"} != server $server"
                        )
                    }
                }
            }
        }
        // الاشتراك الحي على الرقم نفسه. وصل رقم يخالف ما على الجهاز يعني أن
        // نسخة الجهاز قديمة، فيُجلب الجديد. لا يرسم شيئاً قديماً في الطريق
        repositoryScope.launch {
            try {
                SupabaseRevision.changes().collect { server ->
                    val known = catalogCache?.read()?.revision
                    if (known == null || known != server) {
                        copyVerdict = CopyVerdict.KnownStale
                        Diagnostics.note("revision", "live revision $server != device $known; refetching")
                        startCatalogAttempt("revision")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // لا اشتراك: يبقى فحص الرقم عند كل فتح هو الشبكة الآمنة
                Diagnostics.note("revision", "live revision subscription failed: ${e.message}")
            }
        }
        catalogWindowed = catalogPrefs?.getBoolean(KEY_WINDOWED, false) ?: false

        // مصدران لا ثالث: الحمولة، وإلا مستندات المحتوى. القرار يُتخذ في
        // loadCatalogOnce بعد محاولة قراءة الحمولة
        catalogMode = CatalogMode.UNKNOWN
        Diagnostics.catalogAttempts = 0
        registerConnectivity(context.applicationContext)
        // من هنا حتى نهاية المحاولة لا مستمع على المجموعة
        startCatalogAttempt("warmup")
    }

    /**
     * Fetches all content from the server and updates the local cache.
     * This is useful during the splash screen to warm up the cache for all carousels.
     */
    /**
     * يعيد ما هو متاح الآن بلا أي انتظار. المسار الذي يفتح حلقة في المشغل يمر من هنا،
     * فلا يجوز أن يتوقف على الشبكة. التحديث يصل عبر المستمع نفسه.
     */
    suspend fun fetchAllContentFromServer(): List<Content> {
        ensureCatalogListener()
        return _catalog.value?.data ?: emptyList()
    }

    fun getAllContentForSearch(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>> {
        return catalogFlow.map { wrapper ->
            if (isAdmin) wrapper
            else DataWithMetadata(
                wrapper.data.filter { it.shouldDisplay(false) && (!_kidsOnly.value || it.isKidsSafe()) },
                wrapper.isFromCache
            )
            // (البحث يعيد البناء عند كل استعلام، فلا يحتاج ربطاً بالراية)
        }.flowOn(Dispatchers.Default)
    }

    /**
     * تدفق بيانات حي يقوم بتحديث نفسه تلقائياً عند حلول موعد نشر أي عمل مجدول.
     */
    /**
     * مستمع واحد لوثيقة «pinned» يتقاسمه كل من يبني البطل. كان كل نداء
     * لـgetHeroContentFlow يفتح مستمعاً خاصاً به، فصارت خمسة على نفس الوثيقة.
     * WhileSubscribed: يبقى ما دام هناك من يقرأ، ويُغلق بعد خمس ثوانٍ بلا
     * قارئ — والتكلفة عند إعادة الربط وثيقة واحدة.
     */
    private val pinnedSettingsFlow: Flow<DataWithMetadata<PinnedDocument?>> by lazy {
        // سوبابيز وحدها، بنفس دورة تحديث الإعدادات: المستمع كان على
        // settings/pinned في Firestore، وهي مرآة قديمة تُظهر ترتيباً أوقفه البانل
        flow {
            var last: PinnedDocument? = null
            while (true) {
                val fresh = com.cinematixapp.app.data.remote.SupabaseSettings.pinned()
                if (fresh != null) last = fresh
                emit(DataWithMetadata(last, fresh == null))
                awaitResumeOrTimeout()
            }
        }
            .flowOn(Dispatchers.IO)
            .shareIn(repositoryScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    }

    private val liveActiveContentFlow: Flow<DataWithMetadata<List<Content>>> by lazy {
        // التدفق يعتمد على راية الأطفال لا على قيمة تُقرأ عند الانبعاث: تبديل
        // الملف كان يغيّر الراية ولا يعيد الرسم، فتبقى الشبكة على محتوى الملف
        // السابق حتى وصول تحديث لاحق
        combine(catalogFlow, _kidsOnly) { metadataWrapper, kids ->
            metadataWrapper to kids
        }.flatMapLatest { (metadataWrapper, kids) ->
            val rawList = metadataWrapper.data
            flow {
                while (true) {
                    val visible = rawList.filter {
                        it.shouldDisplay(false) && (!kids || it.isKidsSafe())
                    }
                    Diagnostics.visible = visible.size
                    ErrorReporter.noteData(
                        "catalog raw=${rawList.size} visible=${visible.size} cache=${metadataWrapper.isFromCache}"
                    )
                    emit(DataWithMetadata(visible, metadataWrapper.isFromCache))

                    val delayMillis = com.cinematixapp.app.utils.SchedulerHelper.getDelayUntilNextPublication(rawList)

                    if (delayMillis > 0) {
                        delay(delayMillis + 1000)
                    } else {
                        break
                    }
                }
            }
        }
    }

    fun getAllActiveContentFlow(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>> {
        // الترشيح والترتيب على ٦٢٩ عملاً لا يجوز أن يجري على الخيط الرئيسي:
        // flowOn ينقل upstream إلى Default ويترك الواجهة على حالها
        return if (isAdmin) {
            catalogFlow.map { DataWithMetadata(it.data, it.isFromCache) }.flowOn(Dispatchers.Default)
        } else {
            liveActiveContentFlow.flowOn(Dispatchers.Default)
        }
    }

    private val DEFAULT_SECTIONS_CACHE = mapOf(
        "home" to listOf(
            HomeSection(id = "latest_additions", title = "أحدث الإضافات", titleRes = R.string.sec_latest_additions, positionIndex = 1, contentType = "automatic", sourceType = "latest"),
            HomeSection(id = "ar_series", title = "مسلسلات عربية", titleRes = R.string.sec_arabic_series, positionIndex = 10, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات عربية")),
            HomeSection(id = "tr_series", title = "مسلسلات تركية", titleRes = R.string.sec_turkish_series, positionIndex = 11, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات تركية")),
            HomeSection(id = "fr_series", title = "مسلسلات أجنبية", titleRes = R.string.sec_foreign_series, positionIndex = 12, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات اجنبية")),
            HomeSection(id = "asian_series", title = "مسلسلات آسيوية", titleRes = R.string.sec_asian_series, positionIndex = 13, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات آسيوية")),
            HomeSection(id = "ar_movies", title = "أفلام عربية", titleRes = R.string.sec_arabic_movies, positionIndex = 14, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام عربية")),
            HomeSection(id = "tr_movies", title = "أفلام تركية", titleRes = R.string.sec_turkish_movies, positionIndex = 15, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام تركية")),
            HomeSection(id = "fr_movies", title = "أفلام أجنبية", titleRes = R.string.sec_foreign_movies, positionIndex = 16, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام أجنبية")),
            HomeSection(id = "in_movies", title = "أفلام هندية", titleRes = R.string.sec_indian_movies, positionIndex = 17, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام هندية")),
            HomeSection(id = "asian_movies", title = "أفلام آسيوية", titleRes = R.string.sec_asian_movies, positionIndex = 18, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام آسيوية")),
            HomeSection(id = "an_movies", title = "أفلام أنيميشن", titleRes = R.string.sec_animation_movies, positionIndex = 19, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام أنيميشن", "أفلام أطفال")),
            HomeSection(id = "tv_shows", title = "برامج تلفزيونية", titleRes = R.string.sec_tv_programs, positionIndex = 20, contentType = "automatic", filterType = "program", filterCategory = listOf("برامج تلفزيونية")),
            HomeSection(id = "plays", title = "مسرحيات", titleRes = R.string.sec_plays, positionIndex = 21, contentType = "automatic", filterType = "play", filterCategory = listOf("مسرحيات")),
            HomeSection(id = "concerts", title = "حفلات", titleRes = R.string.sec_concerts, positionIndex = 22, contentType = "automatic", filterType = "concert", filterCategory = listOf("حفلات")),
            HomeSection(id = "soon", title = "قريباً", titleRes = R.string.sec_coming_soon, positionIndex = 23, contentType = "automatic", filterCategory = listOf("قريباً"))
        ),
        "movies" to listOf(
            HomeSection(id = "recent_movies", title = "أحدث الأفلام", titleRes = R.string.sec_recent_movies, positionIndex = 1, contentType = "automatic", filterType = "movie"),
            HomeSection(id = "ar_movies", title = "أفلام عربية", titleRes = R.string.sec_arabic_movies, positionIndex = 10, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام عربية")),
            HomeSection(id = "tr_movies", title = "أفلام تركية", titleRes = R.string.sec_turkish_movies, positionIndex = 11, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام تركية")),
            HomeSection(id = "fr_movies", title = "أفلام أجنبية", titleRes = R.string.sec_foreign_movies, positionIndex = 12, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام أجنبية")),
            HomeSection(id = "in_movies", title = "أفلام هندية", titleRes = R.string.sec_indian_movies, positionIndex = 13, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام هندية")),
            HomeSection(id = "asian_movies", title = "أفلام آسيوية", titleRes = R.string.sec_asian_movies, positionIndex = 14, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام آسيوية")),
            HomeSection(id = "an_movies", title = "أفلام أنيميشن", titleRes = R.string.sec_animation_movies, positionIndex = 15, contentType = "automatic", filterType = "movie", filterCategory = listOf("أفلام أنيميشن"))
        ),
        "series" to listOf(
            HomeSection(id = "recent_series", title = "أحدث المسلسلات", titleRes = R.string.sec_recent_series, positionIndex = 1, contentType = "automatic", filterType = "series"),
            HomeSection(id = "ar_series", title = "مسلسلات عربية", titleRes = R.string.sec_arabic_series, positionIndex = 10, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات عربية")),
            HomeSection(id = "tr_series", title = "مسلسلات تركية", titleRes = R.string.sec_turkish_series, positionIndex = 11, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات تركية")),
            HomeSection(id = "fr_series", title = "مسلسلات أجنبية", titleRes = R.string.sec_foreign_series, positionIndex = 12, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات اجنبية")),
            HomeSection(id = "asian_series", title = "مسلسلات آسيوية", titleRes = R.string.sec_asian_series, positionIndex = 13, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات آسيوية")),
            HomeSection(id = "an_series", title = "مسلسلات أنيميشن", titleRes = R.string.sec_animation_series, positionIndex = 14, contentType = "automatic", filterType = "series", filterCategory = listOf("مسلسلات أنيميشن"))
        ),
        "ramadan" to listOf(
            HomeSection(id = "ramadan_latest", title = "أحدث الإضافات", titleRes = R.string.sec_latest_additions, positionIndex = 1, contentType = "automatic", filterCategory = listOf("رمضان")),
            HomeSection(id = "ramadan_series", title = "مسلسلات رمضان", titleRes = R.string.sec_ramadan_series, positionIndex = 2, contentType = "automatic", filterType = "series", filterCategory = listOf("رمضان")),
            HomeSection(id = "ramadan_programs", title = "برامج رمضان", titleRes = R.string.sec_ramadan_programs, positionIndex = 3, contentType = "automatic", filterType = "program", filterCategory = listOf("رمضان"))
        ),
        "kids" to listOf(
            HomeSection(id = "kids_latest", title = "أحدث الإضافات", titleRes = R.string.sec_latest_additions, positionIndex = 1, contentType = "automatic", itemLimit = 20, filterCategory = listOf("أطفال", "أنيميشن", "كرتون")),
            HomeSection(id = "kids_movies", title = "أفلام أنيميشن", titleRes = R.string.sec_animation_movies, positionIndex = 2, contentType = "automatic", filterType = "movie", filterCategory = listOf("أطفال", "أنيميشن", "كرتون")),
            HomeSection(id = "kids_series", title = "مسلسلات أنيميشن", titleRes = R.string.sec_animation_series, positionIndex = 3, contentType = "automatic", filterType = "series", filterCategory = listOf("أطفال", "أنيميشن", "كرتون"))
        ),
        "soon" to listOf(
            HomeSection(id = "soon_main", title = "قريباً", titleRes = R.string.sec_coming_soon, positionIndex = 1, contentType = "automatic", filterCategory = listOf("قريباً"))
        )
    )

    /**
     * صفوف البانل محفوظة على الجهاز، لكل صفحة.
     *
     * لا تُعرض بدل الشبكة: تُعرض حتى تصل الشبكة. ما يُحفظ هو ما قرأه الخادم
     * فعلاً (صفوف البانل وحدها)، والصفوف القياسية تُدمج فوقها كما تُدمج مع
     * رد الشبكة — فلا يظهر إطار أول بصفوف مختلفة عن الأخير.
     */
    private fun writePanelSections(pageKey: String, sections: List<HomeSection>, revision: Long?) {
        runCatching {
            val prefs = catalogPrefs ?: return
            val json = com.google.gson.Gson().toJson(sections)
            prefs.edit()
                .putString("panel_sections_$pageKey", json)
                .putLong("panel_sections_at_$pageKey", System.currentTimeMillis())
                // الرقم يُكتب مع الصفوف: العمر وحده لا يقول إن كانت حالية
                .putLong("panel_sections_rev_$pageKey", revision ?: -1L)
                .apply()
        }
    }

    private fun readPanelSections(pageKey: String, serverRevision: Long?): List<HomeSection>? = runCatching {
        val prefs = catalogPrefs ?: return null
        // الرقم يحكم قبل العمر: صفوف كُتبت عند رقم آخر قديمة ولو كُتبت قبل دقيقة.
        // ورقم لم يُقرأ (serverRevision null) لا يُسقط النسخة — لكنه لا يجعلها
        // «حالية» أيضاً؛ الشاشة تعرضها ثم تحلّ الجديدة مكانها عند وصول الرد
        val storedRevision = prefs.getLong("panel_sections_rev_$pageKey", -1L)
        if (serverRevision != null && storedRevision != serverRevision) return null
        val age = System.currentTimeMillis() - prefs.getLong("panel_sections_at_$pageKey", 0L)
        // أسبوع: أقدم من ذلك قد يحمل صفوفاً حُذفت من البانل، فلا يُعرض
        if (age > 7L * 24 * 60 * 60 * 1000) return null
        val raw = prefs.getString("panel_sections_$pageKey", null) ?: return null
        val type = object : com.google.gson.reflect.TypeToken<List<HomeSection>>() {}.type
        com.google.gson.Gson().fromJson<List<HomeSection>>(raw, type)
    }.getOrNull()

    // آخر أقسام قرأها المستمع وآخر صفوف رُسمت، لكل صفحة: مصدر الانبعاث الأول
    // عند العودة إلى الشاشة، فلا يبدأ التنقّل بقائمة فارغة
    private val lastSectionsByPage = java.util.concurrent.ConcurrentHashMap<String, List<HomeSection>>()
    private val lastResolvedByPage = java.util.concurrent.ConcurrentHashMap<String, List<ResolvedCarousel>>()

    fun getHomeSectionsFlow(pageLocation: String, isAdmin: Boolean = false): Flow<DataWithMetadata<List<ResolvedCarousel>>> {
        val pageKey = pageLocation.trim().lowercase()
        // الأقسام من سوبابيز، المصدر الذي يكتب فيه البانل، بنفس نمط الإعدادات:
        // آخر ما عُرف يُعرض فوراً، ثم قراءة جديدة كل [SETTINGS_REFRESH_MS] ما
        // دام أحد يستمع. كان مستمعاً على Firestore، أي على المرآة لا على المصدر
        val firestoreSectionsFlow: Flow<DataWithMetadata<List<HomeSection>>> = flow {
            var last: List<HomeSection> = lastSectionsByPage[pageKey].orEmpty()
            // صفوف البانل من القرص أولاً: قراءتها من الشبكة وحدها كانت تعني أن
            // الإطار الأول على اتصال بطيء لا يملك أي صف. الكتالوج كان محفوظاً
            // ولم تكن صفوفه، فينتظر المستخدم شريط التحميل بلا سبب
            if (last.isEmpty()) {
                // الرقم يُقرأ بمهلة قصيرة: صفوف القرص لا تُحبَس خلف قراءة
                // شبكة كاملة. لم يصل الرقم في الوقت → تُرسم غير متحقّقة؛
                // ووصل مخالفاً → لا تُرسم، والقراءة الجارية تملأ الشاشة
                val quickRevision = kotlinx.coroutines.withTimeoutOrNull(400L) {
                    SupabaseRevision.read(400L)
                }
                // الرقم لم يصل: الصفوف تُرسم، وتُعلَن غير متحقّقة بنفس علامة
                // الكتالوج — لا تُقدَّم على أنها حالية
                if (quickRevision == null) _sectionsStale.value = true
                readPanelSections(pageKey, quickRevision)?.let { cached ->
                    last = cached
                    lastSectionsByPage[pageKey] = cached
                }
            }
            emit(DataWithMetadata(last, true))
            while (true) {
                // سوبابيز وحدها. فشل قراءة واحدة كان يُحوّل الشاشة إلى نسخة
                // Firestore القديمة (وفيها صفوف مخفية مثل «المنصات»)، فصار
                // الفشل يُعاد مرتين قبل أن نكتفي بآخر ما عُرف — لا مصدر ثانٍ
                // الرقم قبل القراءة لا بعدها: وسم صفوف قديمة برقم أحدث يجعلها
                // تبدو حالية في التشغيل التالي
                val revisionBeforeRead = SupabaseRevision.read()
                var fresh = com.cinematixapp.app.data.remote.SupabaseSettings.homeSections(pageLocation)
                if (fresh == null) {
                    delay(400)
                    fresh = com.cinematixapp.app.data.remote.SupabaseSettings.homeSections(pageLocation)
                }
                // إجابة غير null هي الحكم ولو كانت فارغة: صفحة حُذفت صفوفها من
                // البانل يجب أن تُمحى من الذاكرة ومن القرص. كان الفارغ يُعامل
                // كفشل قراءة، فتبقى الصفوف المحذوفة تُعرض — ومنذ حفظها على
                // القرص، تبقى أسبوعاً. الصفوف القياسية تُدمج دائماً بعد هذا،
                // فصفحة بلا صفوف بانل ترسم صفوفها القياسية لا شاشة فارغة
                if (fresh != null) {
                    last = fresh
                    lastSectionsByPage[pageKey] = fresh
                    writePanelSections(pageKey, fresh, revisionBeforeRead)
                    // قراءة جديدة وصلت: ما على الشاشة لم يبق غير متحقّق
                    if (revisionBeforeRead != null) _sectionsStale.value = false
                    // تشخيص: أي الأقسام وصلت وبأي أسماء، مرة عند كل قراءة —
                    // كان الاسم يتغيّر بلا أثر يُقرأ، فنعرف من أين جاء
                    ErrorReporter.noteData(
                        "sections[$pageLocation] n=${fresh.size} source=supabase titles=" +
                            fresh.joinToString("|") { "${it.title}${if (it.isVisible) "" else "(hidden)"}" }
                    )
                    emit(DataWithMetadata(fresh, false))
                } else if (last.isEmpty()) {
                    // لا شيء معروف ولا شيء جديد: الفراغ يعني «لا أقسام من
                    // الخادم»، فيبني DEFAULT_SECTIONS_CACHE الصفوف من الكتالوج
                    Diagnostics.error("sections", "$pageLocation: empty from both sources")
                    emit(DataWithMetadata(emptyList<HomeSection>(), false))
                }
                awaitResumeOrTimeout()
            }
        }.flowOn(Dispatchers.IO)

        val allContentFlow = getAllActiveContentFlow(isAdmin)

        return combine(firestoreSectionsFlow, allContentFlow) { firestoreSectionsWrapper, allContentWrapper ->
            val allContent = allContentWrapper.data
            val firestoreSections = firestoreSectionsWrapper.data
            val isFromCache = firestoreSectionsWrapper.isFromCache || allContentWrapper.isFromCache

            // ما دامت هناك قراءة جارية، تُعرض آخر قائمة اكتمل بناؤها كما هي.
            // إعادة دمج صفوف البانل وحدها أثناء التحديث كانت ترسم مجموعة
            // وسيطة (المنصات، الأكثر مشاهدة، الآن في السينما) لثانيتين ثم
            // تصحّح نفسها — وهي اللقطة التي رآها. لا حالة وسيطة تُرسم
            val previousFinal = lastResolvedByPage[pageKey].orEmpty()
            if (firestoreSectionsWrapper.isFromCache && previousFinal.isNotEmpty()) {
                return@combine DataWithMetadata(previousFinal, true)
            }

            // كتالوج فارغ في منتصف تحديث ليس «لا صفوف»: إعلانه يُفرغ الشاشة
            // ثم يعيد بناءها بقائمة أخرى، وهو الوميض. ما على الشاشة يبقى
            if (allContent.isEmpty()) {
                return@combine DataWithMetadata(lastResolvedByPage[pageKey].orEmpty(), isFromCache)
            }
            // الصفوف القياسية جزء من الشاشة بالتصميم، لا احتياطاً: تُدمج دائماً
            // وصفوف البانل تُضاف فوقها بموضعها. حجبُها حتى يجيب الخادم أسقط
            // «أحدث الإضافات» ومسلسلات عربية وتركية وأجنبية كلها، فلم يبق
            // إلا صفّ البانل وحده
            val resolved = assemblePageSections(pageKey, firestoreSections, allContent, isAdmin)
            // لا تُفرغ الشاشة أبداً أثناء تحديث: كتالوج لم يصل بعد أو أقسام لم
            // تُقرأ تُبقي آخر ما رُسم معروضاً، والجديد يحلّ مكانه عند وصوله
            val shown = if (resolved.isEmpty()) lastResolvedByPage[pageKey].orEmpty() else resolved
            if (shown.isNotEmpty()) lastResolvedByPage[pageKey] = shown
            DataWithMetadata(shown, isFromCache)
        }.distinctUntilChanged()
    }

    /**
     * مطابقة اللوحة نفسها: id، ثم slug، ثم tmdbId.
     * extractIdString في اللوحة يطابق الثلاثة، فلو خالفناها لاختفى صف يدوي بصمت.
     */
    private fun findContent(list: List<Content>, key: String): Content? {
        if (key.isBlank()) return null
        return list.firstOrNull { it.safeId == key }
            ?: list.firstOrNull { it.slug.isNotBlank() && it.slug == key }
            ?: list.firstOrNull { it.tmdbId?.toString()?.takeIf { v -> v.isNotBlank() } == key }
    }

    /**
     * قاعدة ج: معرّف معروف بلا كارت يُجلب مستنده وحده بدل إسقاط الصف.
     * محدود بعشرين معرّفاً في كل تمريرة، وفقط للمعرّفات الغائبة فعلاً.
     */
    private suspend fun fetchMissingContent(
        keys: List<String>,
        list: List<Content>,
        isAdmin: Boolean
    ): Map<String, Content> {
        val missing = keys.filter { key ->
            key.isNotBlank() &&
                findContent(list, key) == null &&
                !missingFetchFailed.contains(key)
        }.distinct()
        if (missing.isEmpty()) return emptyMap()

        // دفعات: عشرة معرّفات في استعلام واحد بدل ثلاثة قراءات لكل معرّف.
        // والناجح يخرج من قائمة الغائب، فالدورة التالية تأخذ الدفعة التالية
        // بدل أن تعيد نفس العشرين إلى الأبد
        val out = mutableMapOf<String, Content>()
        // لا نعتبر المعرّف «غير موجود» إلا بعد أن تكتمل كل محاولة له. دفعة
        // رمَت استثناءً (بلا شبكة مثلاً) ليست نتيجة، بل محاولة تُعاد
        val doneById = mutableSetOf<String>()
        for (batch in missing.chunked(10)) {
            try {
                val snap = firestore.collection("content")
                    .whereIn(FieldPath.documentId(), batch)
                    .get().await()
                doneById.addAll(batch)
                snap.documents.forEach { doc ->
                    val content = try {
                        doc.toObject(Content::class.java)?.apply { id = doc.id }
                    } catch (e: Exception) {
                        null
                    }
                    if (content != null) {
                        batch.firstOrNull { it == content.safeId }?.let { out[it] = content }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("ContentRepository", "Missing batch by id failed: ${e.message}")
            }
        }

        val doneBySlug = mutableSetOf<String>()
        val doneByTmdb = mutableSetOf<String>()
        for (field in listOf("slug", "tmdbId")) {
            val done = if (field == "slug") doneBySlug else doneByTmdb
            val pending = missing.filter { it !in out.keys && it in doneById }
            for (batch in pending.chunked(10)) {
                try {
                    val snap = firestore.collection("content")
                        .whereIn(field, batch)
                        .get().await()
                    done.addAll(batch)
                    snap.documents.forEach { doc ->
                        val content = try {
                            doc.toObject(Content::class.java)?.apply { id = doc.id }
                        } catch (e: Exception) {
                            null
                        } ?: return@forEach
                        val matched = batch.firstOrNull { key ->
                            if (field == "slug") content.slug == key
                            else content.tmdbId?.toString() == key
                        }
                        if (matched != null) out[matched] = content
                    }
                } catch (e: Exception) {
                    android.util.Log.w("ContentRepository", "Missing batch by $field failed: ${e.message}")
                }
            }
        }

        // «غير موجود» تُحفظ للجلسة فقط إذا اكتملت المحاولات الثلاث ووجدت لا شيء؛
        // فانقطاع الشبكة لا يُفرغ الصفوف اليدوية حتى نهاية العملية
        missing.filter {
            it !in out.keys && it in doneById && it in doneBySlug && it in doneByTmdb
        }.forEach { missingFetchFailed.add(it) }
        return out
    }

    fun resolveCarouselsLocally(
        pageKey: String,
        sections: List<HomeSection>,
        allContent: List<Content>,
        extras: Map<String, Content>
    ): List<ResolvedCarousel> {
        val resolvedSections = sections.mapNotNull { section ->
            val resolvedItems = if (section.contentType == "manual") {
                section.selectedContentIds.mapNotNull { key ->
                    findContent(allContent, key) ?: extras[key]
                }
            } else {
                var filtered = allContent

                val isForeignSeriesSection = section.id == "fr_series" || 
                    (section.filterType.equals("series", ignoreCase = true) && (
                        section.filterCategory.any { SearchUtils.normalize(it).contains("اجنب") } ||
                        SearchUtils.normalize(section.title).contains("اجنب")
                    ))

                if (isForeignSeriesSection) {
                    filtered = filtered.filter { item ->
                        item.type.equals("series", ignoreCase = true) &&
                        item.categories.any { cat -> 
                            val normCat = SearchUtils.normalize(cat)
                            normCat == "مسلسلات اجنبيه" || normCat.contains("مسلسلات اجنبيه") || normCat.contains("اجنب")
                        } &&
                        item.categories.none { cat ->
                            val normCat = SearchUtils.normalize(cat)
                            normCat.contains("عرب") || normCat.contains("مصر") || normCat.contains("خليج") || normCat.contains("شام")
                        }
                    }
                } else {
                    if (!section.filterType.isNullOrEmpty()) filtered = filtered.filter { it.type.equals(section.filterType, true) }
                    if (section.filterCategory.isNotEmpty()) {
                        val normTargets = section.filterCategory.map { SearchUtils.normalize(it) }
                        filtered = filtered.filter { item -> 
                            item.categories.any { cat -> 
                                val normCat = SearchUtils.normalize(cat)
                                normTargets.any { target -> normCat.contains(target) || target.contains(normCat) }
                            } || section.filterCategory.any { targetCat -> matchesCategoryFilter(item, targetCat) }
                        }
                    }
                }

                // «قريباً» يعتمد على الكارت: موسم قادم أو حلقة مجدولة، بدل السير
                // على المواسم والحلقات. بلا كروت (المسار القديم) لا يتغير شيء
                val isSoonSection = section.id.contains("soon", ignoreCase = true) ||
                    section.filterCategory.any { SearchUtils.normalize(it).contains("قريب") }
                if (isSoonSection) {
                    val now = System.currentTimeMillis()
                    // «قريباً» يعني لا شيء يُشاهد بعد. كان الشرط «موسم قادم أو
                    // حلقة قادمة»، فدخل العمل الذي يُعرض الآن وله حلقة الأسبوع
                    // القادم — وهو ما رآه في «حب أسود»: عمل بحلقات على صفحة
                    // قريباً. الشرط الآن: لا حلقة منشورة، ثم سبب للانتظار
                    // الحلقات من الكارت إن حملها، وإلا من المواسم نفسها: كارت
                    // «حب أسود» لا يحمل maxEpisodeNumber وحلقاته في المواسم
                    fun releasedEpisodes(item: Content): Int {
                        val fromCard = (item.firestoreMaxEpisodeNumber as? Number)?.toInt()
                            ?: item.firestoreMaxEpisodeNumber?.toString()?.toIntOrNull()
                            ?: 0
                        val fromSeasons = runCatching {
                            item.seasons.sumOf { season -> season.episodes.size }
                        }.getOrDefault(0)
                        return maxOf(fromCard, fromSeasons)
                    }
                    // «يُعرض الآن» ليس «قريباً»: حالة المسلسل المستمر كانت
                    // تدخله الصفحة لأن حلقة الأسبوع القادم موعدها في المستقبل
                    fun isPlaying(item: Content): Boolean {
                        val status = item.cardStatus.lowercase()
                        return status.contains("ongoing") || status.contains("مستمر") ||
                            status.contains("يعرض")
                    }
                    val upcoming = allContent.filter { item ->
                        !isPlaying(item) && releasedEpisodes(item) <= 0 && (
                            item.isUpcoming || item.cardHasUpcomingSeason
                            )
                    }
                    filtered = (filtered.filter { releasedEpisodes(it) <= 0 && !isPlaying(it) } + upcoming)
                        .distinctBy { it.safeId }
                }

                if (pageKey == "kids") filtered = filtered.filter { it.visibility == "kids" || it.categories.any { cat -> SearchUtils.normalize(cat).let { n -> n.contains("اطفال") || n.contains("انيميشن") || n.contains("كرتون") } } }
                else if (pageKey == "ramadan") filtered = filtered.filter { it.categories.any { cat -> SearchUtils.normalize(cat).contains("رمضان") } }

                val sorted = when (section.sourceType?.lowercase()) {
                    "most_viewed" -> filtered.sortedByDescending { it.safeViews }
                    "top_rated" -> filtered.sortedByDescending { it.safeRating.toDoubleOrNull() ?: 0.0 }
                    else -> filtered.sortedByDescending { it.effectiveUpdateDate }
                }
                sorted.take(if (section.itemLimit > 0) section.itemLimit else 12)
            }
            if (resolvedItems.isEmpty()) return@mapNotNull null
            
            // Apply latest season data to all items in the carousel
            val finalItems = resolvedItems.map { it.applyLatestSeasonData() }

            ResolvedCarousel(
                id = section.id.ifEmpty { "default_${section.title}" },
                title = section.title,
                titleRes = section.titleRes,
                items = finalItems,
                displayType = section.displayType,
                isNew = section.isNew,
                showRanking = section.displayType.contains("ranking") || section.showRanking,
                positionIndex = section.positionIndex,
                filterType = section.filterType,
                filterCategory = section.filterCategory.joinToString(",").takeIf { it.isNotEmpty() },
                sourceType = section.sourceType,
                showEpisodeBadge = section.filterType == "series" || section.id.contains("series") || resolvedItems.any { it.isEpisodic },
                isKids = pageKey == "kids",
                isRamadan = pageKey == "ramadan",
                contentType = section.contentType,
                selectedContentIds = section.selectedContentIds
            )
        }

        // صفحة الأطفال: العمل يظهر في قسم واحد فقط، فلا تُعرض نفس الملصقات
        // مرتين كما في لقطة المستخدم. الأولوية للصف الأول لا للمسلسلات: كان
        // «أحدث الإضافات» يُفرَّغ من كل مسلسل لصالح «مسلسلات أنيميشن»، فيصل
        // تاب المسلسلات بلا صف أحدث إضافات أصلاً — وهو عين ما شكا منه.
        // الترتيب هو المطلوب: أحدث الإضافات، ثم أفلام أنيميشن، ثم مسلسلات.
        if (pageKey != "kids") return resolvedSections
        val seen = HashSet<String>()
        return resolvedSections.mapNotNull { carousel ->
            val items = carousel.items.filter { seen.add(it.safeId) }
            if (items.isEmpty()) null else carousel.copy(items = items)
        }
    }

    fun getContentByCategoryFlow(type: String? = null, categories: List<String>? = null, altType: String? = null, altCategory: String? = null, limit: Int = 10, kidsMode: Boolean = false, sortBy: String? = null, isAdmin: Boolean = false): Flow<List<Content>> = getAllActiveContentFlow(isAdmin).map { metadataWrapper ->
        val all = metadataWrapper.data
        val normCategories = categories?.map { SearchUtils.normalize(it) }
        val normAltCategory = altCategory?.let { SearchUtils.normalize(it) }
        val isForeignQuery = normCategories?.any { it.contains("اجنب") } == true || normAltCategory?.contains("اجنب") == true
        
        all.filter { item ->
            val mT = type == null || type == "all" || item.type == type
            val mC = normCategories == null || item.categories.any { cat -> 
                val normCat = SearchUtils.normalize(cat)
                normCategories.any { normCat == it || normCat.contains(it) }
            }
            val mA = (altType == null || item.type == altType) && (normAltCategory == null || item.categories.any { SearchUtils.normalize(it) == normAltCategory })
            val matches = (mT && mC) || mA
            if (!matches) return@filter false

            if (isForeignQuery && item.categories.any { cat ->
                val normCat = SearchUtils.normalize(cat)
                normCat.contains("عرب") || normCat.contains("مصر") || normCat.contains("خليج") || normCat.contains("شام")
            }) {
                return@filter false
            }

            true
        }.let { f ->
            if (sortBy == "rating") f.sortedByDescending { it.safeRating.toDoubleOrNull() ?: 0.0 }
            else f.sortedByDescending { it.effectiveUpdateDate }
        }.take(limit).map { it.applyLatestSeasonData() }
    }

    private fun matchesCategoryFilter(item: Content, targetCategory: String): Boolean {
        val normTarget = SearchUtils.normalize(targetCategory)
        if (normTarget.isEmpty()) return true

        fun matchesField(fields: List<String>, vararg terms: String): Boolean {
            val normFields = fields.map { SearchUtils.normalize(it) }
            return terms.any { term ->
                val nTerm = SearchUtils.normalize(term)
                normFields.any { f -> f.contains(nTerm) }
            }
        }

        fun matchesString(str: String?, vararg terms: String): Boolean {
            if (str.isNullOrBlank()) return false
            val nStr = SearchUtils.normalize(str)
            return terms.any { term -> nStr.contains(SearchUtils.normalize(term)) }
        }

        val allCategoriesAndGenres = item.categories + item.genres

        return when {
            // تركي مدبلج
            normTarget.contains("مدبلج") -> {
                matchesField(allCategoriesAndGenres, "مدبلج", "تركي مدبلج") ||
                matchesString(item.title, "مدبلج")
            }
            // تركي
            normTarget == "تركي" || normTarget == "تركيه" || normTarget.contains("ترك") -> {
                matchesField(allCategoriesAndGenres, "تركي", "تركيه", "تركيا", "turk") ||
                matchesString(item.country, "تركيا", "turkey")
            }
            // أجنبي
            normTarget == "اجنبي" || normTarget == "اجنبيه" || normTarget.contains("اجنب") || normTarget == "غربي" -> {
                val hasCat = allCategoriesAndGenres.any { cat ->
                    val normCat = SearchUtils.normalize(cat)
                    normCat.contains("اجنب") || normCat == "غربي" || normCat.contains("western") || normCat.contains("foreign")
                }
                val hasArabicCat = item.categories.any { cat ->
                    val normCat = SearchUtils.normalize(cat)
                    normCat.contains("عرب") || normCat.contains("مصر") || normCat.contains("خليج") || normCat.contains("شام")
                }
                (hasCat && !hasArabicCat) || (!item.country.isNullOrBlank() && !matchesString(item.country, "مصر", "سوريا", "لبنان", "الكويت", "السعودية", "الامارات", "تونس", "المغرب", "العراق", "الاردن", "تركيا", "الهند", "كوريا"))
            }
            // بوليوود / هندي
            normTarget.contains("بوليود") || normTarget.contains("بوليوود") || normTarget == "هندي" || normTarget == "هنديه" || normTarget.contains("هند") -> {
                matchesField(allCategoriesAndGenres, "هندي", "هنديه", "بوليوود", "بوليود", "bollywood", "india") ||
                matchesString(item.country, "الهند", "هند", "india")
            }
            // كوري
            normTarget == "كوري" || normTarget == "كوريه" || normTarget.contains("كور") -> {
                matchesField(allCategoriesAndGenres, "كوري", "كوريه", "korea", "k-drama", "kdrama") ||
                matchesString(item.country, "كوريا", "korea")
            }
            // مصري
            normTarget == "مصري" || normTarget == "مصريه" || normTarget.contains("مصر") -> {
                matchesField(allCategoriesAndGenres, "مصري", "مصريه", "مصر", "egypt") ||
                matchesString(item.country, "مصر", "egypt")
            }
            // عربي
            normTarget == "عربي" || normTarget == "عربيه" || normTarget.contains("عرب") -> {
                matchesField(allCategoriesAndGenres, "عربي", "عربيه", "مصري", "مصريه", "سوري", "سوريه", "خليجي", "خليجيه", "لبناني", "مغربي") ||
                matchesString(item.country, "مصر", "سوريا", "لبنان", "الكويت", "السعودية", "الامارات", "تونس", "المغرب", "العراق", "الاردن")
            }
            // أكشن
            normTarget.contains("اكشن") || normTarget.contains("اثاره") -> {
                matchesField(allCategoriesAndGenres, "اكشن", "اثاره", "action", "thriller") || matchesString(item.title, "اكشن", "action")
            }
            // جريمة
            normTarget.contains("جريمه") || normTarget.contains("جرم") -> {
                matchesField(allCategoriesAndGenres, "جريمه", "جرم", "crime") || matchesString(item.title, "جريمه", "crime")
            }
            // دراما
            normTarget.contains("دراما") -> {
                matchesField(allCategoriesAndGenres, "دراما", "drama")
            }
            // كوميديا
            normTarget.contains("كوميدي") || normTarget.contains("كوميديا") -> {
                matchesField(allCategoriesAndGenres, "كوميديا", "كوميدي", "comedy")
            }
            // رومانسي
            normTarget.contains("رومانس") -> {
                matchesField(allCategoriesAndGenres, "رومانسي", "رومانسيه", "romance")
            }
            // عائلي
            normTarget.contains("عائل") -> {
                matchesField(allCategoriesAndGenres, "عائلي", "عائليه", "family")
            }
            // خيال علمي
            normTarget.contains("خيال") || normTarget.contains("فانتازيا") -> {
                matchesField(allCategoriesAndGenres, "خيال علمي", "فانتازيا", "sci-fi", "fantasy")
            }
            // رعب
            normTarget.contains("رعب") -> {
                matchesField(allCategoriesAndGenres, "رعب", "horror")
            }
            // مسرح
            normTarget.contains("مسرح") -> {
                matchesField(allCategoriesAndGenres, "مسرح", "مسرحيه", "مسرحيات")
            }
            // Default
            else -> {
                matchesField(allCategoriesAndGenres, normTarget) ||
                allCategoriesAndGenres.any { cat ->
                    val nCat = SearchUtils.normalize(cat)
                    nCat.contains(normTarget) || normTarget.contains(nCat)
                }
            }
        }
    }

    fun getFilteredContentFlow(
        type: String? = null,
        category: String? = null,
        searchQuery: String? = null,
        kidsMode: Boolean = false,
        ramadanMode: Boolean = false,
        isAdmin: Boolean = false,
        sourceType: String? = null,
        contentType: String? = "automatic",
        selectedContentIds: List<String>? = null
    ): Flow<List<Content>> {
        val cleanCat = category?.trim()?.replace("+", " ")
        val catList = if (!cleanCat.isNullOrEmpty() && cleanCat != "none") cleanCat.split(",").map { it.trim() }.filter { it.isNotEmpty() } else null
        
        val isManual = contentType == "manual" || !selectedContentIds.isNullOrEmpty()
        val sourceFlow = if (!searchQuery.isNullOrBlank() || (catList != null && catList.isNotEmpty()) || isManual) {
            getAllContentForSearch(isAdmin)
        } else {
            getAllActiveContentFlow(isAdmin)
        }

        return sourceFlow.map { metadataWrapper ->
            val all = metadataWrapper.data

            if (isManual && !selectedContentIds.isNullOrEmpty()) {
                // نفس مطابقة اللوحة (id/slug/tmdbId) ونفس قاعدة ج للمعرّف بلا كارت
                val extras = fetchMissingContent(selectedContentIds, all, isAdmin)
                var manualItems = selectedContentIds.mapNotNull { key ->
                    findContent(all, key) ?: extras[key]
                }

                if (!searchQuery.isNullOrBlank()) {
                    val nQ = SearchUtils.normalize(searchQuery)
                    manualItems = manualItems.filter { item ->
                        SearchUtils.normalize(item.title).contains(nQ) ||
                        SearchUtils.normalize(item.originalTitle).contains(nQ) ||
                        item.alternativeTitles.any { SearchUtils.normalize(it).contains(nQ) } ||
                        item.categories.any { SearchUtils.normalize(it).contains(nQ) } ||
                        item.genres.any { SearchUtils.normalize(it).contains(nQ) } ||
                        item.cast.any { SearchUtils.normalize(it).contains(nQ) }
                    }
                }
                return@map manualItems.map { it.applyLatestSeasonData() }
            }

            // التطبيع كان يُحسب داخل حلقة كل عنصر: مع ٦٣٤ كارتاً هذا آلاف
            // الكائنات النصية في التمريرة الواحدة، وكانت التمريرة تقع على
            // الخيط الرئيسي فتتجمّد الصفحة عند كل صفحة جديدة أثناء التمرير
            val isForeignSeriesSection = (type == "series" || type == null || type == "all") &&
                (catList?.any { SearchUtils.normalize(it).contains("مسلسلات") && SearchUtils.normalize(it).contains("اجنب") } == true)
            val normTargets = catList?.map { SearchUtils.normalize(it) }.orEmpty()
            val normalizedQuery = searchQuery?.takeIf { it.isNotBlank() }?.let { SearchUtils.normalize(it) }

            val filtered = all.filter { item ->
                if (isForeignSeriesSection) {
                    val isForeign = item.type.equals("series", ignoreCase = true) &&
                        item.categories.any { cat -> 
                            val normCat = SearchUtils.normalize(cat)
                            normCat == "مسلسلات اجنبيه" || normCat.contains("مسلسلات اجنبيه") || normCat.contains("اجنب")
                        } &&
                        item.categories.none { cat ->
                            val normCat = SearchUtils.normalize(cat)
                            normCat.contains("عرب") || normCat.contains("مصر") || normCat.contains("خليج") || normCat.contains("شام")
                        }
                    if (!isForeign) return@filter false
                } else {
                    if (!type.isNullOrEmpty() && type != "all" && !item.type.equals(type, ignoreCase = true)) return@filter false
                    
                    if (catList != null && catList.isNotEmpty()) {
                        val matchesAnyCat = catList.any { targetCat -> matchesCategoryFilter(item, targetCat) } ||
                            item.categories.any { cat ->
                                val normCat = SearchUtils.normalize(cat)
                                normTargets.any { target -> normCat.contains(target) || target.contains(normCat) }
                            }
                        if (!matchesAnyCat) return@filter false
                    }
                }

                if (kidsMode && item.visibility != "kids" && !item.categories.any { cat -> SearchUtils.normalize(cat).let { n -> n.contains("اطفال") || n.contains("انيميشن") || n.contains("كرتون") } }) return@filter false
                if (ramadanMode && !item.categories.any { SearchUtils.normalize(it).contains("رمضان") }) return@filter false
                
                if (normalizedQuery != null) {
                    val nQ = normalizedQuery
                    val titleMatch = SearchUtils.normalize(item.title).contains(nQ)
                    val originalTitleMatch = SearchUtils.normalize(item.originalTitle).contains(nQ)
                    val altTitlesMatch = item.alternativeTitles.any { SearchUtils.normalize(it).contains(nQ) }
                    val categoriesMatch = item.categories.any { SearchUtils.normalize(it).contains(nQ) }
                    val genresMatch = item.genres.any { SearchUtils.normalize(it).contains(nQ) }
                    val castMatch = item.cast.any { SearchUtils.normalize(it).contains(nQ) }
                    
                    if (!(titleMatch || originalTitleMatch || altTitlesMatch || categoriesMatch || genresMatch || castMatch)) return@filter false
                }
                true
            }

            val sorted = when (sourceType?.lowercase()) {
                "most_viewed" -> filtered.sortedByDescending { it.safeViews }
                "top_rated" -> filtered.sortedByDescending { it.safeRating.toDoubleOrNull() ?: 0.0 }
                else -> filtered.sortedByDescending { it.effectiveUpdateDate }
            }
            
            sorted.map { it.applyLatestSeasonData() }
        }
            // الترشيح والفرز والنسخ لكل كارت كانت على الخيط الذي يجمع
            // (الرئيسي في ViewAllViewModel)، فتتجمّد الشبكة عند كل صفحة
            .flowOn(Dispatchers.Default)
    }

    /**
     * تركيب صفحة كاملة: صفوف البانل المرئية + الصفوف القياسية المدمجة، مرتّبة
     * بموضعها، ثم محلولة إلى عناصر.
     *
     * مسار الريفريش كان يستدعي resolveCarouselsLocally بصفوف البانل وحدها،
     * فينشر بعد السحب مجموعةً ناقصة — بلا «أحدث الإضافات» ومعها صفوف مخفية —
     * ثم تصحّح نفسها بعد لحظة. الآن مسار واحد للتركيب، والصفحة تُنشر مكتملة
     */
    suspend fun assemblePageSections(
        pageLocation: String,
        dynamicSections: List<HomeSection>,
        allContent: List<Content>,
        isAdmin: Boolean = false
    ): List<ResolvedCarousel> {
        val pageKey = pageLocation.trim().lowercase()
        val visibleDynamic = dynamicSections.filter { it.isVisible }
        val dynamicTitlesNormalized = visibleDynamic.map { SearchUtils.normalize(it.title) }

        val merged = mutableListOf<HomeSection>()
        merged.addAll(visibleDynamic)
        (DEFAULT_SECTIONS_CACHE[pageKey] ?: emptyList()).forEach { d ->
            if (!dynamicTitlesNormalized.contains(SearchUtils.normalize(d.title))) merged.add(d)
        }
        // صف «شرائح» (slides) لا يمرّ من هنا. الكارت لا يحمل الشرائح، وتمريره
        // إلى الفرع التلقائي بلا فلتر ولا تصنيف كان يعني صفاً يجرف أحدث ١٢
        // عملاً من «أحدث الإضافات». يُرفض صراحةً ويُسجَّل في التشخيص، لا يسقط صامتاً
        val slidesRows = merged.count {
            it.contentType.equals("slides", true) || it.displayType.equals("image_slides", true)
        }
        if (slidesRows > 0) {
            ErrorReporter.noteData("sections[$pageLocation] refused slides rows: $slidesRows")
            merged.removeAll {
                it.contentType.equals("slides", true) || it.displayType.equals("image_slides", true)
            }
        }

        val ordered = merged.sortedBy { it.positionIndex }
        val manualKeys = ordered.filter { it.contentType == "manual" }
            .flatMap { it.selectedContentIds }
        var extrasTimedOut = false
        val extras = withTimeoutOrNull(FETCH_EXTRAS_TIMEOUT_MS) {
            fetchMissingContent(manualKeys, allContent, isAdmin)
        } ?: run {
            extrasTimedOut = true
            emptyMap()
        }
        val resolvedNow = resolveCarouselsLocally(pageKey, ordered, allContent, extras)
            .associateBy { it.id }
        val previous = lastResolvedByPage[pageKey].orEmpty().associateBy { it.id }

        // مجموعة الصفوف وترتيبها يُحسمان من قائمة الأقسام وحدها، لا من
        // العناصر: كل قسم في مكانه من أول انبعاث، وما لم تُحلّ عناصره بعد
        // يأخذ مكانه فارغاً ولا يُسقط. كان الصف الفارغ يُحذف، فيتغيّر الترتيب
        // حين تصل عناصره — وهو ما رآه: صف يتقدّم لأن ما فوقه لم يُحلّ بعد.
        // والصف اليدوي الذي انتهت مهلته (٧٠٠ مللي) يبقى بنسخته السابقة
        val resolved = ordered.map { section ->
            val key = section.id.ifEmpty { "default_${section.title}" }
            val row = resolvedNow[key]
            when {
                row != null && row.items.isNotEmpty() -> row
                extrasTimedOut && previous[key]?.items?.isNotEmpty() == true -> previous.getValue(key)
                row != null -> row
                else -> emptyRowOf(section, pageKey)
            }
        }
        // صفحة بلا صف واحد يُرسم (صف شرائح مرفوض مثلاً) تبقى فارغة: تُسجَّل
        // حتى لا تكون صفحة بيضاء بلا تفسير
        if (resolved.none { it.items.isNotEmpty() }) {
            ErrorReporter.noteData("sections[$pageLocation] no rows to draw (sections=${ordered.size})")
        }
        if (resolved.isNotEmpty()) lastResolvedByPage[pageKey] = resolved
        return resolved
    }

    /** صفٌّ في مكانه بلا عناصر: يحفظ ترتيب الصفحة حتى تُحلّ عناصره */
    private fun emptyRowOf(section: HomeSection, pageKey: String): ResolvedCarousel = ResolvedCarousel(
        id = section.id.ifEmpty { "default_${section.title}" },
        title = section.title,
        titleRes = section.titleRes,
        items = emptyList(),
        displayType = section.displayType,
        isNew = section.isNew,
        showRanking = section.displayType.contains("ranking") || section.showRanking,
        positionIndex = section.positionIndex,
        filterType = section.filterType,
        filterCategory = section.filterCategory.joinToString(",").takeIf { it.isNotEmpty() },
        sourceType = section.sourceType,
        showEpisodeBadge = section.filterType == "series" || section.id.contains("series"),
        isKids = pageKey == "kids",
        isRamadan = pageKey == "ramadan",
        contentType = section.contentType,
        selectedContentIds = section.selectedContentIds
    )

    fun getContentByIdFlow(id: String, isAdmin: Boolean = false): Flow<Content?> = callbackFlow {
        if (id.isEmpty()) { trySend(null); close(); return@callbackFlow }
        // قراءة واحدة لا مستمع
        launch {
            val content = try {
                val snapshot = firestore.collection("content").document(id).get().await()
                snapshot.toObject(Content::class.java)?.apply { this.id = snapshot.id }
            } catch (e: Exception) {
                Diagnostics.note("map", "$id: ${e.javaClass.simpleName}: ${e.message}")
                null
            }
            if (content != null && content.shouldDisplay(isAdmin) &&
                (!_kidsOnly.value || content.isKidsSafe())
            ) trySend(content) else trySend(null)
            close()
        }
        awaitClose { }
    }

    /**
     * هيرو الصفحة. [requireEpisodic] يقصر الهيرو على نوع التاب: تاب الأفلام
     * لا يعرض هيرو مسلسل، وتاب المسلسلات لا يعرض هيرو فيلم. يُمرَّر في ملف
     * الطفل وحده اليوم؛ تمريره لبقية الملفات يغيّر سلوكها فلم يُفعل.
     */
    fun getHeroContentFlow(
        pageKey: String,
        isAdmin: Boolean = false,
        requireEpisodic: Boolean? = null
    ): Flow<DataWithMetadata<List<Content>>> {
        // قياس لا نظرية: من أصدر من الطرفين وبأي حجم، ومن صمت
        val pinnedFlow = pinnedSettingsFlow.onEach { w ->
            ErrorReporter.noteData(
                "hero[$pageKey] pinned doc=${if (w.data != null) "yes" else "null"} cache=${w.isFromCache}"
            )
        }
        val allContentFlow = getAllActiveContentFlow(isAdmin).onEach { w ->
            ErrorReporter.noteData("hero[$pageKey] all n=${w.data.size} cache=${w.isFromCache}")
        }

        return combine(pinnedFlow, allContentFlow) { pinnedWrapper, allContentWrapper ->
            ErrorReporter.noteData("hero[$pageKey] COMBINE fired")
            val pinnedDoc = pinnedWrapper.data
            val pinnedItems = pinnedDoc?.getItemsForPage(pageKey) ?: emptyList()
            val allContent = allContentWrapper.data
            val isFromCache = pinnedWrapper.isFromCache || allContentWrapper.isFromCache

            if (pinnedItems.isEmpty()) {
                // الأحدث لا الأقدم: take(5) بلا ترتيب يعطي أقل معرّفات لا أحدث الأعمال
                val fallback = allContent
                    .filter { requireEpisodic == null || it.isEpisodic == requireEpisodic }
                    .sortedByDescending { it.effectiveUpdateDate }
                    .take(5)
                    .map { it.applyLatestSeasonData() }
                ErrorReporter.noteData(
                    "hero[$pageKey] FALLBACK from=${allContent.size} took=${fallback.size}"
                )
                return@combine DataWithMetadata(fallback, isFromCache)
            }

            val keys = pinnedItems.map { it.safeContentId }
            val extras = withTimeoutOrNull(FETCH_EXTRAS_TIMEOUT_MS) {
                fetchMissingContent(keys, allContent, isAdmin)
            } ?: emptyMap()
            val resolved = pinnedItems.mapNotNull { pinned ->
                val content = findContent(allContent, pinned.safeContentId)
                    ?: extras[pinned.safeContentId]
                content?.applyLatestSeasonData(pinned.bannerNote)
            }.filter { !_kidsOnly.value || it.isKidsSafe() }
                // نوع التاب قبل أي شيء آخر: بانر مثبّت من النوع الآخر لا يُعرض
                .filter { requireEpisodic == null || it.isEpisodic == requireEpisodic }

            // البانر المثبّت لغير الأطفال لا يُعرض لطفل. وإن لم يبقَ بانر مناسب
            // يختار التطبيق بنفسه من محتوى الطفل بدل أن يعرض فراغاً أو عملاً
            // غير مناسب: الأحدث تحديثاً، وهو ما يُظهر شيئاً جديداً في كل مرة
            if (_kidsOnly.value && resolved.isEmpty()) {
                val chosen = allContent
                    .filter { it.isKidsSafe() }
                    .filter { requireEpisodic == null || it.isEpisodic == requireEpisodic }
                    .sortedByDescending { it.effectiveUpdateDate }
                    .take(5)
                    .map { it.applyLatestSeasonData() }
                return@combine DataWithMetadata(chosen, isFromCache)
            }
            // النوع مطلوب ولم يبقَ بانر منه: يُختار من المحتوى المناسب بدل فراغ
            if (requireEpisodic != null && resolved.isEmpty()) {
                val chosen = allContent
                    .filter { !_kidsOnly.value || it.isKidsSafe() }
                    .filter { it.isEpisodic == requireEpisodic }
                    .sortedByDescending { it.effectiveUpdateDate }
                    .take(5)
                    .map { it.applyLatestSeasonData() }
                return@combine DataWithMetadata(chosen, isFromCache)
            }

            // إذا كانت القائمة الناتجة فارغة رغم وجود pinnedItems، قد يكون المحتوى خارج الـ 300 الأوائل
            // في هذه الحالة نترك الحالة كما هي حتى يحدث تحديث أو نعتمد على ما تم حله
            DataWithMetadata(resolved, isFromCache)
        }.distinctUntilChanged()
    }

    fun getTop10Flow(pageKey: String, kidsMode: Boolean = false, isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>> {
        val epk = if (kidsMode) "kids" else pageKey
        // سوبابيز وحدها: المستمعان كانا على settings/site وsettings/top10 في
        // Firestore، أي على المرآة القديمة لا على مصدر البانل، وهو نفس العطل
        // الذي أظهر قسماً مخفياً على الرئيسية. الآن قراءة من سوبابيز، تُعاد
        // كل [SETTINGS_REFRESH_MS]، وآخر ما عُرف يبقى عند أي فشل.
        val settingsFlow: Flow<DataWithMetadata<Pair<SiteSettings?, Top10Document?>>> = flow {
            var lastSite: SiteSettings? = null
            var lastTop10: Top10Document? = null
            while (true) {
                val site = com.cinematixapp.app.data.remote.SupabaseSettings.site()
                val top10 = com.cinematixapp.app.data.remote.SupabaseSettings.top10()
                if (site != null) lastSite = site
                if (top10 != null) lastTop10 = top10
                emit(
                    DataWithMetadata(
                        Pair(lastSite, lastTop10),
                        site == null || top10 == null
                    )
                )
                awaitResumeOrTimeout()
            }
        }.flowOn(Dispatchers.IO)
        val allContentFlow = getAllActiveContentFlow(isAdmin)

        return combine(settingsFlow, allContentFlow) { settingsWrapper, allContentWrapper ->
            val siteSettings = settingsWrapper.data?.first
            val top10Doc = settingsWrapper.data?.second
            val allContent = allContentWrapper.data
            val isFromCache = settingsWrapper.isFromCache || allContentWrapper.isFromCache

            if (siteSettings?.isTop10EnabledForPage(epk) != true) {
                return@combine DataWithMetadata(emptyList<Content>(), isFromCache)
            }

            val ids = top10Doc?.getItemsForPage(epk)?.map { it.safeContentId } ?: emptyList()
            val extras = withTimeoutOrNull(FETCH_EXTRAS_TIMEOUT_MS) {
                fetchMissingContent(ids, allContent, isAdmin)
            } ?: emptyMap()
            val resolved = ids.mapNotNull { id ->
                (findContent(allContent, id) ?: extras[id])?.applyLatestSeasonData()
            }.take(10)

            DataWithMetadata(resolved, isFromCache)
        }.distinctUntilChanged()
    }

    fun getStartupAdsFlow(): Flow<List<StartupAd>> = getSiteSettingsFlow().map { it?.startupAds ?: emptyList() }

    /**
     * إعدادات الموقع من المصدر الذي يكتب فيه البانل.
     *
     * كانت مستمعاً حيّاً على Firestore، وهو مستمع على المرآة لا على المصدر:
     * صاحب الحساب يعدّل في البانل (سوبابيز) فيتأخر الظهور. صارت القراءة من
     * سوبابيز عند كل بدء، ثم تُعاد كل [SETTINGS_REFRESH_MS] ما دام أحد
     * يستمع، والقيمة الأخيرة تبقى على الشاشة عند أي فشل بدل أن تفرغ.
     * لا شيء يعمل والتطبيق مغلق: الحلقة تنتهي بانتهاء الاستماع.
     */
    fun getSiteSettingsFlow(): Flow<SiteSettings?> = flow {
        var last: SiteSettings? = null
        while (true) {
            // سوبابيز وحدها: الاحتياطي كان يقرأ settings/site في Firestore،
            // وهي نسخة قديمة تُظهر إعدادات أوقفها البانل (نفس عطل «المنصات»)
            val fresh = com.cinematixapp.app.data.remote.SupabaseSettings.site()
            val value = fresh ?: last
            if (value != null) {
                if (value.excludedDisplayCategories.isNotEmpty()) {
                    DisplayCategories.excluded = value.excludedDisplayCategories
                }
                last = value
                emit(value)
            } else if (last == null) {
                emit(null)
            }
            // انتظار إما عودة التطبيق للواجهة أو انتهاء المدة، أيهما أسبق
            awaitResumeOrTimeout()
        }
    }.flowOn(Dispatchers.IO).distinctUntilChanged()

    /** يعود عند عودة التطبيق للواجهة، أو بعد [SETTINGS_REFRESH_MS] بلا عودة. */
    private suspend fun awaitResumeOrTimeout() {
        val tick = AppForeground.resumeTick.value
        withTimeoutOrNull(SETTINGS_REFRESH_MS) {
            AppForeground.resumeTick.first { it != tick }
        }
    }


    fun getMaintenanceConfigFlow(): Flow<MaintenanceConfig?> = flow {
        // سوبابيز وحدها: المستمع كان على settings/site في Firestore، وهي المرآة
        // القديمة. وضع الصيانة يُقرأ من نفس مصدر الإعدادات، ويُعاد كل دورة
        var last: MaintenanceConfig? = null
        while (true) {
            val site = com.cinematixapp.app.data.remote.SupabaseSettings.site()
            if (site != null) {
                last = MaintenanceConfig(
                    isMaintenance = site.appConfig.isMaintenanceModeEnabled,
                    // النص المعروض يأتي من موارد الشاشة؛ هذا الحقل لا يُرسم
                    maintenanceTitle = "",
                    maintenanceMessage = ""
                )
            }
            emit(last)
            awaitResumeOrTimeout()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun fetchTop10Content(pageKey: String = "home", kidsMode: Boolean = false, isAdmin: Boolean = false): List<Content> {
        // نفس القراءتين اللتين تستخدمهما الصفحة الرئيسية: Supabase أولاً ثم
        // Firestore. كان هذا المسار يقرأ الوثيقتين مباشرة، فصار للـtop10 طريقان
        // مختلفان: أحدهما من Supabase والآخر من Firestore
        val s = com.cinematixapp.app.data.remote.SupabaseSettings.site()
        if (s?.isTop10EnabledForPage(pageKey) != true) return emptyList()
        val ids = fetchTop10DocumentFromServer()?.getItemsForPage(pageKey)?.map { it.safeContentId } ?: emptyList()
        if (ids.isEmpty()) return emptyList()
        // Supabase أولاً (نفس جدول البانل)، وFirestore عند أي فشل
        val fromSupabase = com.cinematixapp.app.data.remote.SupabaseContent.fetchByIds(ids.take(30))
        val rows = if (!fromSupabase.isNullOrEmpty()) {
            val byId = fromSupabase.associateBy { it.safeId }
            ids.mapNotNull { byId[it] }
        } else {
            val snap = firestore.collection("content").whereIn(FieldPath.documentId(), ids.take(30)).get().await()
            ids.mapNotNull { id -> snap.documents.find { it.id == id }?.toObject(Content::class.java)?.apply { this.id = id } }
        }
        // الوسيط كان يُمرَّر ولا يُقرأ: صفّ التوب 10 كان يعرض أعمالاً غير
        // مسموحة لملف طفل لأن أحداً لم يرشّحه
        val visible = if (kidsMode) rows.filter { it.isKidsSafe() } else rows
        return visible.take(10)
    }

    suspend fun fetchContentById(id: String, isAdmin: Boolean = false): Content? {
        // Supabase أولاً: هو ما يكتبه البانل. أي فشل أو صفّ غائب يعيد المسار القديم
        com.cinematixapp.app.data.remote.SupabaseContent.fetchById(id)
            ?.takeIf { it.shouldDisplay(isAdmin) }
            ?.let { return it }
        // لا سقوط إلى Firestore: العمل الذي لا تعيده سوبابيز غير متاح، ويُقال ذلك
        return null
    }

    /**
     * الحلقات كما هي داخل وثيقة العمل: content/{id}.seasons[].episodes — هذا هو موضعها
     * الحقيقي في هذا الكتالوج، ومجموعة episodes العليا فارغة لهذه المسلسلات. الاستعلام
     * كان ينجح ويعود بلا شيء، فتظهر «الحلقات (0)» ولا تنتهي الهياكل العظمية أبداً.
     * رقم الموسم يُنسخ على الحلقة لأن الشاشة تجمّع به، وفي الوثيقة هو على الموسم.
     */
    /** `null` تعني فشل القراءة، لا «لا حلقات»: الشاشة تفرّق بينهما */
    suspend fun fetchEmbeddedEpisodes(seriesId: String, isAdmin: Boolean = false): List<Episode>? {
        // Supabase أولاً: هي الجدول الذي تكتب فيه اللوحة. وثيقة Firestore لم تعد
        // تُكتب منذ تحويل save_content، فحلقة تُضاف اليوم لا تظهر هناك أبداً.
        // وأي فشل في القراءة يعيد المسار القديم كما هو.
        // لا سقوط إلى Firestore: صفّ سوبابيز هو الجواب. قراءة فاشلة تُعاد مرة
        // واحدة، وقائمة فارغة منه تعني «لا حلقات» فعلاً لا «تعذّرت القراءة»
        com.cinematixapp.app.data.remote.SupabaseContentRow.fetchEpisodes(seriesId)
            ?.let { return it.filter { ep -> ep.shouldDisplay(isAdmin) } }
        // محاولة ثانية، وبعدها null: قائمة فارغة هنا كانت تُعلن «لا حلقات»
        // على قراءة فشلت، وهي نفس الفئة التي كان يشتكي منها
        val retry = com.cinematixapp.app.data.remote.SupabaseContentRow.fetchEpisodes(seriesId)
        if (retry == null) {
            Diagnostics.error("read", "episodes: Supabase read failed twice for $seriesId")
        }
        return retry?.filter { ep -> ep.shouldDisplay(isAdmin) }
    }

    suspend fun fetchEpisodeById(id: String, isAdmin: Boolean = false, seriesHint: String? = null): Episode? {
        if (id.isBlank()) return null
        // لا Firestore في مسار التشغيل: ما حُمِّل من مواسم، ثم صفوف سوبابيز.
        // نسخة الكاش بلا سيرفرات لا تُعدّ جواباً: تُترك للقراءة من الصفّ
        episodesMemoryCache.values.forEach { list ->
            list.firstOrNull { it.safeId == id && it.servers.isNotEmpty() }?.let { return it }
        }
        // الصفّ يُقرأ والفهرس يُنتظر إن كان يُبنى. الرجوع الفوري null كان
        // يُسقط المشغّل إلى الكتالوج، ونسخة الكارت بلا سيرفرات
        com.cinematixapp.app.data.remote.SupabaseContentRow.findEpisodeById(id, seriesHint)
            ?.let { (seriesId, ep) ->
                if (ep.shouldDisplay(isAdmin)) return ep.copy(seriesId = seriesId)
            }
        return null
    }

    fun getEpisodesFlow(seriesId: String, isAdmin: Boolean = false): Flow<List<Episode>> = callbackFlow {
        // الوثيقة أولاً لأن الحلقات فيها. وإرسالها هنا هو ما ينهي حالة التحميل بصدق:
        // موسم بلا حلقات يرسل قائمة فارغة تقول عنها الشاشة شيئاً، بدل مستمع لا ينتج
        // شيئاً فتبقى الهياكل العظمية إلى الأبد
        launch {
            val embedded = fetchEmbeddedEpisodes(seriesId, isAdmin)
            if (embedded == null) {
                // فشل قراءة لا جواب: يُغلق التدفق بخطأ فيبقى ما على الشاشة
                // وإعادة المحاولة، بدل أن تُرسم «الحلقات (0)» على عطل شبكة
                close(java.io.IOException("episodes read failed for $seriesId"))
                return@launch
            }
            if (embedded.isNotEmpty()) episodesMemoryCache[seriesId] = embedded
            // القائمة تُرسل كما هي: الفارغة تقول «لا حلقات» وتُنهي حالة التحميل،
            // ولم يبقَ مصدر ثانٍ في فايربيس يُسأل بعدها
            trySend(embedded)
            close()
        }
        awaitClose { }
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseExperimental::class)
    fun getCommentsFlow(contentId: String): Flow<List<Comment>> = SupabaseClient.client.from("comments").selectAsFlow<Comment, String>(primaryKey = Comment::id, filter = FilterOperation("content_id", FilterOperator.EQ, contentId)).map { it.sortedByDescending { c -> c.safeTimestamp } }

    suspend fun addComment(comment: NewComment, contentTitle: String = ""): Result<Unit> {
        // جهاز أُغلق عليه الحساب لكن جلسته نجت لا يكتب باسم صاحبه السابق.
        if (AccountSession.isBlocked()) {
            return Result.failure(IllegalStateException("signed-out"))
        }
        val profileId = activeProfileId()
        if (profileId.isBlank()) {
            return Result.failure(IllegalStateException("لا يوجد ملف نشط"))
        }
        return try {
            // الكتابة صارت من البوابة: جدول التعليقات في Supabase لم يبقَ له
            // منح كتابة للمفتاح العام، فالإدراج المباشر كان سيُرفض
            GatewayClient.addComment(
                contentId = comment.contentId,
                text = comment.text,
                profileId = profileId,
                contentTitle = contentTitle,
                parentId = comment.parentId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "addComment failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun sendNotification(notification: NewNotification): Result<Unit> = try { SupabaseClient.client.from("notifications").insert(notification); Result.success(Unit) } catch (e: Exception) { Result.failure(e) }

    suspend fun syncFcmToken(userId: String, token: String): Result<Unit> {
        // البوابة أولاً. التطبيق بلا جلسة سوبابيز، فلا شيء داخل سوبابيز يستطيع أن
        // يميّز مستخدم التطبيق من غيره؛ البوابة وحدها تملك رمز Firebase فتعرف صاحب
        // الرمز وتكتب على صفّه. الكتابة المباشرة تعتمد على سياسة صفّ قد لا تكون
        // موجودة، وكانت تفشل بلا أثر، فلم يصل رمز جهاز واحد إلى أي حساب.
        val viaGateway = runCatching {
            GatewayClient.call("save_fcm_token", mapOf("token" to token))
        }
        if (viaGateway.isSuccess) {
            android.util.Log.d("ContentRepository", "fcm token saved through the gateway")
            return Result.success(Unit)
        }
        android.util.Log.w(
            "ContentRepository",
            "gateway token save failed: ${viaGateway.exceptionOrNull()?.message}; trying a direct write"
        )
        return try {
            SupabaseClient.client.from("profiles").upsert(Profile(id = userId, fcmToken = token))
            android.util.Log.d("ContentRepository", "fcm token saved by direct write")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "fcm token upsert failed: ${e.message}")
            Result.failure(e)
        }
    }

    // الحذف من البوابة لا من العميل: جدول التعليقات في Supabase ليس له منح حذف
    // للمفتاح العام (42501 permission denied)، فالنداء المباشر كان يُرفض في كل
    // مرة ويُعاد كـ Result فاشل بصمت. البوابة تحذف بشرط المعرّف وصاحب التعليق.
    suspend fun deleteComment(commentId: String): Result<Unit> {
        if (AccountSession.isBlocked()) {
            return Result.failure(IllegalStateException("signed-out"))
        }
        return try {
            GatewayClient.deleteComment(commentId)
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "deleteComment failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun fetchPeopleByNames(names: List<String>): List<Person> {
        if (names.isEmpty()) return emptyList()
        val wanted = names.take(30)
        // جدول people في سوبابيز وحده: لم يبقَ له بديل في فايربيس. والاسم الذي
        // لا يوجد فيه يُسجَّل بدل أن يُسقط بصمت، فتُعرف الفجوة بدل أن تُخفى
        val fromSupabase = com.cinematixapp.app.data.remote.SupabaseSettings.peopleByNames(wanted)
        if (fromSupabase == null) {
            Diagnostics.error("read", "people: Supabase read failed for ${wanted.size} names")
            return emptyList()
        }
        val found = fromSupabase.mapNotNull { it.name }.toSet()
        val missing = wanted.filter { it !in found }
        if (missing.isNotEmpty()) {
            Diagnostics.error("read", "people: ${missing.size} name(s) not in Supabase: ${missing.take(5)}")
        }
        return fromSupabase
    }

    fun getSimilarContentFlow(categories: List<String>, currentId: String, limit: Int = 12, isAdmin: Boolean = false): Flow<List<Content>> = flow {
        if (categories.isEmpty()) { emit(emptyList()); return@flow }
        // من الكتالوج المحمَّل نفسه: كان مستمع فايربيس، والكتالوج كله من
        // Supabase أصلاً، فالمستمع كان قراءة مكرّرة ترمي PERMISSION_DENIED
        val source = cachedCatalog ?: _catalog.value?.data.orEmpty()
        val wanted = categories.map { SearchUtils.normalize(it) }.toSet()
        val list = source.filter { item ->
            item.safeId != currentId && item.shouldDisplay(isAdmin) &&
                (!_kidsOnly.value || it_isKidsSafe(item)) &&
                (item.displayCategories + item.displayGenres).any { SearchUtils.normalize(it) in wanted }
        }.take(limit)
        emit(list)
    }

    private fun it_isKidsSafe(item: Content): Boolean = item.isKidsSafe()

    suspend fun fetchAllActiveContent(isAdmin: Boolean = false): List<Content> {
        return fetchAllContentFromServer().filter { it.shouldDisplay(isAdmin) }
    }


    suspend fun fetchSimilarContent(
        categories: List<String>,
        currentId: String,
        limit: Int = 12,
        isAdmin: Boolean = false
    ): List<Content>? {
        if (categories.isEmpty()) return emptyList()
        // من الكتالوج المحمَّل نفسه: الكتالوج كله يأتي من Supabase، فقراءة
        // فايربيس هنا كانت قراءة ثانية لنفس البيانات. وإن لم يصل الكتالوج بعد
        // يُنتظر قليلاً بدل إعلان «لا يوجد مشابه» على قراءة لم تحدث
        val inMemory = (cachedCatalog ?: _catalog.value?.data).orEmpty()
        val source = if (inMemory.isNotEmpty()) inMemory else {
            withTimeoutOrNull(SIMILAR_WAIT_MS) {
                catalogFlow.first { it.data.isNotEmpty() }.data
            }.orEmpty()
        }
        if (source.isEmpty()) {
            // null لا emptyList: الفراغ كان يقول «لا يوجد مشابه» على قراءة فشلت
            android.util.Log.e("ContentRepository", "fetchSimilarContent: catalogue not available")
            return null
        }
        val wanted = categories.map { SearchUtils.normalize(it) }.toSet()
        return source.filter { item ->
            item.safeId != currentId && item.shouldDisplay(isAdmin) &&
                (!_kidsOnly.value || item.isKidsSafe()) &&
                (item.displayCategories + item.displayGenres).any { SearchUtils.normalize(it) in wanted }
        }.take(limit)
    }

    suspend fun fetchSimilarContentEnriched(categories: List<String>, currentId: String, isAdmin: Boolean = false): List<Content>? = fetchSimilarContent(categories, currentId, isAdmin = isAdmin)

    fun incrementViews(id: String) {
        if (id.isEmpty()) return
        repositoryScope.launch {
            try {
                val mediaType = "application/json; charset=utf-8".toMediaType()
                val jsonObject = JSONObject().apply { put("contentId", id) }
                // cinematix.watch صار صفحة parking؛ العنوان الشغّال هو
                // cinematixnow.vercel.app، والمسار نفسه يقبل POST ويتحقق
                // من contentId (تحقق منه بـPOST فارغ: ٤٠٠ برسالة contentId)
                val request = Request.Builder().url("https://cinematixnow.vercel.app/api/increment-views").post(jsonObject.toString().toRequestBody(mediaType)).build()
                okHttpClient.newCall(request).execute().use { _ -> }
            } catch (_: Exception) {}
        }
    }

    // --- Watchlist (My List) Methods ---

    /**
     * قلب حالة العمل في «متابعة المشاهدة»: موجود يُزال، وغائب يُضاف.
     * الحالتان تمرّان من المسارين نفسيهما، فالقلب لا يعرف فايربيس أصلاً.
     */
    suspend fun toggleWatchlist(userId: String, profileId: String, content: Content): Result<Unit> = try {
        if (userId.isEmpty() || profileId.isEmpty()) throw Exception("User or profile not selected")
        val result = if (watchlistContains(userId, profileId, content.safeId)) {
            removeFromWatchlist(userId, profileId, content.safeId)
        } else {
            addToWatchlist(userId, profileId, content)
        }
        result
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "Error toggling watchlist: ${e.message}")
        Result.failure(e)
    }

    /** هل العمل في القائمة؟ من الجدول إن كان هذا الملف قد نُسخ، وإلا من فايربيس. */
    private suspend fun watchlistContains(userId: String, profileId: String, contentId: String): Boolean {
        val ids = watchlistIdsFromServer(profileId)
        if (ids != null && watchlistCopyDone(userId, profileId)) return ids.contains(contentId)
        return runCatching {
            profileWatchlist(userId, profileId).document(contentId).get().await().exists()
        }.getOrDefault(false)
    }

    /** إضافة صريحة (لا قلب) — تستخدمها الكتابة من الواجهة والهجرة. */
    // ---------- «متابعة المشاهدة»: جدول viewing_list عبر البوابة ----------

    /**
     * معرّفات القائمة من الخادم عبر البوابة. البوابة تأخذ هوية المستخدم من
     * الرمز نفسه ولا تقبل معرّفاً من الجسم، والجدول نفسه لا يمنح المفتاح العام
     * شيئاً. `null` تعني فشل القراءة، ولا تعني قائمة فارغة.
     */
    private suspend fun watchlistIdsFromServer(profileId: String): List<String>? = try {
        val res = GatewayClient.call("list_my_list", mapOf("profileId" to profileId))
        val items = res.optJSONArray("items") ?: org.json.JSONArray()
        val out = ArrayList<String>(items.length())
        for (i in 0 until items.length()) {
            val row = items.optJSONObject(i) ?: continue
            val id = row.optString("content_id")
            if (id.isNotEmpty()) out.add(id)
        }
        out
    } catch (e: Exception) {
        Diagnostics.error("read", "watchlist: gateway ${e.javaClass.simpleName}: ${e.message}")
        null
    }

    /** محتوى القائمة: من الكتالوج المحمَّل، وما ليس فيه يُقرأ صفّه من سوبابيز. */
    private suspend fun resolveWatchlistContent(ids: List<String>): List<Content> {
        if (ids.isEmpty()) return emptyList()
        val catalogue = (cachedCatalog ?: _catalog.value?.data).orEmpty().associateBy { it.safeId }
        val out = ArrayList<Content>(ids.size)
        val unresolved = ArrayList<String>()
        // بلا سقف: القائمة الطويلة تُعرض كاملة. وما لا يُحلّ يُسجَّل بدل أن يسقط
        // بصمت - السقف السابق كان يقصّ كل قائمة فوق ستين عملاً بلا كلمة
        for (id in ids) {
            catalogue[id]?.let { out.add(it); continue }
            val row = com.cinematixapp.app.data.remote.SupabaseContent.fetchById(id)
            if (row != null) out.add(row) else unresolved.add(id)
        }
        if (unresolved.isNotEmpty()) {
            Diagnostics.error("read", "watchlist: ${unresolved.size} id(s) unresolved: ${unresolved.take(5)}")
        }
        return out
    }

    /**
     * نسخة أولى من قائمة فايربيس إلى الجدول، مرة واحدة لكل ملف.
     * لا تُكتب العلامة إلا بعد نجاح النسخ كاملاً: فشله يعني أن فايربيس يبقى
     * المصدر لهذا الملف ويُعاد الحفظ في المرة القادمة، لا أن تُعرض قائمة فارغة.
     */
    private suspend fun copyWatchlistToServer(userId: String, profileId: String): Boolean = try {
        val docs = profileWatchlist(userId, profileId).get().await().documents
        val existing = watchlistIdsFromServer(profileId)?.toHashSet()
            ?: throw Exception("server list read failed before copy")
        var copied = 0
        for (doc in docs) {
            if (doc.id in existing) continue
            GatewayClient.call(
                "toggle_my_list",
                mapOf("profileId" to profileId, "contentId" to doc.id, "add" to true)
            )
            copied++
        }
        android.util.Log.d("ContentRepository", "watchlist copied to server: $copied of ${docs.size}")
        true
    } catch (e: Exception) {
        Diagnostics.error("write", "watchlist copy: ${e.javaClass.simpleName}: ${e.message}")
        false
    }

    /**
     * علامة النسخة مقيّدة بالحساب والملف معاً: علامة بالملف وحده كانت تُقرأ
     * لحساب ثانٍ على نفس الجهاز فيتخطى نسخته ويقرأ جدولاً فارغاً له.
     */
    private fun watchlistMarkerKey(userId: String, profileId: String) = "copied_${userId}_$profileId"

    private fun watchlistCopyDone(userId: String, profileId: String): Boolean =
        appContext?.getSharedPreferences(WATCHLIST_PREFS, android.content.Context.MODE_PRIVATE)
            ?.getBoolean(watchlistMarkerKey(userId, profileId), false) ?: false

    /**
     * تُمسح علامات الانتقال عند الخروج: الحساب التالي على هذا الجهاز يجب أن
     * ينسخ قائمته هو، لا أن يجد علامة حساب غيره فيتخطى النسخة.
     */
    fun clearMigrationMarkers() {
        appContext?.getSharedPreferences(WATCHLIST_PREFS, android.content.Context.MODE_PRIVATE)
            ?.edit()?.clear()?.apply()
    }

    private fun markWatchlistCopied(userId: String, profileId: String) {
        appContext?.getSharedPreferences(WATCHLIST_PREFS, android.content.Context.MODE_PRIVATE)
            ?.edit()?.putBoolean(watchlistMarkerKey(userId, profileId), true)?.apply()
    }

    /**
     * قائمة الحساب صارت لكل ملف: users_data/{uid}/profiles/{pid}/watchlist.
     * بلا معرّف ملف صالح لا يوجد مسار، والكتابة تُرفض بدل أن تسقط على مسار
     * مشترك بين الملفات — وهو الكسر الذي جعل قائمة ملف تظهر في ملف آخر.
     */
    private fun profileWatchlist(userId: String, profileId: String) =
        firestore.collection("users_data")
            .document(userId)
            .collection("profiles")
            .document(profileId)
            .collection("watchlist")

    /**
     * مرة واحدة عند الترقية: القائمة التي كانت على مستوى الحساب قبل الملفات
     * تُنسخ إلى قائمة الملف النشط. لا تُحذف من مكانها القديم: النسخ لا يستحق
     * حذف بيانات، والمسار القديم يُغلق بعد أن يستقر التحديث عند الناس.
     */
    suspend fun migrateAccountWatchlistToProfile(userId: String, profileId: String): Int = try {
        if (userId.isEmpty() || profileId.isEmpty()) 0
        else {
            val legacy = firestore.collection("users_data")
                .document(userId)
                .collection("watchlist")
                .get()
                .await()
            val target = profileWatchlist(userId, profileId)
            val existing = target.get().await()
            if (legacy.isEmpty || !existing.isEmpty) {
                0
            } else {
                legacy.documents.forEach { document ->
                    target.document(document.id).set(document.data ?: emptyMap<String, Any>()).await()
                }
                legacy.size()
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "Watchlist profile migration failed: ${e.message}")
        0
    }

    suspend fun addToWatchlist(userId: String, profileId: String, content: Content): Result<Unit> = try {
        if (userId.isEmpty() || profileId.isEmpty()) throw Exception("User or profile not selected")
        var serverOk = false
        try {
            GatewayClient.call(
                "toggle_my_list",
                mapOf("profileId" to profileId, "contentId" to content.safeId, "add" to true)
            )
            serverOk = true
        } catch (e: Exception) {
            Diagnostics.error("write", "watchlist add (server): ${e.javaClass.simpleName}: ${e.message}")
        }
        // كتابة مزدوجة أثناء الانتقال: ما دامت نسخة هذا الملف لم تكتمل، قد تكون
        // قائمته في فايربيس، ومن يرجع لنسخة قديمة يجب أن يجد ما أضافه
        if (!watchlistCopyDone(userId, profileId)) {
            profileWatchlist(userId, profileId)
                .document(content.safeId)
                .set(
                    hashMapOf(
                        "id" to content.safeId,
                        "title" to content.title,
                        "poster" to content.poster,
                        "type" to content.type,
                        "categories" to content.categories,
                        "addedAt" to com.google.firebase.Timestamp.now()
                    )
                )
                .await()
        }
        if (!serverOk) throw Exception("watchlist add failed on the server")
        Result.success(Unit)
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "Error adding to watchlist: ${e.message}")
        Result.failure(e)
    }

    /** إزالة صريحة بالمعرّف — لا تحتاج وثيقة كاملة. */
    suspend fun removeFromWatchlist(userId: String, profileId: String, contentId: String): Result<Unit> = try {
        if (userId.isEmpty() || profileId.isEmpty()) throw Exception("User or profile not selected")
        var serverOk = false
        try {
            GatewayClient.call(
                "toggle_my_list",
                mapOf("profileId" to profileId, "contentId" to contentId, "add" to false)
            )
            serverOk = true
        } catch (e: Exception) {
            Diagnostics.error("write", "watchlist remove (server): ${e.javaClass.simpleName}: ${e.message}")
        }
        if (!watchlistCopyDone(userId, profileId)) {
            withTimeoutOrNull(WRITE_TIMEOUT_MS) {
                profileWatchlist(userId, profileId).document(contentId).delete().await()
            } ?: throw Exception("watchlist delete timed out")
        }
        if (!serverOk) throw Exception("watchlist remove failed on the server")
        Result.success(Unit)
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "Error removing from watchlist: ${e.message}")
        Result.failure(e)
    }

    /**
     * Listens to the user's watchlist from Firestore in real-time.
     */
    fun getWatchlistFlow(
        userId: String,
        profileId: String,
        failOnError: Boolean = false
    ): Flow<List<Content>> = callbackFlow {
        if (userId.isEmpty() || profileId.isEmpty()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        // الجدول أولاً عبر البوابة. فايربيس يبقى المصدر لهذا الملف فقط حتى
        // تنجح نسخة قائمته إلى الجدول، ثم يُقرأ الجدول وحده
        launch {
            val ids = watchlistIdsFromServer(profileId)
            val copied = if (ids != null && !watchlistCopyDone(userId, profileId)) {
                copyWatchlistToServer(userId, profileId).also { ok -> if (ok) markWatchlistCopied(userId, profileId) }
            } else {
                watchlistCopyDone(userId, profileId)
            }
            if (ids != null && copied) {
                trySend(resolveWatchlistContent(ids))
                close()
                return@launch
            }
            // الجدول لم يجب أو لم تكتمل النسخة: تُقرأ القائمة من مكانها القديم
            val list = try {
                val snapshot = profileWatchlist(userId, profileId)
                    .orderBy("addedAt", Query.Direction.DESCENDING)
                    .get()
                    .await()
                snapshot.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(Content::class.java)?.apply { id = doc.id } }.getOrNull()
                }
            } catch (e: Exception) {
                Diagnostics.error("read", "watchlist: ${e.javaClass.name}: ${e.message}")
                emptyList()
            }
            trySend(list)
            close()
        }
        awaitClose { }
    }

    /**
     * Checks if a specific content is in the user's watchlist.
     */
    // ------------------------------------------------------------ المستخدم والطلبات والبلاغات

    // ---------- ملف المستخدم: accounts.site_user عبر البوابة ----------

    /**
     * وثيقة المستخدم من الخادم. `null` تعني «لا وثيقة بعد» لا «فشلت القراءة»:
     * الحالة الأولى تُقرأ من فايربيس مرة واحدة ثم تُكتب من خلال البوابة،
     * والثانية ترمي استثناءً فيصل للمستدعي كما هو.
     */
    private suspend fun siteUserDocument(): org.json.JSONObject? {
        val res = GatewayClient.call("get_site_user")
        val doc = res.opt("document")
        if (doc == null || doc == org.json.JSONObject.NULL) return null
        return res.optJSONObject("document")
    }

    /** كتابة حقول في وثيقة المستخدم. merge: لا تمحو ما لم يُذكر. */
    private suspend fun saveSiteUser(fields: Map<String, Any?>): Boolean = try {
        GatewayClient.call(
            "save_site_user",
            mapOf("document" to org.json.JSONObject(fields), "merge" to true)
        )
        true
    } catch (e: Exception) {
        Diagnostics.error("write", "site_user save: ${e.javaClass.simpleName}: ${e.message}")
        false
    }

    private fun userDocCopied(uid: String): Boolean =
        appContext?.getSharedPreferences(WATCHLIST_PREFS, android.content.Context.MODE_PRIVATE)
            ?.getBoolean("user_doc_$uid", false) ?: false

    private fun markUserDocCopied(uid: String) {
        appContext?.getSharedPreferences(WATCHLIST_PREFS, android.content.Context.MODE_PRIVATE)
            ?.edit()?.putBoolean("user_doc_$uid", true)?.apply()
    }

    private fun userProfileFrom(doc: org.json.JSONObject, uid: String): UserProfile = UserProfile(
        uid = uid,
        firstName = doc.optString("firstName").ifEmpty { doc.optString("userName") },
        lastName = doc.optString("lastName"),
        email = doc.optString("email"),
        avatarUrl = doc.optString("avatarUrl").ifEmpty { doc.optString("avatar") },
        isAdmin = doc.optString("role") == "admin" || doc.optBoolean("isAdmin", false),
        userName = doc.optString("userName"),
        setupCompleted = if (doc.has("setupCompleted")) doc.optBoolean("setupCompleted") else true
    )

    /**
     * ملف المستخدم من وثيقته في سوبابيز. `null` تعني «لا وثيقة» فقط.
     *
     * أول قراءة بعد التحديث تجد الوثيقة غائبة، فتُقرأ القديمة من فايربيس مرة
     * واحدة وتُكتب من خلال البوابة، ثم تُقرأ من هناك وحدها. وفشل الكتابة لا
     * يُفقد الملف: يُعاد للمستدعي ما قُرئ، ويُعاد النقل في المرة القادمة.
     */
    suspend fun fetchUserProfile(uid: String): UserProfile? {
        if (uid.isEmpty()) return null
        siteUserDocument()?.let { doc ->
            val hasName = doc.optString("firstName").isNotEmpty() || doc.optString("userName").isNotEmpty()
            val hasRole = doc.has("role") || doc.has("isAdmin")
            if (hasName && hasRole) {
                markUserDocCopied(uid)
                return userProfileFrom(doc, uid)
            }
            // وثيقة موجودة لكنها ناقصة: تُقرأ القديمة مرة وتُكمل النقص فقط.
            // الوثيقة الكاملة كانت تفوز بلا دمج، فحساب له وثيقة موقع بلا اسم
            // كان يُعرض «مستخدم»، وأدمن بلا دور كان يفقد اللوحة
            val legacy = runCatching { firestore.collection("users").document(uid).get().await() }.getOrNull()
            if (legacy != null && legacy.exists()) {
                val fill = hashMapOf<String, Any?>()
                if (doc.optString("firstName").isEmpty()) {
                    (legacy.getString("firstName") ?: legacy.getString("userName"))?.let { fill["firstName"] = it }
                }
                if (doc.optString("userName").isEmpty()) legacy.getString("userName")?.let { fill["userName"] = it }
                if (doc.optString("lastName").isEmpty()) legacy.getString("lastName")?.let { fill["lastName"] = it }
                if (doc.optString("email").isEmpty()) legacy.getString("email")?.let { fill["email"] = it }
                if (doc.optString("avatarUrl").isEmpty() && doc.optString("avatar").isEmpty()) {
                    (legacy.getString("avatarUrl") ?: legacy.getString("avatar"))?.let { fill["avatarUrl"] = it }
                }
                if (!doc.has("setupCompleted")) legacy.getBoolean("setupCompleted")?.let { fill["setupCompleted"] = it }
                if (!hasRole) {
                    // لا يُختم «user» بالنيابة: الختم مرة واحدة يُقفل الحساب إلى
                    // الأبد إن كان حقه في مكان آخر. يُكتب الدور فقط إن قالته
                    // الوثيقة القديمة صراحةً، وإلا يبقى الحقل غائباً لمصدر اللوحة
                    val legacyRole = legacy.getString("role")
                    if (!legacyRole.isNullOrBlank()) {
                        fill["role"] = legacyRole
                    } else if (legacy.getBoolean("isAdmin") == true) {
                        fill["role"] = "admin"
                    }
                }
                if (fill.isNotEmpty()) saveSiteUser(fill)
                val merged = org.json.JSONObject(doc.toString())
                for ((key, value) in fill) if (value != null) merged.put(key, value)
                return userProfileFrom(merged, uid)
            }
            markUserDocCopied(uid)
            return userProfileFrom(doc, uid)
        }
        val legacy = firestore.collection("users").document(uid).get().await()
        if (!legacy.exists()) return null
        val fields = hashMapOf<String, Any?>(
            "firstName" to (legacy.getString("firstName") ?: legacy.getString("userName") ?: ""),
            "lastName" to (legacy.getString("lastName") ?: ""),
            "email" to (legacy.getString("email") ?: ""),
            "avatarUrl" to (legacy.getString("avatarUrl") ?: legacy.getString("avatar") ?: ""),
            "userName" to (legacy.getString("userName") ?: ""),
            "setupCompleted" to (legacy.getBoolean("setupCompleted") ?: true),
            // النوع وتاريخ الميلاد كانا يُسقطان من النسخة الأولى، فتظهر وثيقة
            // الموقع ناقصة من أول قراءة
            "gender" to (legacy.getString("gender") ?: ""),
            "birthYear" to (legacy.getString("birthYear") ?: ""),
            "birthMonth" to (legacy.getString("birthMonth") ?: ""),
            // الدور يُنقل، وisAdmin لا يُكتب من التطبيق أبداً كما كان
            "role" to (legacy.getString("role")
                ?: if (legacy.getBoolean("isAdmin") == true) "admin" else "user")
        )
        if (saveSiteUser(fields)) markUserDocCopied(uid)
        return UserProfile(
            uid = uid,
            firstName = legacy.getString("firstName") ?: legacy.getString("userName") ?: "",
            lastName = legacy.getString("lastName") ?: "",
            email = legacy.getString("email") ?: "",
            avatarUrl = legacy.getString("avatarUrl") ?: legacy.getString("avatar") ?: "",
            isAdmin = legacy.getBoolean("isAdmin") ?: false,
            userName = legacy.getString("userName") ?: "",
            setupCompleted = legacy.getBoolean("setupCompleted") ?: true
        )
    }

    /**
     * إنشاء أولي فقط: merge لا set، ولا يُكتب isAdmin إطلاقاً.
     * set() كامل كان يمحو الاسم الأخير والنوع وتاريخ الميلاد والصورة،
     * ويسقط أدمن إلى مستخدم عادي في نفس الخطوة.
     */
    suspend fun createUserProfile(uid: String, firstName: String, email: String): Boolean {
        return try {
            val data = hashMapOf<String, Any>(
                "firstName" to firstName,
                "email" to email,
                // دور صريح وحالة إعداد: التوجيه بعد التسجيل يقرأها ليعرف
                // هل أكمل صاحبها أم تخطّى، بلا وثيقة ناقصة تُقرأ كحساب جديد
                "role" to "user",
                "setupCompleted" to false,
                "createdAt" to com.google.firebase.Timestamp.now()
            )
            val serverOk = saveSiteUser(
                hashMapOf<String, Any?>(
                    "firstName" to firstName,
                    "email" to email,
                    "role" to "user",
                    "setupCompleted" to false,
                    "createdAt" to System.currentTimeMillis()
                )
            )
            // كتابة مزدوجة حتى تُنقل وثيقة هذا الحساب: من يرجع لنسخة قديمة يجد ملفه
            if (serverOk) markUserDocCopied(uid)
            if (!serverOk || !userDocCopied(uid)) {
                // بلا مهلة: الكتابة تُحسم حين يصل الخادم أو تبقى في طابور الـ SDK،
                // ومهلة هنا كانت تُحوّل انتظاراً مشروعاً إلى فشل مُختلق
                firestore.collection("users").document(uid)
                    .set(data, com.google.firebase.firestore.SetOptions.merge())
                    .await()
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "createUserProfile failed: ${e.message}")
            false
        }
    }

    /** تُكتب عند إتمام التوجيه أو تخطّيه؛ الحقل الوحيد الذي تقرأه شاشة الحساب. */
    suspend fun setSetupCompleted(uid: String, completed: Boolean): Boolean = try {
        if (uid.isEmpty()) {
            false
        } else {
            val serverOk = saveSiteUser(hashMapOf<String, Any?>("setupCompleted" to completed))
            if (serverOk) markUserDocCopied(uid)
            if (!userDocCopied(uid)) {
                withTimeoutOrNull(WRITE_TIMEOUT_MS) {
                    firestore.collection("users").document(uid)
                        .set(
                            hashMapOf<String, Any>("setupCompleted" to completed),
                            com.google.firebase.firestore.SetOptions.merge()
                        )
                        .await()
                } ?: throw Exception("setupCompleted write timed out")
            }
            true
        }
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "setSetupCompleted failed: ${e.message}")
        false
    }

    suspend fun updateUserProfile(
        uid: String,
        firstName: String,
        lastName: String,
        gender: String,
        birthYear: String,
        birthMonth: String,
        email: String
    ): Boolean {
        return try {
            val data = hashMapOf<String, Any>(
                "firstName" to firstName,
                "lastName" to lastName,
                "gender" to gender,
                "birthYear" to birthYear,
                "birthMonth" to birthMonth,
                "email" to email,
                "lastUpdated" to com.google.firebase.Timestamp.now()
            )
            val serverOk = saveSiteUser(
                hashMapOf<String, Any?>(
                    "firstName" to firstName,
                    "lastName" to lastName,
                    "gender" to gender,
                    "birthYear" to birthYear,
                    "birthMonth" to birthMonth,
                    "email" to email,
                    "lastUpdated" to System.currentTimeMillis()
                )
            )
            if (serverOk) markUserDocCopied(uid)
            if (!userDocCopied(uid)) {
                withTimeoutOrNull(WRITE_TIMEOUT_MS) {
                    firestore.collection("users").document(uid)
                        .set(data, com.google.firebase.firestore.SetOptions.merge())
                        .await()
                } ?: throw Exception("profile update timed out")
            }
            true
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "updateUserProfile failed: ${e.message}")
            false
        }
    }

    suspend fun submitContentRequest(request: ContentRequest): Result<Unit> {
        val profileId = activeProfileId()
        if (profileId.isBlank()) {
            return Result.failure(IllegalStateException("لا يوجد ملف نشط"))
        }
        return try {
            GatewayClient.addRequest(
                title = request.title,
                profileId = profileId,
                note = request.notes.takeIf { it.isNotBlank() }
            )
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "submitContentRequest failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun submitContentReport(report: ContentReport): Result<Unit> = try {
        // بلاغ الرابط الوحيد الذي يُقبل بلا حساب: البوابة تتركه مجهولاً إن لم
        // يكن هناك رمز، وتنسبه لصاحبه إن كان. لا يُرسل uid من التطبيق أبداً
        GatewayClient.addReport(
            contentId = report.contentId,
            contentTitle = report.contentTitle,
            contentType = report.contentType,
            reportType = report.reportType,
            description = report.description,
            seasonNumber = report.seasonNumber,
            episodeNumber = report.episodeNumber,
            profileId = activeProfileId().ifBlank { null }
        )
        Result.success(Unit)
    } catch (e: Exception) {
        android.util.Log.e("ContentRepository", "submitContentReport failed: ${e.message}")
        Result.failure(e)
    }

    /**
     * بلاغ عن تعليق. النجاح يعني 200 من البوابة ورقم بلاغ؛ أي رمز آخر يرمي استثناء
     * فيصل إلى الشاشة كفشل، ولا تُعرض شاشة الشكر على بلاغ لم يُكتب.
     */
    suspend fun reportComment(commentId: String, reason: String): Result<Unit> {
        // جهاز أُغلق عليه الحساب وجلسته نجت لا يبلّغ باسم صاحبه السابق.
        if (AccountSession.isBlocked()) return Result.failure(IllegalStateException("signed-out"))
        return try {
            GatewayClient.reportComment(commentId = commentId, reason = reason)
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("ContentRepository", "reportComment failed: ${e.message}")
            Result.failure(e)
        }
    }

    fun isContentInWatchlistFlow(userId: String, profileId: String, contentId: String): Flow<Boolean> = callbackFlow {
        if (userId.isEmpty() || profileId.isEmpty() || contentId.isEmpty()) {
            trySend(false)
            close()
            return@callbackFlow
        }

        launch {
            val exists = try {
                profileWatchlist(userId, profileId).document(contentId).get().await().exists()
            } catch (e: Exception) {
                Diagnostics.error("read", "watchlist-doc: ${e.javaClass.name}: ${e.message}")
                false
            }
            trySend(exists)
            close()
        }
        awaitClose { }
    }
}

/**
 * عمل يصلح لملف طفل: موسوم للأطفال صراحة، أو ضمن تصنيفاتهم. نفس الشرط
 * الذي كان مكتوباً داخل getContentByCategoryFlow، مرفوعاً ليكون واحداً
 * يستخدمه كل مسار رسم.
 */
private fun Content.isKidsSafe(): Boolean =
    visibility == "kids" || categories.any { category ->
        com.cinematixapp.app.utils.SearchUtils.normalize(category).let { normalized ->
            normalized.contains("اطفال") || normalized.contains("انيميشن") || normalized.contains("كرتون")
        }
    }
