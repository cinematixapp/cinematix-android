package com.cinematixapp.app.data

import android.content.Context
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.ui.account.ProfileAvatars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import com.cinematixapp.app.R

/**
 * ملفات المشاهدة: الحدّ، والتحقق، والملف النشط، والنسخة المحلية التي تجعل
 * التبديل بلا رحلة شبكة.
 *
 * القاعدة التي يحرسها هذا الملف: الملفات تُقرأ من الذاكرة المحلية دائماً،
 * والشبكة تُحدّثها في الخلفية. منتقي الملفات لا ينتظر Firestore أبداً.
 */
class ProfileRepository private constructor(private val remote: ProfilesDataSource) {

    /** نصف الشبكة من الحفظ: لا يحجب الواجهة ولا يُفشل ما تم على الجهاز. */
    private val pendingScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())


    companion object {
        /**
         * الحدّ في مكان واحد. الواجهة تُخفي زر الإضافة عند بلوغه، وهذا الفحص
         * هو الحارس الفعلي — قواعد Firestore لا تستطيع عدّ الوثائق الشقيقة.
         */
        const val MAX_PROFILES = 5

        /** أقل طول مقبول لاسم الملف بعد التشذيب: حرف واحد اسم لا ملف. */
        const val MIN_NAME = 2

        @Volatile
        private var instance: ProfileRepository? = null

        fun getInstance(): ProfileRepository =
            instance ?: synchronized(this) {
                instance ?: ProfileRepository(GatewayProfilesDataSource()).also { instance = it }
            }
    }

    /** فشل مقروء بالعربية جاهز للعرض؛ لا رسالة Firebase خام تصل إلى المستخدم. */
    /**
     * [messageRes] هو ما يُعرض؛ [message] نص تقني قصير للسجل فقط،
     * لأن هذه الطبقة لا تعرف لغة التطبيق ولا تقرأ الموارد.
     */
    class ProfileException(
        message: String,
        val messageRes: Int? = null,
        val messageArg: String? = null
    ) : Exception(message)

    /**
     * هل فشلت الكتابة لأن الخادم لم يجب، لا لأنه رفض؟
     *
     * هذه هي الحالة اللي بيحصل فيها الحفظ وقت نفاد حصة Firestore: الطلب يخرج ولا
     * يرجع جواب، فينتهي بمهلة. تفرقة صريحة عن الرفض مهمة: الرفض خطأ حقيقي، أما
     * عدم الجواب فيجب ألا يمنع المستخدم من إكمال الإعداد أو يضيّع اختياره.
     */
    private fun isUnanswered(e: Throwable?): Boolean {
        val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
        return code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE ||
            e?.message?.contains("timed out") == true
    }

    fun cachedProfiles(prefs: PreferencesManager): List<ViewingProfile> = prefs.getProfiles()

    fun activeProfileId(prefs: PreferencesManager): String = prefs.activeProfileId()

    fun activeProfile(prefs: PreferencesManager): ViewingProfile? {
        val id = prefs.activeProfileId()
        if (id.isEmpty()) return null
        return prefs.getProfiles().firstOrNull { it.id == id }
    }

    fun canAddMore(prefs: PreferencesManager): Boolean = prefs.getProfiles().size < MAX_PROFILES

    /**
     * مسار التهيئة الوحيد: يُنادى مرة عند الإقلاع. يمنح الجهاز الذي كان له
     * ملف قبل الملفات ملفاً محلياً واحداً، ثم يجلب ملفات الحساب إن وُجد حساب.
     */
    suspend fun bootstrap(context: Context, uid: String?): List<ViewingProfile> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            materializeLegacyProfile(prefs)
            if (!uid.isNullOrEmpty()) refresh(context, uid)
            prefs.getProfiles()
        }

    /**
     * جهاز قبل الملفات: اسمه وصورته يصيران ملفاً محلياً، وبياناته تُستحوذ مرة
     * واحدة. بلا هذا تظهر بوابة الزائر لمن له ملف على جهازه.
     */
    private suspend fun materializeLegacyProfile(prefs: PreferencesManager) {
        // لا يُعاد إنشاء ملف جهازي حُذف: القائمة الفارغة ليست دليل أول مرة
        if (prefs.getProfiles().isNotEmpty() || prefs.hasEverHadProfile()) return
        // هذه الـflows من نوع Flow<String?> والملف لا يقبل null: الغياب هنا
        // يعني سلسلة فارغة، وهو نفس ما يفعله الملف في حقوله الغائبة
        val name = prefs.userNameFlow.first().orEmpty()
        if (name.isBlank()) return

        val profile = ViewingProfile(
            id = "local_legacy",
            name = name,
            avatarUrl = prefs.userAvatarFlow.first().orEmpty(),
            gender = prefs.userGenderFlow.first().orEmpty(),
            birthYear = prefs.userBirthYearFlow.first().orEmpty(),
            birthMonth = prefs.userBirthMonthFlow.first().orEmpty(),
            createdAt = 0L
        )
        prefs.saveProfiles(listOf(profile))
        prefs.adoptLegacyStoresInto(profile.id, dropAmbiguous = prefs.hasMultipleAccountsSeen())
        prefs.setActiveProfile(profile.id)
    }

    /**
     * ملف محلي من حقول الجهاز بعد تدفق الإعداد، بلا شرط «أول مرة»: هذا اختيار
     * صريح من المستخدم الآن، لا استنتاج من قائمة فارغة.
     */
    suspend fun createLocalFromDevice(context: Context): ViewingProfile? =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            if (prefs.getProfiles().isNotEmpty()) return@withContext prefs.getProfiles().first()

            val name = prefs.userNameFlow.first().orEmpty()
            if (name.isBlank()) return@withContext null

            create(
                context = context,
                uid = null,
                name = name,
                avatarUrl = prefs.userAvatarFlow.first().orEmpty(),
                gender = prefs.userGenderFlow.first().orEmpty(),
                birthYear = prefs.userBirthYearFlow.first().orEmpty(),
                birthMonth = prefs.userBirthMonthFlow.first().orEmpty(),
                isKids = false
            ).getOrNull()
        }

    /**
     * ترقية ملف الجهاز إلى ملف أول للحساب — القاعدة المعتمدة: تُرقّى فقط حين
     * لا يملك الحساب ملفات. السجل والقائمة ينتقلان معه إلى المعرّف الجديد.
     */
    suspend fun promoteLocalProfile(
        context: Context,
        uid: String,
        localProfileId: String?
    ): ViewingProfile? = withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            // المعرّف يأتي من التدفق صراحةً، لا بالبحث عن أي ملف يبدأ بـlocal_:
            // على جهاز مشترك كان البحث يمنح حساباً جديداً هوية من سبقه
            if (localProfileId.isNullOrEmpty() || !localProfileId.startsWith("local_")) {
                return@withContext null
            }
            val local = prefs.getProfiles().firstOrNull { it.id == localProfileId }
                ?: return@withContext null

            val promoted = remote.createProfile(
                uid,
                local.copy(id = "", createdAt = System.currentTimeMillis())
            ).getOrElse { return@withContext null }

            prefs.moveProfileStores(local.id, promoted.id)
            prefs.saveProfiles(prefs.getProfiles().filterNot { it.id == local.id } + promoted)
            activate(prefs, promoted)
            promoted
        }

    /**
     * يُنادى عند الإقلاع أو بعد الدخول: يجلب ملفات الحساب ويحدّث النسخة المحلية.
     * بلا شبكة يبقى المحلي كما هو ويعمل المنتقي.
     */
    suspend fun refresh(context: Context, uid: String?): Result<List<ViewingProfile>> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            if (uid.isNullOrEmpty()) return@withContext Result.success(prefs.getProfiles())

            // الرمز مربوط بالحساب: يُسجَّل قبل أي قراءة له
            prefs.setAccountId(uid)

            val raw = remote.listProfiles(uid).getOrElse {
                return@withContext Result.success(prefs.getProfiles())
            }
            // الخادم يحمل الاسم والصورة وكون الملف للأطفال. الجنس وسنة الميلاد
            // والتفضيلات لا يقبلها save_profile بعد، فتبقى من النسخة المحلية
            // بدل أن تُمحى في كل تحديث. هذا نقص مؤقت ومكتوب، لا سلوك مقصود
            val cachedById = prefs.getProfiles().associateBy { it.id }
            val fetched = raw.map { server ->
                val local = cachedById[server.id] ?: return@map server
                server.copy(
                    // صورة اختارها على الجهاز لا يمحوها تحديثٌ لا يحمل صورة:
                    // كانت الصورة المحلية تُستبدل بحقل الخادم الفارغ، فيعود
                    // الحرف الأول بعد كل تحديث ولو أن الاختيار حُفظ
                    avatarUrl = server.avatarUrl.ifEmpty { local.avatarUrl },
                    name = server.name.ifBlank { local.name },
                    gender = server.gender.ifEmpty { local.gender },
                    birthYear = server.birthYear.ifEmpty { local.birthYear },
                    birthMonth = server.birthMonth.ifEmpty { local.birthMonth },
                    ageRange = server.ageRange.ifEmpty { local.ageRange },
                    seriesGenres = server.seriesGenres.ifEmpty { local.seriesGenres },
                    filmGenres = server.filmGenres.ifEmpty { local.filmGenres },
                    favouriteWorks = server.favouriteWorks.ifEmpty { local.favouriteWorks }
                )
            }

            // الموقع يكتب ملفاته في مخزن آخر: مصفوفة `profiles` داخل وثيقة
            // `users/{uid}`، لا في `users_data/{uid}/profiles`. تُقرأ هنا
            // كي يظهر ملفه الموجود على الموقع في التطبيق بدل أن يظهر الحساب
            // فارغاً. الاستيعاب يحدث مرة واحدة فقط وحين لا يملك التطبيق أي
            // ملف: كتابة نسخة عند كل تحديث كانت ستضاعف الملفات بعد أي تسمية.
            val siteResult = remote.listSiteProfiles(uid)
            // الرفض يُسجَّل ليُعرض في المنتقي؛ انقطاع الشبكة لا يُسجَّل لأنه
            // يحدث كل يوم ولا يعني أن الحساب بلا ملفات
            prefs.setSiteProfilesUnreadable(
                siteResult.exceptionOrNull() is SiteProfilesUnavailableException
            )
            val site = siteResult.getOrDefault(emptyList())
            val adopted = if (fetched.isEmpty()) {
                site.mapNotNull { candidate ->
                    remote.createProfile(
                        uid,
                        candidate.copy(id = "", createdAt = System.currentTimeMillis())
                    ).getOrNull()
                }
            } else {
                emptyList()
            }
            // ما لم يُستوعب (أو لم يُحتَج لاستيعابه) يُعرض بمعرّف web_ بلا
            // كتابة، فلا يختفي ملف المستخدم بسبب فشل كتابة أو تعارض أسماء
            val knownNames = (fetched + adopted)
                .map { it.name.trim().lowercase() }
                .toSet()
            val readOnly = site.filter { it.name.trim().lowercase() !in knownNames }
            val merged = (fetched + adopted + readOnly).take(MAX_PROFILES)

            // ملف جهاز محلي يُستبدل بملفات الحساب: مخازنه تُمحى معه بدل أن
            // تبقى على القرص بلا صاحب
            val droppedLocals = prefs.getProfiles()
                .filter { it.id.startsWith("local_") && merged.none { f -> f.id == it.id } }
            // حساب بلا ملفات (أو قراءة فاشلة) لا يمحو ملفات الجهاز: الكتابة
            // بالفارغ كانت تُفقد المستخدم ملفه المحلي بلا سبب
            if (merged.isNotEmpty()) {
                prefs.saveProfiles(merged)
                droppedLocals.forEach { prefs.purgeProfileStores(it.id) }
            }

            if (merged.isEmpty()) {
                // حساب بلا ملفات لا يورّث ملفاً نشطاً من حساب سابق: بلا هذا
                // يرى الحساب الجديد متابعة غيره ويُسأل عن رمز ليس رمزه.
                // وإن كان على الجهاز ملف محلي فهو ملف صاحبه، يبقى حتى يُرقّى
                if (prefs.getProfiles().isEmpty()) prefs.clearActiveProfile()
            } else if (merged.none { it.id == prefs.activeProfileId() }) {
                prefs.setActiveProfile(merged.first().id)
            }
            // الدمج قد يغيّر الملف النشط (دخول بحساب آخر)، فلا تُترك الراية
            // على قيمة الجلسة السابقة
            ContentRepository.getInstance().refreshKidsMode()

            // اسم الحساب نفسه يصير اسم الجهاز حين لا اسم على الجهاز.
            // رأس صفحة الحساب يقرأ مفتاحاً محلياً (userNameFlow)، ولم يكن
            // يكتبه أحد على جهاز جديد، فيظهر «مستخدم» لحساب اسمه على الموقع.
            if (prefs.userNameFlow.first().isNullOrBlank()) {
                val fromAccount = merged.firstOrNull { it.id == prefs.activeProfileId() }
                    ?: merged.firstOrNull()
                val name = fromAccount?.name.orEmpty().trim()
                if (name.isNotBlank()) {
                    // الاسم كاملاً في المفتاح الذي يقرأه رأس الصفحة: التقسيم
                    // إلى أول كلمة + الباقي كان يعرض «محمد» لاسم من ثلاث كلمات
                    prefs.saveUserName(name)
                    prefs.saveUserLastName("")
                }
            }
            // الحساب الجديد يحصل على ملفين بلا تدخّل: ملف صاحبه كما هو، وملف
            // أطفال باسمه الافتراضي وصورته المتدرّجة. مرة واحدة لكل حساب
            ensureKidsProfile(context, uid, prefs)
            Result.success(prefs.getProfiles())
        }

    /**
     * ملف الأطفال التلقائي: يُزرع مرة واحدة لكل حساب، بعد أن يصبح له ملف.
     * لا يلمس ملف صاحبه، ولا يُنشئ شيئاً لحساب بلا ملفات، ولا يعيد ملفاً
     * حذفه صاحبه بيده (العلامة محفوظة للحساب نفسه).
     */
    private suspend fun ensureKidsProfile(
        context: Context,
        uid: String?,
        prefs: PreferencesManager
    ) {
        if (uid.isNullOrEmpty()) return
        if (prefs.kidsProfileSeededFor() == uid) return
        val profiles = prefs.getProfiles()
        if (profiles.isEmpty()) return
        if (profiles.any { it.isKids }) {
            prefs.setKidsProfileSeededFor(uid)
            return
        }
        val name = runCatching {
            prefs.getContext().getString(R.string.kids_profile_default_name)
        }.getOrDefault("kids")
        val created = create(
            context = context,
            uid = uid,
            name = name,
            avatarUrl = ProfileAvatars.kids,
            gender = "",
            birthYear = "",
            birthMonth = "",
            isKids = true,
            activateProfile = false
        )
        if (created.isSuccess) prefs.setKidsProfileSeededFor(uid)
    }

    /**
     * ملفات الموقع كما هي، بلا كتابة: تُستخدم عند التسجيل قبل إنشاء ملف.
     * ونتيجة القراءة تُسجَّل، فالرفض يظهر في المنتقي ولا يمرّ بصمت.
     */
    suspend fun siteProfiles(context: Context, uid: String): List<ViewingProfile> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            val result = remote.listSiteProfiles(uid)
            prefs.setSiteProfilesUnreadable(
                result.exceptionOrNull() is SiteProfilesUnavailableException
            )
            result.getOrDefault(emptyList())
        }

    suspend fun create(
        context: Context,
        uid: String?,
        name: String,
        avatarUrl: String,
        gender: String,
        birthYear: String,
        birthMonth: String,
        isKids: Boolean,
        // الزرع التلقائي ينشئ ولا يبدّل: كان create يفعّل الملف الجديد دائماً،
        // فصار صاحب الحساب يُسقط في ملف أطفال باسم «أطفال» عند أول تحديث
        activateProfile: Boolean = true,
        ageRange: String = "",
        seriesGenres: List<String> = emptyList(),
        filmGenres: List<String> = emptyList(),
        favouriteWorks: List<String> = emptyList()
    ): Result<ViewingProfile> = withContext(Dispatchers.IO) {
        // A profile belongs to an account, and this is the one place that decides it. Removing
        // the guest button was the visible half: uid was taken from whatever the session
        // happened to hold, and a null uid here is the local-profile path - reachable right
        // after sign-up if the identity had not resolved yet, and from the legacy materialiser.
        // Refused here rather than at each caller, so no future caller can reopen it.
        if (uid.isNullOrBlank()) {
            return@withContext Result.failure(ProfileException("no account", R.string.profile_err_no_account))
        }
        val prefs = PreferencesManager.getInstance(context)
        val trimmed = name.trim()

        if (trimmed.length < MIN_NAME) {
            return@withContext Result.failure(
                ProfileException("name too short", R.string.profile_err_name_short)
            )
        }
        if (trimmed.length > ViewingProfile.MAX_NAME) {
            return@withContext Result.failure(
                ProfileException(
                    "name too long",
                    R.string.profile_err_name_long,
                    ViewingProfile.MAX_NAME.toString()
                )
            )
        }
        if (!canAddMore(prefs)) {
            return@withContext Result.failure(
                ProfileException(
                    "profile limit",
                    R.string.profile_err_limit,
                    MAX_PROFILES.toString()
                )
            )
        }

        val draft = ViewingProfile(
            id = if (uid.isNullOrEmpty()) "local_${UUID.randomUUID().toString().take(12)}" else "",
            name = trimmed,
            avatarUrl = avatarUrl,
            gender = gender,
            birthYear = birthYear,
            birthMonth = birthMonth,
            isKids = isKids,
            ageRange = ageRange,
            seriesGenres = seriesGenres,
            filmGenres = filmGenres,
            favouriteWorks = favouriteWorks,
            createdAt = System.currentTimeMillis()
        )

        // الملف يُبنى على الجهاز أولاً: هذا هو المصدر الذي يقرأ منه التطبيق،
        // ولا يُنتظر رد الشبكة عليه. الكتابة إلى الخادم تُطلق بعده ولا تحجب
        // شيئاً، وحتى تُؤكَّد يبقى الحساب معلَّماً بأن ملفه لم يصل بعد.
        val stored = draft.copy(
            id = draft.id.ifEmpty { "local_${UUID.randomUUID().toString().take(12)}" }
        )

        val wasEmpty = prefs.getProfiles().isEmpty()
        prefs.saveProfiles(prefs.getProfiles() + stored)

        if (wasEmpty) {
            // أول ملف على الجهاز يستحوذ على بيانات ما قبل الملفات. وإن كان الجهاز
            // قد دخل بحسابين فالسجل والرمز يُسقطان لا يُنسبان لأحد.
            prefs.adoptLegacyStoresInto(stored.id, dropAmbiguous = prefs.hasMultipleAccountsSeen())
        }

        if (activateProfile) activate(prefs, stored)

        // الشبكة بعد ذلك وحده. بلا مهلة: الكتابة في طابور الـ SDK تُحسم حين
        // يتصل، ومهلة هنا لا تقيس شيئاً سوى اختراع فشل.
        if (!uid.isNullOrEmpty()) {
            prefs.setProfilePending(stored.id, true)
            pendingScope.launch {
                try {
                    val created = remote.createProfile(uid, stored).getOrNull()
                    val landed = created ?: stored
                    if (created != null && created.id != stored.id) {
                        // معرّف الوثيقة على الخادم يصبح معرّف الملف على الجهاز،
                        // وإلا صار للملف الواحد وثيقتان
                        prefs.saveProfiles(
                            prefs.getProfiles().map { if (it.id == stored.id) landed else it }
                        )
                        if (prefs.activeProfileId() == stored.id) activate(prefs, landed)
                    }
                    prefs.setProfilePending(stored.id, false)
                    if (landed.id != stored.id) prefs.setProfilePending(landed.id, false)
                } catch (e: Exception) {
                    android.util.Log.w("ProfileRepository", "profile sync pending: ${e.message}")
                }
            }
        }

        Result.success(stored)
    }

    suspend fun update(context: Context, uid: String?, profile: ViewingProfile): Result<ViewingProfile> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            val trimmed = profile.name.trim()
            if (trimmed.length < MIN_NAME) {
                return@withContext Result.failure(
                    ProfileException("name too short", R.string.profile_err_name_short)
                )
            }
            if (trimmed.length > ViewingProfile.MAX_NAME) {
                return@withContext Result.failure(
                    ProfileException(
                    "name too long",
                    R.string.profile_err_name_long,
                    ViewingProfile.MAX_NAME.toString()
                )
                )
            }
            if (profile.isSiteProfile) {
                return@withContext Result.failure(
                    ProfileException("exists on site", R.string.profile_err_exists_on_site)
                )
            }
            val edited = profile.copy(name = trimmed)

            if (!uid.isNullOrEmpty()) {
                remote.updateProfile(uid, edited).getOrElse { e ->
                    // مهلة أو انقطاع: يُحفظ التعديل على الجهاز ويُكمل المستخدم.
                    // لا سطر أحمر على خطوة سليمة لأن الخادم لم يجب.
                    if (isUnanswered(e)) return@withContext run {
                        prefs.saveProfiles(prefs.getProfiles().map { if (it.id == edited.id) edited else it })
                        if (prefs.activeProfileId() == edited.id) activate(prefs, edited)
                        Result.success(edited)
                    }
                    // الرسالة العامة كانت تُخفي السبب: رفض صلاحيات، أو مهلة كتابة، أو
                    // انقطاع شبكة تبدو كلها «تحقق من الاتصال». كل واحد له رسالة الآن،
                    // ومعه الكود، حتى يُشخَّص العطل من الشاشة نفسها
                    val code = (e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code
                    // معرّف النص لا النص: الشاشة هي التي تعرف لغة التطبيق
                    val knownRes = when {
                        code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                            R.string.profile_err_write_denied
                        code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE ->
                            R.string.profile_err_no_service
                        code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND ->
                            R.string.profile_err_not_on_server
                        e.message?.contains("timed out") == true ->
                            R.string.profile_err_write_timeout
                        else -> null
                    }
                    val unknownDetail = (code ?: e.message ?: e::class.java.simpleName).toString()
                    return@withContext Result.failure(
                        ProfileException(
                            "save failed: $unknownDetail",
                            knownRes ?: R.string.profile_err_reason,
                            if (knownRes == null) unknownDetail else null
                        )
                    )
                }
            }

            prefs.saveProfiles(prefs.getProfiles().map { if (it.id == edited.id) edited else it })
            if (prefs.activeProfileId() == edited.id) activate(prefs, edited)
            Result.success(edited)
        }

    suspend fun delete(context: Context, uid: String?, profileId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            if (profileId.isEmpty()) return@withContext Result.failure(ProfileException("unknown profile", R.string.profile_err_unknown_profile))
            if (profileId.startsWith(ViewingProfile.SITE_PREFIX)) {
                return@withContext Result.failure(
                    ProfileException("delete from site", R.string.profile_err_delete_from_site)
                )
            }

            if (!uid.isNullOrEmpty()) {
                remote.deleteProfile(uid, profileId).getOrElse {
                    return@withContext Result.failure(
                        ProfileException("delete failed", R.string.profile_err_delete_failed)
                    )
                }
            }

            val remaining = prefs.getProfiles().filterNot { it.id == profileId }
            prefs.saveProfiles(remaining)
            prefs.purgeProfileStores(profileId)
            if (prefs.activeProfileId() == profileId) {
                val next = remaining.firstOrNull()
                if (next == null) prefs.clearActiveProfile() else activate(prefs, next)
            }
            Result.success(Unit)
        }

    /** يُعلّم الحساب أن التوجيه انتهى — إتماماً كان أو تخطّياً. */
    suspend fun markSetupCompleted(uid: String, completed: Boolean = true): Boolean =
        DataSource.get().setSetupCompleted(uid, completed)

    /** التبديل: كتابة مفتاح واحد ونسخ حقول الملف إلى واجهة الجهاز. صفر شبكة. */
    suspend fun switchTo(context: Context, profileId: String): Result<ViewingProfile> =
        withContext(Dispatchers.IO) {
            val prefs = PreferencesManager.getInstance(context)
            val target = prefs.getProfiles().firstOrNull { it.id == profileId }
                ?: return@withContext Result.failure(ProfileException("not found", R.string.profile_err_not_found))
            activate(prefs, target)
            Result.success(target)
        }

    /**
     * تفعيل ملف: يُكتب معرّفه أولاً (فيتغيّر مفتاح كل مخزن يخصّ الشخص)، ثم تُنسخ
     * حقوله إلى مفاتيح الجهاز التي تقرأها الشاشات القائمة، فلا تتغيّر شاشة واحدة.
     */
    /**
     * عدّاد تبديل الملف: يزيد مرة واحدة عند كل تفعيل.
     *
     * شاشة «حسابي» تقرأ الملف النشط قراءةً لقطة عند التكوين، وتعيد القراءة
     * عند تغيّر الهوية أو نسخة الملفات. التبديل من «إدارة الملفات» لا يغيّر
     * أياً منهما، فبقي الاسم والصورة على الملف السابق. هذا هو المصدر الذي
     * يشترك فيه كل من يقرأ الملف النشط.
     */
    private val _switchVersion = kotlinx.coroutines.flow.MutableStateFlow(0)
    val switchVersion: kotlinx.coroutines.flow.StateFlow<Int> = _switchVersion

    private suspend fun activate(prefs: PreferencesManager, profile: ViewingProfile) {
        prefs.setActiveProfile(profile.id)

        val parts = profile.name.trim().split(" ", limit = 2)
        prefs.saveUserName(parts.getOrNull(0) ?: "")
        prefs.saveUserLastName(parts.getOrNull(1) ?: "")
        prefs.saveUserAvatar(profile.avatarUrl)
        prefs.saveUserGender(profile.gender)
        prefs.saveUserBirthYear(profile.birthYear)
        prefs.saveUserBirthMonth(profile.birthMonth)
        prefs.saveUserAgeRange(profile.ageRange)
        prefs.saveSeriesGenres(profile.seriesGenres)
        prefs.saveFilmGenres(profile.filmGenres)
        prefs.saveFavouriteWorks(profile.favouriteWorks)

        // الراية تُقرأ من الملف النشط، فتبديل الملف يجب أن يعيد قراءتها هنا.
        // كان التبديل من «إدارة الملفات» يغيّر الملف ولا يغيّر الترشيح، فيرى
        // الطفل الكتالوج كاملاً حتى إعادة التشغيل
        ContentRepository.getInstance().refreshKidsMode()

        // بعد أن يصبح الملف الجديد هو النشط: من يقرأ الملف النشط يعيد القراءة
        _switchVersion.value = _switchVersion.value + 1
    }
}
