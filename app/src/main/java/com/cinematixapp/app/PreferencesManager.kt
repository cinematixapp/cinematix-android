package com.cinematixapp.app

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.util.UUID
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.data.ViewingProfile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

    /**
     * معرّف الملف النشط. فارغ = لا ملف على هذا الجهاز بعد، فتُقرأ المفاتيح
     * القديمة بلا لاحقة كما كانت قبل الملفات. أول ملف يُنشأ يستحوذ عليها.
     */
    @Volatile
    private var activeProfileIdValue: String = ""

    /** uid الحساب الحالي. رمز الأبوين مربوط به، لا بالملف. */
    @Volatile
    private var accountIdValue: String = ""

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
        // قبل بناء الكاشين: مفتاح كل مخزن يخصّ الشخص يعتمد على الملف النشط
        activeProfileIdValue = sharedPreferences.getString(KEY_ACTIVE_PROFILE, "") ?: ""
        accountIdValue = sharedPreferences.getString(KEY_ACCOUNT_ID, "") ?: ""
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
        private const val KEY_VIEWING_PROFILES = "viewing_profiles_v1"
        private const val KEY_ACTIVE_PROFILE = "active_profile_id_v1"
        private const val KEY_KNOWN_UIDS = "known_account_uids_v1"
        private const val KEY_ACCOUNT_ID = "account_id_v1"
        private const val KEY_PROFILE_EVER = "profile_ever_v1"

        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_USER_LAST_NAME = stringPreferencesKey("user_last_name")
        private val KEY_USER_AVATAR = stringPreferencesKey("user_avatar")
        private const val KEY_KIDS_SEEDED_FOR = "kids_profile_seeded_for"
        private val KEY_USER_GENDER = stringPreferencesKey("user_gender")
        private val KEY_USER_AGE_RANGE = stringPreferencesKey("user_age_range")
        private val KEY_SERIES_GENRES = stringPreferencesKey("user_series_genres")
        private val KEY_FILM_GENRES = stringPreferencesKey("user_film_genres")
        private val KEY_FAVOURITE_WORKS = stringPreferencesKey("user_favourite_works")
        private val KEY_PROFILE_PENDING = stringPreferencesKey("profile_pending_uids")
        private val KEY_SITE_PROFILES_UNREADABLE = booleanPreferencesKey("site_profiles_unreadable")
        private val KEY_HAS_CHILDREN = stringPreferencesKey("user_has_children")
        private val KEY_USER_BIRTH_YEAR = stringPreferencesKey("user_birth_year")
        private val KEY_USER_BIRTH_MONTH = stringPreferencesKey("user_birth_month")
        private val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_USER_IS_ADMIN = stringPreferencesKey("user_is_admin")
        private val KEY_FCM_TOKEN = stringPreferencesKey("fcm_token")
        // علامة الخروج: تُكتب عند الخروج وتُقرأ قبل أي resolve عند الإقلاع.
        // بلا تخزين، الحاجز في AccountSession يعيش حياة العملية فقط، والحالة
        // التي يعالجها — جلسة نجت من انهيار — يعقبها إقلاع بالضرورة.
        private val KEY_SIGNED_OUT = booleanPreferencesKey("signed_out_marker")
        // خروج لم تكتمل تصفيته على الخادم: يُعاد عند أول اتصال
        private val KEY_SIGNOUT_CLEANUP = booleanPreferencesKey("signout_cleanup_pending")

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
        sharedPreferences.edit()
            .putBoolean(profileScopedKey(KEY_KIDS_MODE_ACTIVE), isActive)
            .apply()
    }

    fun isKidsModeActive(): Boolean {
        return sharedPreferences.getBoolean(profileScopedKey(KEY_KIDS_MODE_ACTIVE), false)
    }

    /**
     * يُخزَّن الرمز كبصمة SHA-256 مع ملح عشوائي لكل جهاز، ولا يُخزَّن كنص صريح.
     */
    fun saveParentalPin(pin: String) {
        val salt = UUID.randomUUID().toString()
        sharedPreferences.edit()
            .putString(accountScopedKey(KEY_PARENTAL_PIN_SALT), salt)
            .putString(accountScopedKey(KEY_PARENTAL_PIN_HASH), hashPin(pin, salt))
            .remove(accountScopedKey(KEY_PARENTAL_PIN))
            .apply()
    }

    fun hasParentalPin(): Boolean =
        !parentalPinValue(KEY_PARENTAL_PIN_HASH).isNullOrEmpty() ||
            !parentalPinValue(KEY_PARENTAL_PIN).isNullOrEmpty()

    fun verifyParentalPin(pin: String): Boolean {
        val salt = parentalPinValue(KEY_PARENTAL_PIN_SALT)
        val stored = parentalPinValue(KEY_PARENTAL_PIN_HASH)
        if (!salt.isNullOrEmpty() && !stored.isNullOrEmpty()) {
            return MessageDigest.isEqual(
                hashPin(pin, salt).toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8)
            )
        }
        // ترحيل تلقائي من النسخة القديمة التي كانت تحفظ الرمز كنص صريح
        val legacy = parentalPinValue(KEY_PARENTAL_PIN) ?: return false
        if (legacy == pin) {
            saveParentalPin(pin)
            return true
        }
        return false
    }

    // --- رمز الخروج من ملف طفل (اختياري، لكل ملف على حدة) ---
    // ملف الطفل قد يحمل رمزاً خاصاً به يمنع الخروج منه، منفصل عن رمز الوضع
    // الآمن. اختياري: ملف بلا رمز يعمل كما هو.

    fun saveProfileExitPin(profileId: String, pin: String) {
        val salt = UUID.randomUUID().toString()
        sharedPreferences.edit()
            .putString(exitPinKey(profileId, KEY_PARENTAL_PIN_SALT), salt)
            .putString(exitPinKey(profileId, KEY_PARENTAL_PIN_HASH), hashPin(pin, salt))
            .apply()
    }

    fun clearProfileExitPin(profileId: String) {
        sharedPreferences.edit()
            .remove(exitPinKey(profileId, KEY_PARENTAL_PIN_SALT))
            .remove(exitPinKey(profileId, KEY_PARENTAL_PIN_HASH))
            .apply()
    }

    fun hasProfileExitPin(profileId: String): Boolean =
        !sharedPreferences.getString(exitPinKey(profileId, KEY_PARENTAL_PIN_HASH), null).isNullOrEmpty()

    fun verifyProfileExitPin(profileId: String, pin: String): Boolean {
        val salt = sharedPreferences.getString(exitPinKey(profileId, KEY_PARENTAL_PIN_SALT), null) ?: return false
        val stored = sharedPreferences.getString(exitPinKey(profileId, KEY_PARENTAL_PIN_HASH), null) ?: return false
        return MessageDigest.isEqual(
            hashPin(pin, salt).toByteArray(Charsets.UTF_8),
            stored.toByteArray(Charsets.UTF_8)
        )
    }

    private fun exitPinKey(profileId: String, base: String) = "${base}__profile__$profileId"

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
        val json = sharedPreferences.getString(profileScopedKey(KEY_MY_LIST), null) ?: return emptyList()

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

    // --- ملفات المشاهدة ---
    // لا علاقة لهذه الملفات بجدول `profiles` في Supabase: ذاك مفتاحه uid الحساب
    // ويحمل رمز FCM وحده. هذه ملفات مشاهدة داخل الحساب الواحد، وتُكتب في
    // users_data/{uid}/profiles/{pid} في Firestore.

    fun activeProfileId(): String = activeProfileIdValue

    fun accountId(): String = accountIdValue

    fun setAccountId(uid: String) {
        if (uid.isEmpty() || uid == accountIdValue) return
        accountIdValue = uid
        sharedPreferences.edit().putString(KEY_ACCOUNT_ID, uid).apply()
    }

    /**
     * رمز الأبوين على مستوى الحساب لا الملف: رمز واحد للبيت. مع مفتاح لكل ملف
     * كان الرمز يُكتب في ملف ولي الأمر ويُقرأ في ملف الطفل — فلا يُسأل أحد.
     */
    fun accountScopedKey(base: String): String =
        if (accountIdValue.isEmpty()) base else "${base}__acct_$accountIdValue"

    /**
     * قراءة الرمز من مكانه الحسابي، وإن لم يوجد يُتبنّى من مكانه القديم مرة
     * واحدة (مفتاح الملف أولاً ثم المفتاح غير المُلحق) ويُكتب في مكانه الجديد.
     */
    private fun parentalPinValue(base: String): String? {
        val key = accountScopedKey(base)
        sharedPreferences.getString(key, null)?.let { if (it.isNotEmpty()) return it }
        val candidates = listOf("${base}__$activeProfileIdValue", base) +
            getProfiles().map { "${base}__${it.id}" }
        for (candidate in candidates) {
            val found = sharedPreferences.getString(candidate, null)
            if (!found.isNullOrEmpty()) {
                sharedPreferences.edit().putString(key, found).apply()
                return found
            }
        }
        return null
    }

    /**
     * كل مخزن يخصّ الشخص — القائمة، السجل، رمز الأبوين، وضع الأطفال — يحمل
     * معرّف الملف في مفتاحه. بلا هذا يشترك ملفان على جهاز واحد في السجل والرمز،
     * وهو الكسر الذي وصفه التدقيق: الحساب الثاني يرث تاريخ الأول.
     */
    fun profileScopedKey(base: String): String =
        if (activeProfileIdValue.isEmpty()) base else "${base}__$activeProfileIdValue"

    fun getProfiles(): List<ViewingProfile> {
        val json = sharedPreferences.getString(KEY_VIEWING_PROFILES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<ViewingProfile>>() {}.type
            gson.fromJson<List<ViewingProfile>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveProfiles(profiles: List<ViewingProfile>) {
        val json = gson.toJson(profiles)
        val editor = sharedPreferences.edit().putString(KEY_VIEWING_PROFILES, json)
        // أثر دائم: إن كان لهذا الجهاز ملف يوماً فلا يُعاد إنشاء ملف جهازي
        // محذوف عند كل إقلاع بقائمة فارغة
        if (profiles.isNotEmpty()) editor.putBoolean(KEY_PROFILE_EVER, true)
        editor.apply()
    }

    fun hasEverHadProfile(): Boolean = sharedPreferences.getBoolean(KEY_PROFILE_EVER, false)

    /**
     * لأي حساب زُرع ملف الأطفال التلقائي. مرة واحدة لكل حساب: من حذفه بيده
     * لا يعود إليه في كل إقلاع.
     */
    fun kidsProfileSeededFor(): String =
        sharedPreferences.getString(KEY_KIDS_SEEDED_FOR, "").orEmpty()

    fun setKidsProfileSeededFor(uid: String) {
        sharedPreferences.edit().putString(KEY_KIDS_SEEDED_FOR, uid).apply()
    }

    /**
     * تفعيل ملف: المعرّف أولاً لأن كل مفتاح يخصّ الشخص يتغيّر معه، ثم يُسقط
     * الكاشان ويُعاد بناؤهما من مفتاح الملف الجديد — وإلا بقي سجل الملف السابق
     * معروضاً على الملف الجديد.
     */
    @Synchronized
    /**
     * نقل مخازن ملف إلى معرّف آخر: ترقية ملف الجهاز إلى ملف حساب تحمل نفس
     * السجل والقائمة، بلا فقدان شيء عند التسجيل.
     */
    fun moveProfileStores(fromId: String, toId: String) {
        if (fromId.isEmpty() || toId.isEmpty() || fromId == toId) return
        val editor = sharedPreferences.edit()
        listOf(KEY_MY_LIST, KEY_WATCH_HISTORY, KEY_EXTERNAL_WATCHED_IDS).forEach { base ->
            val from = "${base}__$fromId"
            val value = sharedPreferences.getString(from, null)
            if (value != null) {
                editor.putString("${base}__$toId", value)
                editor.remove(from)
            }
        }
        val kidsFrom = "${KEY_KIDS_MODE_ACTIVE}__$fromId"
        if (sharedPreferences.getBoolean(kidsFrom, false)) {
            editor.putBoolean("${KEY_KIDS_MODE_ACTIVE}__$toId", true)
            editor.remove(kidsFrom)
        }
        editor.commit()
    }

    /** حذف ملف يمحو مخازنه: لا تبقى قائمة أو سجل لملف لم يعد موجوداً. */
    fun purgeProfileStores(profileId: String) {
        if (profileId.isEmpty()) return
        sharedPreferences.edit().apply {
            listOf(KEY_MY_LIST, KEY_WATCH_HISTORY, KEY_EXTERNAL_WATCHED_IDS).forEach { base ->
                remove("${base}__$profileId")
            }
            remove("${KEY_KIDS_MODE_ACTIVE}__$profileId")
        }.commit()
    }

    fun setActiveProfile(profileId: String) {
        if (profileId == activeProfileIdValue) return
        activeProfileIdValue = profileId
        sharedPreferences.edit().putString(KEY_ACTIVE_PROFILE, profileId).apply()
        myListCache = null
        watchHistoryCache = null
        _myListFlow.value = getMyList()
        _watchHistoryFlow.value = getWatchHistory()
        _externalWatchedIdsFlow.value = getExternalWatchedIds()
    }

    @Synchronized
    fun clearActiveProfile() {
        setActiveProfile("")
        sharedPreferences.edit().remove(KEY_ACTIVE_PROFILE).apply()
    }

    fun knownAccountUids(): Set<String> =
        sharedPreferences.getStringSet(KEY_KNOWN_UIDS, emptySet()) ?: emptySet()

    /** يُسجَّل كل حساب يدخل هذا الجهاز، وأساس قاعدة الاستحواذ على البيانات القديمة. */
    fun markAccountSeen(uid: String) {
        if (uid.isEmpty()) return
        val updated = knownAccountUids().toMutableSet().apply { add(uid) }
        sharedPreferences.edit().putStringSet(KEY_KNOWN_UIDS, updated).apply()
    }

    fun hasMultipleAccountsSeen(): Boolean = knownAccountUids().size > 1

    /**
     * أول ملف على الجهاز يستحوذ على بيانات ما قبل الملفات.
     *
     * القاعدة: القائمة تُنسخ دائماً لأنها كاش لخادم الحساب ويُعاد بناؤه منه.
     * السجل ورمز الأبوين ووضع الأطفال يُنسبون للملف الأول فقط إن كان هذا الجهاز
     * لم يدخل بحسابين؛ وإن دخل، فبيانات من لا نعرفه تُسقط بدل أن تُسلَّم لشخص
     * آخر — فقدان سجل جهاز مرة أهون من تسليمه لغير صاحبه.
     */
    fun adoptLegacyStoresInto(profileId: String, dropAmbiguous: Boolean) {
        if (profileId.isEmpty()) return
        val scoped = { base: String -> "${base}__$profileId" }
        val editor = sharedPreferences.edit()

        val legacyMyList = sharedPreferences.getString(KEY_MY_LIST, null)
        if (legacyMyList != null && sharedPreferences.getString(scoped(KEY_MY_LIST), null) == null) {
            editor.putString(scoped(KEY_MY_LIST), legacyMyList)
        }

        if (!dropAmbiguous) {
            val legacyHistory = sharedPreferences.getString(KEY_WATCH_HISTORY, null)
            if (legacyHistory != null && sharedPreferences.getString(scoped(KEY_WATCH_HISTORY), null) == null) {
                editor.putString(scoped(KEY_WATCH_HISTORY), legacyHistory)
            }
            val legacyWatched = sharedPreferences.getStringSet(KEY_EXTERNAL_WATCHED_IDS, null)
            if (legacyWatched != null && sharedPreferences.getStringSet(scoped(KEY_EXTERNAL_WATCHED_IDS), null) == null) {
                editor.putStringSet(scoped(KEY_EXTERNAL_WATCHED_IDS), legacyWatched)
            }
            if (sharedPreferences.getBoolean(KEY_KIDS_MODE_ACTIVE, false)) {
                editor.putBoolean(scoped(KEY_KIDS_MODE_ACTIVE), true)
            }
        }

        // الرمز ينتقل إلى مفتاح الحساب في الحالتين: رمز البيت لا يُنسب لملف،
        // وإسقاطه عند تعدّد الحسابات يفتح المحتوى بدل أن يحميه
        listOf(KEY_PARENTAL_PIN_SALT, KEY_PARENTAL_PIN_HASH, KEY_PARENTAL_PIN).forEach { base ->
            val legacy = sharedPreferences.getString(base, null)
            if (!legacy.isNullOrEmpty()) {
                val target = accountScopedKey(base)
                if (sharedPreferences.getString(target, null).isNullOrEmpty()) {
                    editor.putString(target, legacy)
                }
            }
        }

        // المفاتيح القديمة تُزال بعد النقل، إلا ما نُقل إلى مكانه نفسه
        editor.remove(KEY_MY_LIST)
            .remove(KEY_WATCH_HISTORY)
            .remove(KEY_EXTERNAL_WATCHED_IDS)
            .remove(KEY_KIDS_MODE_ACTIVE)
        if (accountScopedKey(KEY_PARENTAL_PIN_HASH) != KEY_PARENTAL_PIN_HASH) {
            editor.remove(KEY_PARENTAL_PIN_SALT)
                .remove(KEY_PARENTAL_PIN_HASH)
                .remove(KEY_PARENTAL_PIN)
        }
        editor.commit()
    }

    /**
     * خروج: يُمحى كل ما يخصّ الشخص لا الجلسة وحدها — الملفات وكل مخزن يحمل
     * معرّف أحدها، وسجل المشاهدة، ورمز الأبوين، ووضع الأطفال، والقائمة.
     *
     * بلا مسح الملف النشط كان الحساب التالي يرث الملف السابق: يرى متابعته،
     * ويُسأل عن رمز ليس رمزه. الاسم والصورة يُمسحان في الدفعة التالية مع
     * بوابة مبنية على الجلسة.
     */
    suspend fun clearAccountState() {
        val clearedProfileIds = getProfiles().map { it.id }

        context.dataStore.edit { preferences ->
            preferences.remove(KEY_USER_ID)
            preferences.remove(KEY_USER_IS_ADMIN)
            preferences.remove(KEY_USER_NAME)
            preferences.remove(KEY_USER_LAST_NAME)
            preferences.remove(KEY_USER_AVATAR)
            preferences.remove(KEY_USER_GENDER)
            preferences.remove(KEY_USER_AGE_RANGE)
            preferences.remove(KEY_SERIES_GENRES)
            preferences.remove(KEY_FILM_GENRES)
            preferences.remove(KEY_HAS_CHILDREN)
            preferences.remove(KEY_USER_BIRTH_YEAR)
            preferences.remove(KEY_USER_BIRTH_MONTH)
            preferences.remove(KEY_USER_EMAIL)
        }

        sharedPreferences.edit().apply {
            clearedProfileIds.forEach { id ->
                remove("${KEY_MY_LIST}__$id")
                remove("${KEY_WATCH_HISTORY}__$id")
                remove("${KEY_KIDS_MODE_ACTIVE}__$id")
                remove("${KEY_EXTERNAL_WATCHED_IDS}__$id")
            }
            remove(accountScopedKey(KEY_PARENTAL_PIN_SALT))
            remove(accountScopedKey(KEY_PARENTAL_PIN_HASH))
            remove(accountScopedKey(KEY_PARENTAL_PIN))
        }.commit()

        saveProfiles(emptyList())
        clearActiveProfile()
        accountIdValue = ""
        sharedPreferences.edit().remove(KEY_ACCOUNT_ID).apply()

        myListCache = emptyList()
        watchHistoryCache = emptyList()
        _myListFlow.value = emptyList()
        _watchHistoryFlow.value = emptyList()
        _externalWatchedIdsFlow.value = emptySet()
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
        sharedPreferences.edit().putString(profileScopedKey(KEY_MY_LIST), json).commit()
    }

    // --- Continue Watching (Watch History) ---
    @Synchronized
    fun getWatchHistory(): List<PlaybackProgress> {
        watchHistoryCache?.let { return it }
        val json = sharedPreferences.getString(profileScopedKey(KEY_WATCH_HISTORY), null) ?: return emptyList()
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

    /**
     * هل لهذا العمل تقدّم؟ بالمعرّف لا بالعنوان: المطابقة بالعنوان الفرعي
     * كانت تجعل «الظل» تُطابق «في الظل مدبلج»، وعشرة عناوين مكرّرة تُطابق
     * بعضها، فتظهر علامة «شوهد» على عمل لم يُفتح
     */
    fun hasProgressForSeries(seriesId: String): Boolean {
        return getWatchHistory().any { it.type == "episode" && it.seriesId == seriesId }
    }

    fun getLatestProgressForSeriesById(seriesId: String): PlaybackProgress? {
        return getWatchHistory().find { it.seriesId == seriesId && it.type == "episode" }
    }

    /** هل في السجلّ ما يستحق الهجرة؟ بلا سجلّ حلقة لا يُطلب الفهرس */
    fun hasEpisodeWatchHistory(): Boolean =
        getWatchHistory().any { it.type == "episode" }

    /**
     * هجرة أول تشغيل بعد إصلاح المعرّفات.
     *
     * المعرّف كان يُقصّ عند العلامة، فسجلّات قديمة تحمل المعرّف المقصوص. هنا
     * يُعاد كتابتها بالمعرّف الدقيق، لكن فقط حين يدلّ المقصوص على حلقة واحدة:
     * إن دلّ على حلقتين فالأمر ملتبس، والتخمين هو ما نتجنّبه - يُترك السجل كما
     * هو ولا يُحذف. ومعرّف العمل يُستكمل من فهرس الحلقة لمن كان ناقصاً.
     *
     * @param exactIds معرّف الحلقة الدقيق → معرّف عمله
     * @return عدد السجلّات التي تغيّرت
     */
    @Synchronized
    fun migrateEpisodeIds(exactIds: Map<String, String>): Int {
        if (exactIds.isEmpty()) return 0
        fun truncated(id: String): String =
            id.toDoubleOrNull()?.toLong()?.toString() ?: id

        val byTruncated = HashMap<String, MutableList<String>>()
        exactIds.keys.forEach { exact ->
            byTruncated.getOrPut(truncated(exact)) { mutableListOf() }.add(exact)
        }

        val history = getWatchHistory()
        var changed = 0
        val migrated = history.map { record ->
            // الأفلام لا تُهاجَر: معرّفها ليس معرّف حلقة، وقصّه قد يصادف
            // معرّف حلقة بالمصادفة فيُكتب سجلّ الفيلم على حلقة ليست له
            if (record.type != "episode") return@map record
            var id = record.contentId
            var seriesId = record.seriesId
            var touched = false
            if (!exactIds.containsKey(id)) {
                val candidates = byTruncated[truncated(id)]
                if (candidates != null && candidates.size == 1) {
                    id = candidates[0]
                    touched = true
                }
            }
            if (seriesId.isNullOrEmpty()) {
                exactIds[id]?.let { seriesId = it; touched = true }
            }
            if (touched) {
                changed++
                record.copy(contentId = id, seriesId = seriesId)
            } else record
        }
        if (changed > 0) {
            watchHistoryCache = migrated
            _watchHistoryFlow.value = migrated
            saveWatchHistory(migrated)
        }
        return changed
    }

    @Synchronized
    private fun saveWatchHistory(history: List<PlaybackProgress>) {
        val json = gson.toJson(history)
        sharedPreferences.edit().putString(profileScopedKey(KEY_WATCH_HISTORY), json).commit()
    }

    // --- External Watched Registry (Silent) ---
    @Synchronized
    fun getExternalWatchedIds(): Set<String> {
        return sharedPreferences.getStringSet(
            profileScopedKey(KEY_EXTERNAL_WATCHED_IDS), emptySet()
        ) ?: emptySet()
    }

    @Synchronized
    fun addExternalWatchedId(contentId: String) {
        if (contentId.isEmpty()) return
        val current = getExternalWatchedIds().toMutableSet()
        if (current.add(contentId)) {
            sharedPreferences.edit()
                .putStringSet(profileScopedKey(KEY_EXTERNAL_WATCHED_IDS), current)
                .apply()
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

            // لا نمسّ cacheDir/image_cache: هو كاش Coil، وCoil يديره ويُخرج منه
            // بنفسه. حذفه كل سبعة أيام كان يمحو الصور من تحت الـImageLoader
            // الحي، فتعود الصور تُنزَّل من الشبكة بعد كل تنظيف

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

    val userAgeRangeFlow: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_USER_AGE_RANGE]
        }

    val seriesGenresFlow: Flow<List<String>> = context.dataStore.data
        .map { preferences ->
            splitGenres(preferences[KEY_SERIES_GENRES])
        }

    val filmGenresFlow: Flow<List<String>> = context.dataStore.data
        .map { preferences ->
            splitGenres(preferences[KEY_FILM_GENRES])
        }

    /**
     * آخر محاولة لقراءة ملفات الموقع: هل رُفضت؟ يُقرأ في منتقي الملفات كي
     * يظهر سطر صريح بدل أن يبدو الحساب بلا ملفات.
     */
    val siteProfilesUnreadableFlow: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[KEY_SITE_PROFILES_UNREADABLE] ?: false
        }

    /**
     * التفضيلات تُحفظ نصاً مفصولاً بفاصلة واحدة في DataStore: لا JSON ولا Gson
     * في مسار الإعداد الأول، فلا تفشل قراءتها إن تغيّر شكلها.
     */
    private fun splitGenres(raw: String?): List<String> =
        raw.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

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

    suspend fun saveUserAgeRange(range: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_AGE_RANGE] = range
        }
    }

    suspend fun saveSeriesGenres(genres: List<String>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SERIES_GENRES] = genres.joinToString(",")
        }
    }

    suspend fun saveHasChildren(hasChildren: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_HAS_CHILDREN] = hasChildren.toString()
        }
    }

    suspend fun setSiteProfilesUnreadable(unreadable: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SITE_PROFILES_UNREADABLE] = unreadable
        }
    }

    suspend fun saveFilmGenres(genres: List<String>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FILM_GENRES] = genres.joinToString(",")
        }
    }

    /**
     * الأعمال المختارة في الخطوة الرابعة. تُحفظ على الجهاز دائماً، لا اعتماداً
     * على وثيقة الملف: كتابة التفضيلات في Firestore قد تُرفض، والاختيار يجب
     * ألا يضيع لأن قاعدة رفضت مفتاحاً.
     */
    /**
     * الحسابات التي لم يُؤكَّد بعدُ أن ملفها وصل الخادم. لا يُخفي هذا شيئاً عن
     * التطبيق: من يقرأه يعرف أن الملف موجود على الجهاز وأن الشبكة لم تُؤكده،
     * فالإقلاع التالي يستطيع أن يتأكد بدل أن يفترض.
     */
    suspend fun setProfilePending(uid: String, pending: Boolean) {
        if (uid.isEmpty()) return
        context.dataStore.edit { preferences ->
            val current = (preferences[KEY_PROFILE_PENDING] ?: "")
                .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
            if (pending) current.add(uid) else current.remove(uid)
            preferences[KEY_PROFILE_PENDING] = current.joinToString(",")
        }
    }

    suspend fun isProfilePending(uid: String): Boolean =
        profilePendingUids().contains(uid)

    suspend fun profilePendingUids(): Set<String> {
        val raw = context.dataStore.data.first()[KEY_PROFILE_PENDING] ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    suspend fun saveFavouriteWorks(works: List<String>) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FAVOURITE_WORKS] = works.joinToString(",")
        }
    }

    /** علامة الخروج على الجهاز. */
    suspend fun setSignedOutMarker(signedOut: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SIGNED_OUT] = signedOut
        }
    }

    suspend fun signedOutMarker(): Boolean =
        context.dataStore.data.first()[KEY_SIGNED_OUT] ?: false

    suspend fun setSignOutCleanupPending(pending: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SIGNOUT_CLEANUP] = pending
        }
    }

    suspend fun signOutCleanupPending(): Boolean =
        context.dataStore.data.first()[KEY_SIGNOUT_CLEANUP] ?: false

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