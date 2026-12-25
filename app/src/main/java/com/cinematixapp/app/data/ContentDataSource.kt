package com.cinematixapp.app.data

import kotlinx.coroutines.flow.Flow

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

    fun clearCache()

    suspend fun fetchPinnedDocumentFromServer(): PinnedDocument?

    suspend fun fetchTop10DocumentFromServer(): Top10Document?

    suspend fun fetchHomeSectionsFromServer(pageLocation: String): List<HomeSection>

    suspend fun fetchContentItemsFromServer(ids: List<String>): List<Content>

    suspend fun fetchAllContentFromServer(): List<Content>

    fun getAllContentForSearch(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getAllActiveContentFlow(isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getHomeSectionsFlow(pageLocation: String, isAdmin: Boolean = false): Flow<DataWithMetadata<List<ResolvedCarousel>>>

    fun resolveCarouselsLocally(pageKey: String, sections: List<HomeSection>, allContent: List<Content>): List<ResolvedCarousel>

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

    fun getHeroContentFlow(pageKey: String, isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getTop10Flow(pageKey: String, kidsMode: Boolean = false, isAdmin: Boolean = false): Flow<DataWithMetadata<List<Content>>>

    fun getStartupAdsFlow(): Flow<List<StartupAd>>

    fun getSiteSettingsFlow(): Flow<SiteSettings?>

    fun getMaintenanceConfigFlow(): Flow<MaintenanceConfig?>

    suspend fun fetchTop10Content(pageKey: String = "home", kidsMode: Boolean = false, isAdmin: Boolean = false): List<Content>

    suspend fun fetchContentById(id: String, isAdmin: Boolean = false): Content?

    suspend fun fetchEpisodes(seriesId: String, isAdmin: Boolean = false): List<Episode>

    suspend fun fetchEpisodeById(id: String, isAdmin: Boolean = false): Episode?

    fun getEpisodesFlow(seriesId: String, isAdmin: Boolean = false): Flow<List<Episode>>

    fun getCommentsFlow(contentId: String): Flow<List<Comment>>

    suspend fun addComment(comment: NewComment): Result<Unit>

    suspend fun sendNotification(notification: NewNotification): Result<Unit>

    suspend fun syncFcmToken(userId: String, token: String): Result<Unit>

    suspend fun deleteComment(commentId: String): Result<Unit>

    suspend fun fetchPeopleByNames(names: List<String>): List<Person>

    fun getSimilarContentFlow(categories: List<String>, currentId: String, limit: Int = 12, isAdmin: Boolean = false): Flow<List<Content>>

    suspend fun fetchAllActiveContent(isAdmin: Boolean = false): List<Content>

    suspend fun fetchSimilarContent(categories: List<String>, currentId: String, limit: Int = 12, lastDocument: DocumentSnapshot? = null, isAdmin: Boolean = false): Pair<List<Content>, DocumentSnapshot?>

    suspend fun fetchSimilarContentEnriched(categories: List<String>, currentId: String, isAdmin: Boolean = false): List<Content>

    fun incrementViews(id: String)

    suspend fun toggleWatchlist(userId: String, content: Content): Result<Unit>

    fun getWatchlistFlow(userId: String): Flow<List<Content>>

    fun isContentInWatchlistFlow(userId: String, contentId: String): Flow<Boolean>
}
