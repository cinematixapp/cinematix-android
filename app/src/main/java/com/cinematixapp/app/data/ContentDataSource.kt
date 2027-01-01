package com.cinematixapp.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** ملف المستخدم كما تحتاجه الواجهة، بلا أي نوع من أنواع قاعدة البيانات. */
data class UserProfile(
    val uid: String,
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val isAdmin: Boolean = false,
    val userName: String = "",
    /** false = التوجيه لم يكتمل بعد. الغياب يُقرأ مكتملاً: حساب قديم بلا الحقل. */
    val setupCompleted: Boolean = true
) {
    // نفس سلوك الشاشة السابق: الاسم الكامل، وإلا اسم المستخدم، وإلا "مستخدم"
    val displayName: String
        // الاسم الافتراضي يُخزَّن ويُقارن لاحقاً، فيبقى عربياً كقيمة بيانات
        get() = "$firstName $lastName".trim().ifEmpty { userName.ifEmpty { "مستخدم" } }
}

/** طلب إضافة عمل، بلا أي نوع من أنواع قاعدة البيانات. */
data class ContentRequest(
    val title: String,
    val type: String,
    val notes: String,
    val userName: String,
    val userId: String? = null,
    val userEmail: String? = null
)

/** بلاغ عن مشكلة في عمل أو حلقة، بلا أي نوع من أنواع قاعدة البيانات. */
data class ContentReport(
    val contentId: String,
    val contentTitle: String,
    val contentType: String,
    val reportType: String,
    val description: String,
    val userId: String? = null,
    val userEmail: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null
)

/**
 * كل قراءة وكتابة في بيانات التطبيق تمر من هنا.
 *
 * الشاشات وViewModels تتحدث مع هذه الواجهة فقط، ولا تعرف Firestore ولا Supabase.
 * التنفيذ الحالي هو FirestoreContentDataSource، وتبديل قاعدة البيانات لاحقاً يعنى
 * كتابة تنفيذ جديد لهذه الواجهة وربطه في DataSource، بدون لمس أي شاشة.
 */
interface ContentDataSource {

    fun getContentFromCache(id: String): Content?

    fun getContentByIdFromCache(id: String): Content?

    fun getEpisodesFromCache(seriesId: String): List<Episode>?

    // keepSections: المسح العادي يرمي كل شيء، والريفريش يبقي صفوف اللوحة
    // حتى تصل الجديدة — وإلا نشرت الصفحة صفوفاً قياسية ثم استبدلتها
    fun clearCache(keepSections: Boolean = false)

    suspend fun fetchPinnedDocumentFromServer(): PinnedDocument?

    suspend fun fetchTop10DocumentFromServer(): Top10Document?

    suspend fun fetchHomeSectionsFromServer(pageLocation: String): List<HomeSection>

    /** null يعني أن القراءة فشلت، وقائمة فارغة تعني أنه لا يوجد شيء فعلاً */
    suspend fun fetchContentItemsFromServer(ids: List<String>): List<Content>?

    suspend fun fetchAllContentFromServer(): List<Content>

