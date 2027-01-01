package com.cinematixapp.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * التنفيذ الحالي لواجهة ContentDataSource، وكل ما فيه يمر إلى ContentRepository
 * الذي يتحدث مع Firestore وSupabase.
 */
class FirestoreContentDataSource(
    private val repo: ContentRepository
) : ContentDataSource {

    override fun getContentFromCache(id: String): Content? = repo.getContentFromCache(id)

    override fun getContentByIdFromCache(id: String): Content? = repo.getContentByIdFromCache(id)

    override fun getEpisodesFromCache(seriesId: String): List<Episode>? = repo.getEpisodesFromCache(seriesId)

    override fun clearCache(keepSections: Boolean) { repo.clearCache(keepSections) }

    override suspend fun fetchPinnedDocumentFromServer(): PinnedDocument? = repo.fetchPinnedDocumentFromServer()

    override suspend fun fetchTop10DocumentFromServer(): Top10Document? = repo.fetchTop10DocumentFromServer()

    override suspend fun fetchHomeSectionsFromServer(pageLocation: String): List<HomeSection> = repo.fetchHomeSectionsFromServer(pageLocation)

    override suspend fun fetchContentItemsFromServer(ids: List<String>): List<Content>? = repo.fetchContentItemsFromServer(ids)

    override suspend fun fetchAllContentFromServer(): List<Content> = repo.fetchAllContentFromServer()

    override fun getAllContentForSearch(isAdmin: Boolean): Flow<DataWithMetadata<List<Content>>> = repo.getAllContentForSearch(isAdmin)

    override fun getAllActiveContentFlow(isAdmin: Boolean): Flow<DataWithMetadata<List<Content>>> = repo.getAllActiveContentFlow(isAdmin)

    override fun getHomeSectionsFlow(pageLocation: String, isAdmin: Boolean): Flow<DataWithMetadata<List<ResolvedCarousel>>> = repo.getHomeSectionsFlow(pageLocation, isAdmin)

    override fun resolveCarouselsLocally(
        pageKey: String,
        sections: List<HomeSection>,
        allContent: List<Content>,
        extras: Map<String, Content>
    ): List<ResolvedCarousel> = repo.resolveCarouselsLocally(pageKey, sections, allContent, extras)

    override suspend fun assemblePageSections(
        pageLocation: String,
        dynamicSections: List<HomeSection>,
        allContent: List<Content>,
        isAdmin: Boolean
    ): List<ResolvedCarousel> = repo.assemblePageSections(pageLocation, dynamicSections, allContent, isAdmin)

    override fun getContentByCategoryFlow(type: String?, categories: List<String>?, altType: String?, altCategory: String?, limit: Int, kidsMode: Boolean, sortBy: String?, isAdmin: Boolean): Flow<List<Content>> = repo.getContentByCategoryFlow(type, categories, altType, altCategory, limit, kidsMode, sortBy, isAdmin)

    override fun getFilteredContentFlow(
        type: String?,
        category: String?,
        searchQuery: String?,
        kidsMode: Boolean,
        ramadanMode: Boolean,
        isAdmin: Boolean,
        sourceType: String?,
        contentType: String?,
        selectedContentIds: List<String>?): Flow<List<Content>> = repo.getFilteredContentFlow(type, category, searchQuery, kidsMode, ramadanMode, isAdmin, sourceType, contentType, selectedContentIds)

    override fun getContentByIdFlow(id: String, isAdmin: Boolean): Flow<Content?> = repo.getContentByIdFlow(id, isAdmin)

    override fun getHeroContentFlow(pageKey: String, isAdmin: Boolean, requireEpisodic: Boolean?): Flow<DataWithMetadata<List<Content>>> = repo.getHeroContentFlow(pageKey, isAdmin, requireEpisodic)

    override fun getTop10Flow(pageKey: String, kidsMode: Boolean, isAdmin: Boolean): Flow<DataWithMetadata<List<Content>>> = repo.getTop10Flow(pageKey, kidsMode, isAdmin)

    override fun getStartupAdsFlow(): Flow<List<StartupAd>> = repo.getStartupAdsFlow()

    override fun getSiteSettingsFlow(): Flow<SiteSettings?> = repo.getSiteSettingsFlow()

    override fun getMaintenanceConfigFlow(): Flow<MaintenanceConfig?> = repo.getMaintenanceConfigFlow()

    override suspend fun fetchTop10Content(pageKey: String, kidsMode: Boolean, isAdmin: Boolean): List<Content> = repo.fetchTop10Content(pageKey, kidsMode, isAdmin)

    override suspend fun fetchContentById(id: String, isAdmin: Boolean): Content? = repo.fetchContentById(id, isAdmin)


    override suspend fun fetchEpisodeById(id: String, isAdmin: Boolean): Episode? = repo.fetchEpisodeById(id, isAdmin)
    override suspend fun fetchEmbeddedEpisodes(seriesId: String, isAdmin: Boolean): List<Episode>? =
        repo.fetchEmbeddedEpisodes(seriesId, isAdmin)

    override fun getEpisodesFlow(seriesId: String, isAdmin: Boolean): Flow<List<Episode>> = repo.getEpisodesFlow(seriesId, isAdmin)

    override fun getCommentsFlow(contentId: String): Flow<List<Comment>> = repo.getCommentsFlow(contentId)

    override suspend fun addComment(comment: NewComment, contentTitle: String): Result<Unit> = repo.addComment(comment, contentTitle)

    override suspend fun reportComment(commentId: String, reason: String): Result<Unit> =
        repo.reportComment(commentId, reason)

    override suspend fun sendNotification(notification: NewNotification): Result<Unit> = repo.sendNotification(notification)

    override suspend fun syncFcmToken(userId: String, token: String): Result<Unit> = repo.syncFcmToken(userId, token)

    override suspend fun deleteComment(commentId: String): Result<Unit> = repo.deleteComment(commentId)

    override suspend fun fetchPeopleByNames(names: List<String>): List<Person> = repo.fetchPeopleByNames(names)

    override fun getSimilarContentFlow(categories: List<String>, currentId: String, limit: Int, isAdmin: Boolean): Flow<List<Content>> = repo.getSimilarContentFlow(categories, currentId, limit, isAdmin)

    override suspend fun fetchAllActiveContent(isAdmin: Boolean): List<Content> = repo.fetchAllActiveContent(isAdmin)

    override suspend fun fetchSimilarContent(categories: List<String>, currentId: String, limit: Int, isAdmin: Boolean): List<Content>? = repo.fetchSimilarContent(categories, currentId, limit, isAdmin)

    override suspend fun fetchSimilarContentEnriched(categories: List<String>, currentId: String, isAdmin: Boolean): List<Content>? = repo.fetchSimilarContentEnriched(categories, currentId, isAdmin)

    override fun incrementViews(id: String) { repo.incrementViews(id) }

    override suspend fun toggleWatchlist(userId: String, profileId: String, content: Content): Result<Unit> =
        repo.toggleWatchlist(userId, profileId, content)

    override suspend fun addToWatchlist(userId: String, profileId: String, content: Content): Result<Unit> =
        repo.addToWatchlist(userId, profileId, content)

    override suspend fun removeFromWatchlist(userId: String, profileId: String, contentId: String): Result<Unit> =
        repo.removeFromWatchlist(userId, profileId, contentId)

    override fun getWatchlistFlow(
        userId: String,
        profileId: String,
        failOnError: Boolean
    ): Flow<List<Content>> = repo.getWatchlistFlow(userId, profileId, failOnError)

    override suspend fun migrateAccountWatchlistToProfile(userId: String, profileId: String): Int =
        repo.migrateAccountWatchlistToProfile(userId, profileId)

    override fun isContentInWatchlistFlow(userId: String, profileId: String, contentId: String): Flow<Boolean> =
        repo.isContentInWatchlistFlow(userId, profileId, contentId)

    override fun catalogStaleFlow(): StateFlow<Boolean> = repo.catalogStaleFlow()

    override fun sectionsStaleFlow(): StateFlow<Boolean> = repo.sectionsStaleFlow()

    override fun catalogFailedFlow(): StateFlow<Boolean> = repo.catalogFailedFlow()

    override fun catalogEmptyFlow(): StateFlow<Boolean> = repo.catalogEmptyFlow()

    override fun retryCatalog() = repo.retryCatalog()

    override fun setForeground(foreground: Boolean) = repo.setForeground(foreground)

    override suspend fun fetchUserProfile(uid: String): UserProfile? = repo.fetchUserProfile(uid)

    override suspend fun createUserProfile(uid: String, firstName: String, email: String): Boolean =
        repo.createUserProfile(uid, firstName, email)

    override suspend fun setSetupCompleted(uid: String, completed: Boolean): Boolean =
        repo.setSetupCompleted(uid, completed)

    override suspend fun updateUserProfile(
        uid: String,
        firstName: String,
        lastName: String,
        gender: String,
        birthYear: String,
        birthMonth: String,
        email: String
    ): Boolean = repo.updateUserProfile(uid, firstName, lastName, gender, birthYear, birthMonth, email)

    override suspend fun submitContentRequest(request: ContentRequest): Result<Unit> =
        repo.submitContentRequest(request)

    override suspend fun submitContentReport(report: ContentReport): Result<Unit> =
        repo.submitContentReport(report)
}
