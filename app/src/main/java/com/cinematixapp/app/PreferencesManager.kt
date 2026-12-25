package com.cinematixapp.app

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.UUID
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.PlaybackProgress
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cinematix_datastore")

// التعديل هنا: كلاس بسيط وآمن جداً لحفظ البيانات المعقدة في الكاش بدون أخطاء Gson
private data class SafeMyListItem(
    val id: String,
    val title: String,
    val poster: String,
    val type: String,
    val categories: List<String>
)

class PreferencesManager private constructor(private val context: Context) {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    @Volatile
    private var watchHistoryCache: List<PlaybackProgress>? = null

    @Volatile
    private var myListCache: List<Content>? = null

    private val _watchHistoryFlow = MutableStateFlow<List<PlaybackProgress>>(emptyList())
    val watchHistoryFlow: StateFlow<List<PlaybackProgress>> = _watchHistoryFlow.asStateFlow()

    private val _myListFlow = MutableStateFlow<List<Content>>(emptyList())
    val myListFlow: StateFlow<List<Content>> = _myListFlow.asStateFlow()

    private val _externalWatchedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    val externalWatchedIdsFlow: StateFlow<Set<String>> = _externalWatchedIdsFlow.asStateFlow()

    init {
        _watchHistoryFlow.value = getWatchHistory()
        _myListFlow.value = getMyList()
        _externalWatchedIdsFlow.value = getExternalWatchedIds()
    }

    companion object {
        private const val PREF_NAME = "cinematix_prefs"
        private const val KEY_KIDS_MODE_ACTIVE = "kids_mode_active"
        private const val KEY_PARENTAL_PIN = "parental_pin"
        private const val KEY_PARENTAL_PIN_HASH = "parental_pin_hash_v2"
        private const val KEY_PARENTAL_PIN_SALT = "parental_pin_salt_v2"
        private const val KEY_MY_LIST = "my_list_v1"
        private const val KEY_WATCH_HISTORY = "watch_history_v1"
        private const val KEY_LAST_CLEANUP_TIME = "last_cleanup_time"
        private const val KEY_SEEN_STARTUP_ADS = "seen_startup_ads_v1"
        private const val KEY_RECENT_SEARCHES = "recent_searches_v1"
        private const val KEY_DYNAMIC_COLORS_ENABLED = "dynamic_colors_enabled"
        private const val KEY_DYNAMIC_COLORS_USER_OVERRIDE = "dynamic_colors_user_override"
        private const val KEY_SERIES_SORT_PREFS = "series_sort_prefs_v1"
        private const val KEY_LAST_HOME_FETCH_TIME = "last_home_fetch_time_v1"
        private const val KEY_EXTERNAL_WATCHED_IDS = "external_watched_ids_v1"
        private const val KEY_LAST_CACHE_MAX_UPDATED_AT = "last_cache_max_updated_at_v1"
        private const val KEY_IS_FIRST_LAUNCH = "is_first_launch_v1"
        private const val KEY_LAST_WATCHLIST_UID = "last_watchlist_uid_v1"

        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_LAST_NAME = stringPreferencesKey("user_last_name")
        private val KEY_USER_AVATAR = stringPreferencesKey("user_avatar")
        private val KEY_USER_GENDER = stringPreferencesKey("user_gender")
        private val KEY_USER_BIRTH_YEAR = stringPreferencesKey("user_birth_year")
        private val KEY_USER_BIRTH_MONTH = stringPreferencesKey("user_birth_month")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_IS_ADMIN = stringPreferencesKey("user_is_admin")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")

        @Volatile
        private var instance: PreferencesManager? = null

        fun getInstance(context: Context): PreferencesManager {
            return instance ?: synchronized(this) {
                instance ?: PreferencesManager(context.applicationContext).also { instance = it }
            }
        }
    }

    // --- Kids Mode & PIN ---
    fun getContext(): Context = context

    fun isFirstLaunch(): Boolean {
        return sharedPreferences.getBoolean(KEY_IS_FIRST_LAUNCH, true)
    }