    fun getAllContentForSearch(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getAllActiveContentFlow(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getHomeSectionsFlow(pageLocation: String, isAdmin: Boolean = false): Flow<DataWithMetadata<List<ResolvedCarousel>>>

    /**
     * [extras] تحمل المستندات الكاملة التي جُلبت لمعرّفات بلا كارت (قاعدة ج)،
     * فلا يسقط صف يدوي لأن كارت لم يكن قد وُلد بعد.
     */
    fun resolveCarouselsLocally(
        pageKey: String,
        sections: List<HomeSection>,
        allContent: List<Content>,
        extras: Map<String, Content> = emptyMap()
    ): List<ResolvedCarousel>

    /**
     * تركيب صفحة كاملة: صفوف البانل المرئية + الصفوف القياسية المدمجة، مرتّبة
     * ثم محلولة. مسار واحد يمنع أن ينشر مسارُ الريفريش مجموعةً ناقصة.
     */
    suspend fun assemblePageSections(
        pageLocation: String,
        dynamicSections: List<HomeSection>,
        allContent: List<Content>,
        isAdmin: Boolean = false
    ): List<ResolvedCarousel>

    fun getContentByCategoryFlow(type: String? = null, categories: List<String>? = null, altType: String? = null, altCategory: String? = null, limit: Int = 10, kidsMode: Boolean = false, sortBy: String? = null, isAdmin: Boolean = false): Flow<List<Content>>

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
    ): Flow<List<Content>>

    fun getContentByIdFlow(id: String, isAdmin: Boolean = false): Flow<Content?>

    fun getHeroContentFlow(pageKey: String, isAdmin: Boolean = false, requireEpisodic: Boolean? = null): Flow<DataWithMetadata<List<Content>>>

    fun getTop10Flow(pageKey: String, kidsMode: Boolean = false, isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getStartupAdsFlow(): Flow<List<StartupAd>>

    fun getSiteSettingsFlow(): Flow<SiteSettings?>

    fun getMaintenanceConfigFlow(): Flow<MaintenanceConfig?>

    suspend fun fetchTop10Content(pageKey: String = "home", kidsMode: Boolean = false, isAdmin: Boolean = false): List<Content>

    suspend fun fetchContentById(id: String, isAdmin: Boolean = false): Content?


    suspend fun fetchEpisodeById(id: String, isAdmin: Boolean = false): Episode?

    /**
     * حلقات عمل، كما هي في صفّه: seasons[].episodes[]. نقطة القراءة الوحيدة
     * التي يبني عليها المشغّل قرار «أي حلقة تُشغَّل».
     */
    suspend fun fetchEmbeddedEpisodes(seriesId: String, isAdmin: Boolean = false): List<Episode>?

    fun getEpisodesFlow(seriesId: String, isAdmin: Boolean = false): Flow<List<Episode>>

    fun getCommentsFlow(contentId: String): Flow<List<Comment>>

    suspend fun addComment(comment: NewComment, contentTitle: String = ""): Result<Unit>

    suspend fun sendNotification(notification: NewNotification): Result<Unit>

    suspend fun syncFcmToken(userId: String, token: String): Result<Unit>

    suspend fun deleteComment(commentId: String): Result<Unit>

    suspend fun fetchPeopleByNames(names: List<String>): List<Person>

    fun getSimilarContentFlow(categories: List<String>, currentId: String, limit: Int = 12, isAdmin: Boolean = false): Flow<List<Content>>

    suspend fun fetchAllActiveContent(isAdmin: Boolean = false): List<Content>

    /** null يعني أن القراءة فشلت، وقائمة فارغة تعني أنه لا يوجد مشابه فعلاً */
    suspend fun fetchSimilarContent(categories: List<String>, currentId: String, limit: Int = 12, isAdmin: Boolean = false): List<Content>?

    suspend fun fetchSimilarContentEnriched(categories: List<String>, currentId: String, isAdmin: Boolean = false): List<Content>?

    fun incrementViews(id: String)

    suspend fun toggleWatchlist(userId: String, profileId: String, content: Content): Result<Unit>

    /**
     * إضافة صريحة لا "قلب": من يكتب يعرف الحالة المطلوبة، وحالة الحساب قد تكون
     * مختلفة عن المحلية بعد تسجيل دخول جديد، فـ"القلب" يعكس النتيجة.
     */
    suspend fun addToWatchlist(userId: String, profileId: String, content: Content): Result<Unit>

    suspend fun removeFromWatchlist(userId: String, profileId: String, contentId: String): Result<Unit>

    fun getWatchlistFlow(
        userId: String,
        profileId: String,
        failOnError: Boolean = false
    ): Flow<List<Content>>

    /** مرة واحدة عند الترقية: قائمة الحساب القديمة تُنسخ إلى قائمة الملف النشط. */
    suspend fun migrateAccountWatchlistToProfile(userId: String, profileId: String): Int

    fun isContentInWatchlistFlow(userId: String, profileId: String, contentId: String): Flow<Boolean>

    // ---- المستخدم والطلبات والبلاغات: كلها خلف الواجهة، بلا Firestore ----

    /**
     * true عندما يكون الكتالوج معروضاً من القرص بلا مستمع حي: البيانات تظهر
     * ولا تتحدث. الواجهة تعرضها كتنبيه بدل أن تصمت.
     */
    fun catalogStaleFlow(): StateFlow<Boolean>

    /** هل صفوف البانل المعروضة غير متحقّقة من رقم الخادم؟ */
    fun sectionsStaleFlow(): StateFlow<Boolean>

    /**
     * true بعد فشل قراءة الكتالوج بلا نسخة على القرص: الشاشة تعرض حالة فشل
     * بزر إعادة محاولة، لا هيكلاً عظمياً أبدياً.
     */
    fun catalogFailedFlow(): StateFlow<Boolean>

    /** true حين تنجح القراءة وتعود فارغة: «لا محتوى» لا «خطأ». */
    fun catalogEmptyFlow(): StateFlow<Boolean>

    /** إعادة محاولة جلب الكتالوج بعد فشل، من غير مسح ما هو معروض. */
    fun retryCatalog()

    /** مقدمة/خلفية التطبيق: يوقف الاستطلاع الدوري في الخلفية ويعيده في المقدمة. */
    fun setForeground(foreground: Boolean)

    /**
     * يعيد null فقط عندما لا تكون وثيقة المستخدم موجودة.
     * فشل القراءة (صلاحيات، نوع حقل، شبكة) يُرمى كما هو ولا يُترجم إلى null،
     * لأن المستدعي يفرّق بين «غائبة» و«تعذّرت قراءتها» وبينهما فرق في الكتابة.
     */
    suspend fun fetchUserProfile(uid: String): UserProfile?

    suspend fun createUserProfile(uid: String, firstName: String, email: String): Boolean

    suspend fun setSetupCompleted(uid: String, completed: Boolean): Boolean

    suspend fun updateUserProfile(
        uid: String,
        firstName: String,
        lastName: String,
        gender: String,
        birthYear: String,
        birthMonth: String,
        email: String
    ): Boolean

    suspend fun submitContentRequest(request: ContentRequest): Result<Unit>

    suspend fun submitContentReport(report: ContentReport): Result<Unit>

    /**
     * بلاغ عن تعليق: معرّف التعليق ومعرّف السبب فقط. البوابة تقرأ صاحب التعليق
     * والعمل الذي يقع تحته من الصفّ، فلا يرسل العميل واحداً منهما.
     */
    suspend fun reportComment(commentId: String, reason: String): Result<Unit>
}