    fun setFirstLaunchCompleted(completed: Boolean = true) {
        sharedPreferences.edit().putBoolean(KEY_IS_FIRST_LAUNCH, !completed).apply()
    }

    fun setKidsModeActive(isActive: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_KIDS_MODE_ACTIVE, isActive).apply()
    }

    fun isKidsModeActive(): Boolean {
        return sharedPreferences.getBoolean(KEY_KIDS_MODE_ACTIVE, false)
    }

    /**
     * يُخزَّن الرمز كبصمة SHA-256 مع ملح عشوائي لكل جهاز، ولا يُخزَّن كنص صريح.
     */
    fun saveParentalPin(pin: String) {
        val salt = UUID.randomUUID().toString()
        sharedPreferences.edit()
            .putString(KEY_PARENTAL_PIN_SALT, salt)
            .putString(KEY_PARENTAL_PIN_HASH, hashPin(pin, salt))
            .remove(KEY_PARENTAL_PIN)
            .apply()
    }

    fun hasParentalPin(): Boolean =
        !sharedPreferences.getString(KEY_PARENTAL_PIN_HASH, null).isNullOrEmpty() ||
            !sharedPreferences.getString(KEY_PARENTAL_PIN, null).isNullOrEmpty()

    fun verifyParentalPin(pin: String): Boolean {
        val salt = sharedPreferences.getString(KEY_PARENTAL_PIN_SALT, null)
        val stored = sharedPreferences.getString(KEY_PARENTAL_PIN_HASH, null)
        if (!salt.isNullOrEmpty() && !stored.isNullOrEmpty()) {
            return MessageDigest.isEqual(
                hashPin(pin, salt).toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8)
            )
        }
        // ترحيل تلقائي من النسخة القديمة التي كانت تحفظ الرمز كنص صريح
        val legacy = sharedPreferences.getString(KEY_PARENTAL_PIN, null) ?: return false
        if (legacy == pin) {
            saveParentalPin(pin)
            return true
        }
        return false
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt.toByteArray(Charsets.UTF_8))
        return digest.digest(pin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun getLastCacheMaxUpdatedAt(): Long {
        return sharedPreferences.getLong(KEY_LAST_CACHE_MAX_UPDATED_AT, 0L)
    }

    fun saveLastCacheMaxUpdatedAt(timestamp: Long) {
        if (timestamp > 0L) {
            sharedPreferences.edit().putLong(KEY_LAST_CACHE_MAX_UPDATED_AT, timestamp).apply()
        }
    }

    // --- My List (Watchlist) ---
    @Synchronized
    fun getMyList(): List<Content> {
        myListCache?.let { return it }
        val json = sharedPreferences.getString(KEY_MY_LIST, null) ?: return emptyList()

        val list = try {
            // التعديل: محاولة قراءة الكاش باستخدام الكلاس الآمن الجديد الذي لا يسبب أخطاء
            val typeNew = object : TypeToken<List<SafeMyListItem>>() {}.type
            val savedList = gson.fromJson<List<SafeMyListItem>>(json, typeNew) ?: emptyList()

            // إعادة بناء كلاس المحتوى (Content) من الكلاس الآمن
            savedList.map {
                Content(
                    id = it.id,
                    title = it.title,
                    poster = it.poster,
                    type = it.type,
                    categories = it.categories
                )
            }
        } catch (e: Exception) {
            try {
                // توافق مع الإصدارات السابقة إذا كان الكاش القديم المعطوب لا يزال متواجداً
                val typeOld = object : TypeToken<List<Content>>() {}.type
                gson.fromJson<List<Content>>(json, typeOld) ?: emptyList()
            } catch (ex: Exception) {
                emptyList()
            }
        }

        myListCache = list
        return list
    }

    @Synchronized
    fun addToMyList(content: Content) {
        val currentList = getMyList().toMutableList()
        if (currentList.none { it.safeId == content.safeId }) {
            val minimalContent = content.toMyListContent()
            currentList.add(0, minimalContent)
            saveMyList(currentList)
        }
    }

    @Synchronized
    fun removeFromMyList(contentId: String) {
        val currentList = getMyList().toMutableList()
        val removed = currentList.removeAll { it.safeId == contentId }
        if (removed) {
            saveMyList(currentList)
        }
    }

    @Synchronized
    fun isInMyList(contentId: String): Boolean {
        return getMyList().any { it.safeId == contentId }
    }

    /**
     * آخر uid سُجّل به الدخول على هذا الجهاز. أساس قاعدة الهجرة: إن كان فارغاً
     * فهذه أول مرة يُسجَّل فيها دخول هنا، وتُرفع قائمة الجهاز مرة واحدة.
     */
    var lastWatchlistUid: String?
        get() = sharedPreferences.getString(KEY_LAST_WATCHLIST_UID, null)
        set(value) {
            sharedPreferences.edit().putString(KEY_LAST_WATCHLIST_UID, value).apply()
        }

    /** استبدال القائمة المحلية كاملة (هجرة من الحساب أو إليه). */
    @Synchronized
    fun replaceMyList(list: List<Content>) {
        saveMyList(list)
    }

    /**
     * خروج: لا يبقى على الجهاز معرّف ضيف ولا صفة أدمن ولا قائمة مستخدم سابق.
     * الاسم والصورة يبقيان لأنهما ملف الجهاز لا ملف الحساب.
     */
    suspend fun clearAccountState() {
        context.dataStore.edit { preferences ->
            preferences.remove(KEY_USER_ID)
            preferences.remove(KEY_USER_IS_ADMIN)
        }
        replaceMyList(emptyList())
        lastWatchlistUid = null
    }

    @Synchronized
    private fun saveMyList(list: List<Content>) {
        myListCache = list
        _myListFlow.value = list

        // التعديل: تحويل المحتوى إلى الكلاس الآمن جداً قبل حفظه في الكاش لضمان عدم التلف
        val safeListToCache = list.map {
            SafeMyListItem(
                id = it.safeId,
                title = it.title,
                poster = it.poster,
                type = it.type,
                categories = it.categories
            )
        }

        val json = gson.toJson(safeListToCache)
        sharedPreferences.edit().putString(KEY_MY_LIST, json).commit()
    }

    // --- Continue Watching (Watch History) ---
    @Synchronized
    fun getWatchHistory(): List<PlaybackProgress> {
        watchHistoryCache?.let { return it }
        val json = sharedPreferences.getString(KEY_WATCH_HISTORY, null) ?: return emptyList()
        val type = object : TypeToken<List<PlaybackProgress>>() {}.type
        val history = try {
            gson.fromJson<List<PlaybackProgress>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        val sorted = history.sortedByDescending { it.timestamp }
        watchHistoryCache = sorted
        return sorted
    }

    @Synchronized
    fun savePlaybackProgress(progress: PlaybackProgress) {
        val currentHistory = getWatchHistory().toMutableList()

        currentHistory.removeAll { it.contentId == progress.contentId }
        currentHistory.add(0, progress)

        val limitedHistory = currentHistory.take(50)

        watchHistoryCache = limitedHistory
        _watchHistoryFlow.value = limitedHistory
        saveWatchHistory(limitedHistory)
    }

    fun getProgressForContent(contentId: String): PlaybackProgress? {
        return getWatchHistory().find { it.contentId == contentId }
    }

    @Synchronized
    fun removeFromWatchHistory(contentId: String) {
        val currentHistory = getWatchHistory().toMutableList()
        if (currentHistory.removeAll { it.contentId == contentId }) {
            watchHistoryCache = currentHistory
            _watchHistoryFlow.value = currentHistory
            saveWatchHistory(currentHistory)
        }
    }

    fun hasProgressForSeries(seriesTitle: String): Boolean {
        return getWatchHistory().any {
            it.type == "episode" && it.title.contains(seriesTitle, ignoreCase = true)
        }
    }

    fun getLatestProgressForSeries(seriesTitle: String): PlaybackProgress? {
        return getWatchHistory().find {
            it.type == "episode" && it.title.contains(seriesTitle, ignoreCase = true)
        }
    }

    fun getLatestProgressForSeriesById(seriesId: String): PlaybackProgress? {
        return getWatchHistory().find { it.seriesId == seriesId && it.type == "episode" }
    }

    @Synchronized
    private fun saveWatchHistory(history: List<PlaybackProgress>) {
        val json = gson.toJson(history)
        sharedPreferences.edit().putString(KEY_WATCH_HISTORY, json).commit()
    }

    // --- External Watched Registry (Silent) ---
    @Synchronized
    fun getExternalWatchedIds(): Set<String> {
        return sharedPreferences.getStringSet(KEY_EXTERNAL_WATCHED_IDS, emptySet()) ?: emptySet()
    }

    @Synchronized
    fun addExternalWatchedId(contentId: String) {
        if (contentId.isEmpty()) return
        val current = getExternalWatchedIds().toMutableSet()
        if (current.add(contentId)) {
            sharedPreferences.edit().putStringSet(KEY_EXTERNAL_WATCHED_IDS, current).apply()
            _externalWatchedIdsFlow.value = current
        }
    }

    // --- Recent Searches ---
    fun getRecentSearches(): List<String> {
        val json = sharedPreferences.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        val type = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(json, type)
    }

    fun saveRecentSearch(query: String) {
        if (query.trim().isEmpty()) return
        val current = getRecentSearches().toMutableList()
        current.remove(query)
        current.add(0, query)
        val limited = current.take(15)
        sharedPreferences.edit().putString(KEY_RECENT_SEARCHES, gson.toJson(limited)).apply()
    }

    fun removeRecentSearch(query: String) {
        val current = getRecentSearches().toMutableList()
        if (current.remove(query)) {
            sharedPreferences.edit().putString(KEY_RECENT_SEARCHES, gson.toJson(current)).apply()
        }
    }

    fun clearRecentSearches() {
        sharedPreferences.edit().remove(KEY_RECENT_SEARCHES).apply()
    }

    // --- Settings ---
    fun setDynamicColorsEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_DYNAMIC_COLORS_ENABLED, enabled).apply()
    }

    fun setDynamicColorsEnabledByUser(enabled: Boolean) {
        sharedPreferences.edit()
            .putBoolean(KEY_DYNAMIC_COLORS_ENABLED, enabled)
            .putBoolean(KEY_DYNAMIC_COLORS_USER_OVERRIDE, true)
            .apply()
    }

    fun isDynamicColorsEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_DYNAMIC_COLORS_ENABLED, true)
    }

    fun isDynamicColorsUserOverride(): Boolean {
        return sharedPreferences.getBoolean(KEY_DYNAMIC_COLORS_USER_OVERRIDE, false)
    }

    // --- Startup Ads ---
    fun getSeenStartupAds(): Set<String> {
        val json = sharedPreferences.getString(KEY_SEEN_STARTUP_ADS, null) ?: return emptySet()
        val type = object : TypeToken<Set<String>>() {}.type
        return try {
            gson.fromJson(json, type)
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun markStartupAdAsSeen(adId: String) {
        val currentSeen = getSeenStartupAds().toMutableSet()
        if (currentSeen.add(adId)) {
            val json = gson.toJson(currentSeen)
            sharedPreferences.edit().putString(KEY_SEEN_STARTUP_ADS, json).apply()
        }
    }

    // --- Automatic Cleanup (Every 7 Days) ---
    fun performPeriodicCleanup() {
        val currentTime = System.currentTimeMillis()
        val lastCleanup = sharedPreferences.getLong(KEY_LAST_CLEANUP_TIME, 0L)
        val sevenDaysInMillis = 7 * 24 * 60 * 60 * 1000L

        if (lastCleanup == 0L || currentTime - lastCleanup >= sevenDaysInMillis) {

            try {
                val coilCache = context.cacheDir.resolve("image_cache")
                if (coilCache.exists()) {
                    coilCache.deleteRecursively()
                }
            } catch (e: Exception) {
                // Ignore errors during cache deletion
            }

            sharedPreferences.edit().putLong(KEY_LAST_CLEANUP_TIME, currentTime).apply()
        }
    }

    // --- User Profile (DataStore) ---
    val userNameFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_NAME]
        }

    val userLastNameFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_LAST_NAME]
        }

    val userAvatarFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_AVATAR]
        }

    val userGenderFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_GENDER]
        }

    val userBirthYearFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_BIRTH_YEAR]
        }

    val userBirthMonthFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_BIRTH_MONTH]
        }

    val userEmailFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_EMAIL]
        }

    val userIdFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_ID]
        }

    val isAdminFlow: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_IS_ADMIN]?.toBoolean() ?: false
        }

    val fcmTokenFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_FCM_TOKEN]
        }

    suspend fun saveUserName(name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_NAME] = name
        }
    }

    suspend fun saveUserLastName(name: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_LAST_NAME] = name
        }
    }

    suspend fun saveUserAvatar(url: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_AVATAR] = url
        }
    }

    suspend fun saveUserGender(gender: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_GENDER] = gender
        }
    }

    suspend fun saveUserBirthYear(year: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_BIRTH_YEAR] = year
        }
    }

    suspend fun saveUserBirthMonth(month: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_BIRTH_MONTH] = month
        }
    }

    suspend fun saveUserEmail(email: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_EMAIL] = email
        }
    }

    suspend fun saveUserId(userId: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_ID] = userId
        }
    }

    suspend fun saveAdminStatus(isAdmin: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_IS_ADMIN] = isAdmin.toString()
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FCM_TOKEN] = token
        }
    }

    // --- Series Sort Preferences ---

    private fun getSortPreferences(): MutableMap<String, Long> {
        val json = sharedPreferences.getString(KEY_SERIES_SORT_PREFS, null) ?: return mutableMapOf()
        val type = object : TypeToken<MutableMap<String, Long>>() {}.type
        return try {
            gson.fromJson(json, type) ?: mutableMapOf()
        } catch (e: Exception) {
            mutableMapOf()
        }
    }

    private fun saveSortPreferences(prefs: Map<String, Long>) {
        val json = gson.toJson(prefs)
        sharedPreferences.edit().putString(KEY_SERIES_SORT_PREFS, json).apply()
    }

    fun saveSeriesSortOrder(seriesId: String, sortOrder: String) {
        val prefs = getSortPreferences()
        val currentTime = System.currentTimeMillis()

        if (sortOrder == "DESC") {
            prefs[seriesId] = currentTime
        } else {
            prefs.remove(seriesId)
        }

        val sevenDaysInMillis = 7 * 24 * 60 * 60 * 1000L
        val cleanedPrefs = prefs.filterValues { timestamp ->
            (currentTime - timestamp) < sevenDaysInMillis
        }.toMutableMap()

        saveSortPreferences(cleanedPrefs)
    }

    fun getSeriesSortOrder(seriesId: String): String {
        val prefs = getSortPreferences()
        val timestamp = prefs[seriesId]

        if (timestamp != null) {
            val currentTime = System.currentTimeMillis()
            val sevenDaysInMillis = 7 * 24 * 60 * 60 * 1000L

            if ((currentTime - timestamp) < sevenDaysInMillis) {
                return "DESC"
            } else {
                prefs.remove(seriesId)
                saveSortPreferences(prefs)
                return "ASC"
            }
        }

        return "ASC"
    }

    // --- Home Content Caching ---
    fun getLastHomeFetchTime(): Long {
        return sharedPreferences.getLong(KEY_LAST_HOME_FETCH_TIME, 0L)
    }

    fun saveLastHomeFetchTime(time: Long) {
        sharedPreferences.edit().putLong(KEY_LAST_HOME_FETCH_TIME, time).apply()
    }
}