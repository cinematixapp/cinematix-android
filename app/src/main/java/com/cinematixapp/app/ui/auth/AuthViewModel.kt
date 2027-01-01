package com.cinematixapp.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.AccountSession
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import com.cinematixapp.app.data.remote.GatewayClient
import com.cinematixapp.app.data.remote.GatewayException
import com.cinematixapp.app.data.remote.SupabaseAuth
import com.cinematixapp.app.ui.account.ProfileAvatars
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.R

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val user: FirebaseUser?) : AuthState()
    data class Error(val message: String, val messageRes: Int? = null) : AuthState()
}

/**
 * الدخول والتسجيل، على Supabase.
 *
 * باب واحد: بريد وكلمة مرور، على Supabase وحدها. لا يُجرَّب الباسورد نفسه على
 * Firebase بعد رفض Supabase — من كان يدخل بكلمة مرور قديمة يعرف جملة واحدة
 * تقول له إنها قديمة وتدله على إعادة التعيين.
 *
 * التسجيل لا يستدعي signUp في Supabase: تسجيل الحسابات مغلق في المشروع،
 * فالحساب يُنشأ عبر البوابة (create_account) بمفتاح الخدمة، ثم يدخل صاحبه
 * بنفس البريد وكلمة المرور من الباب نفسه. والحساب يُنشأ مؤكداً، فلا خطوة
 * تأكيد بريد تحجب أحداً.
 */
class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val repository: com.cinematixapp.app.data.ContentDataSource =
        com.cinematixapp.app.data.DataSource.get()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _resetMessage = MutableStateFlow<Int?>(null)
    val resetMessage: StateFlow<Int?> = _resetMessage.asStateFlow()

    // رسائل التوثيق منفصلة عن رسائل الدخول: الأولى تخصّ شاشة الحساب،
    // والثانية شاشة الدخول، ولو اشتركا لظهرت رسالة في شاشة لم تطلبها
    private val _verificationMessage = MutableStateFlow<Int?>(null)
    val verificationMessage: StateFlow<Int?> = _verificationMessage.asStateFlow()

    fun loginUser(context: android.content.Context, email: String, pass: String) {
        if (email.isBlank() || pass.isEmpty()) {
            _authState.value = AuthState.Error("", messageRes = R.string.auth_err_credentials_required)
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                SupabaseAuth.signIn(email, pass)
                // دخول جديد = جلسة جديدة: معرّف جلسة سابق (أُنهي أو خرج منه)
                // لا يُورَّث، وإلا وُلدت الجلسة مرفوضة
                com.cinematixapp.app.data.SessionRegistry.forgetSession(context)
                // الباب الذي أُغلق عند الخروج يُفتح هنا فقط: دخول ناجح واحد
                AccountSession.markSignedIn()
                try { PreferencesManager.getInstance(context).setSignedOutMarker(false) } catch (_: Exception) {}
                val identity = AccountSession.resolve()
                    ?: throw IllegalStateException("auth-user-missing")
                val uid = identity.uid

                val prefs = PreferencesManager.getInstance(context)
                // أساس قاعدة الاستحواذ: جهاز دخل بحسابين لا يُنسب سجل مشاهدة
                // واحد منهما لأول ملف أُنشئ عليه
                prefs.markAccountSeen(uid)
                // البريد الذي دخل به يُحفظ على الجهاز: صفحة المعلومات الشخصية
                // كانت تُفتح وبريدها فارغ لأن أحداً لم يكتبه هنا
                runCatching { prefs.saveUserEmail(email) }

                // ملفات الحساب من الجدول الذي يكتب فيه الموقع. وثيقة الحساب في
                // Firestore لم تُقرأ هنا: صفّ الحساب والملف الأول يكتبهما
                // trigger عند إنشاء الحساب، ومسار «إصلاح وثيقة ناقصة» كان لا
                // يعمل أصلاً حين تُرفض القراءة، وقد حُذف
                ProfileRepository.getInstance().refresh(context, uid)

                _currentUser.value = auth.currentUser
                _authState.value = AuthState.Success(auth.currentUser)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "sign-in failed: ${e.message}")
                // A failure AFTER the credentials were accepted leaves a live session behind.
                // The screen said the sign-in failed and the app was signed in; the next
                // resolve would find an identity and go straight to the signed-in state without
                // the user doing anything. Whatever went wrong, the session does not outlive it.
                try { SupabaseAuth.signOut() } catch (signOutError: Exception) {
                    android.util.Log.w("AuthViewModel", "could not revoke the half session: ${signOutError.message}")
                }
                AccountSession.clear()
                // الدخول فشل بعد قبول بياناته: لا تبقى راية ملف سابق
                com.cinematixapp.app.data.ContentRepository.getInstance().refreshKidsMode()
                _authState.value = AuthState.Error("", messageRes = mapAuthError(e))
            } finally {
                // A cancelled coroutine used to leave the screen on Loading for ever, because
                // the rethrow skipped the only line that would have moved it.
                if (_authState.value == AuthState.Loading) _authState.value = AuthState.Idle
            }
        }
    }

    /**
     * التسجيل: اسم أول واسم عائلة منفصلان، والاسم الكامل اسم عرض للحساب.
     *
     * الحساب يُنشأ على الخادم ثم يدخل صاحبه فوراً بنفس البيانات، فلا يمرّ على
     * شاشة دخول ثانية. والملف الأول يكتبه الـ trigger باسم الحساب؛ وإن لم يصل
     * (شبكة، أو نسخة قديمة من الـ trigger) يُنشأ هنا حتى لا يدخل الحساب على
     * «لا يوجد ملف بعد».
     */
    fun signupUser(
        context: android.content.Context,
        firstName: String,
        lastName: String,
        email: String,
        pass: String
    ) {
        val first = firstName.trim()
        val last = lastName.trim()
        if (first.isBlank() || email.isBlank() || pass.isEmpty()) {
            _authState.value = AuthState.Error("", messageRes = R.string.auth_err_fields_required)
            return
        }
        if (first.length < com.cinematixapp.app.data.ProfileRepository.MIN_NAME) {
            _authState.value = AuthState.Error("", messageRes = R.string.auth_err_first_name_short)
            return
        }
        val fullName = listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ")

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                GatewayClient.createAccount(
                    email = email,
                    password = pass,
                    displayName = fullName
                )
                // The account exists from here on. If anything below throws, the message must
                // not say the sign-up failed: the user would retry and be told the address is
                // already registered, which reads as a broken app and is the second half of
                // the same lie as a report that thanks you for nothing.
                try {
                    SupabaseAuth.signIn(email, pass)
                } catch (signInError: Exception) {
                    android.util.Log.w("AuthViewModel", "account created, sign-in failed: ${signInError.message}")
                    _authState.value = AuthState.Error("", messageRes = R.string.auth_err_created_signin)
                    return@launch
                }
                // التسجيل ينشئ جلسة كما ينشئها الدخول، فكل مسار ينشئ جلسة يفتح
                // الباب الذي أغلقه الخروج. بلا هذا كان التسجيل على جهاز خرج منه
                // أحدٌ سابقاً يفشل بـ auth-user-missing ويهدم جلسته الجديدة.
                AccountSession.markSignedIn()
                try { PreferencesManager.getInstance(context).setSignedOutMarker(false) } catch (_: Exception) {}
                val identity = AccountSession.resolve()
                    ?: throw IllegalStateException("auth-user-missing")
                val uid = identity.uid

                val prefs = PreferencesManager.getInstance(context)
                prefs.saveAdminStatus(false)
                prefs.markAccountSeen(uid)

                // الاسم والبريد من التسجيل يُكتبان كما يُكتبان عند الدخول،
                // فتفتح صفحة المعلومات الشخصية على ما نعرفه بدل حقول فارغة.
                // الجنس لا يُجمَع في التسجيل أصلاً، فيبقى فارغاً حتى يختاره
                runCatching {
                    prefs.saveUserEmail(email)
                    prefs.saveUserName(first)
                    prefs.saveUserLastName(last)
                }

                val profiles = ProfileRepository.getInstance()
                val listed = profiles.refresh(context, uid).getOrDefault(emptyList())

                // ترتيب شاهد: الأساسي باسم الاسم الأول، ثم «أطفال» بمحتواه
                // المخصص وحده. وإن كان للحساب ملف أطفال أصلاً لا يُضاف ثانٍ
                if (listed.isEmpty()) {
                    val primary = profiles.create(
                        context = context,
                        uid = uid,
                        name = first.take(ViewingProfile.MAX_NAME),
                        avatarUrl = ProfileAvatars.default,
                        gender = "",
                        birthYear = "",
                        birthMonth = "",
                        isKids = false
                    )
                    if (primary.isFailure) {
                        android.util.Log.w(
                            "AuthViewModel",
                            "Primary profile not created: ${primary.exceptionOrNull()?.message}"
                        )
                    }
                }
                val afterSignup = profiles.cachedProfiles(prefs)
                if (afterSignup.isNotEmpty() && afterSignup.none { it.isKids } &&
                    profiles.canAddMore(prefs)
                ) {
                    val primaryId = prefs.activeProfileId()
                    val kids = profiles.create(
                        context = context,
                        uid = uid,
                        name = "أطفال",
                        avatarUrl = ProfileAvatars.default,
                        gender = "",
                        birthYear = "",
                        birthMonth = "",
                        isKids = true
                    )
                    if (kids.isSuccess) {
                        // create() يجعل الجديد نشطاً. الأساسي يعود نشطاً قبل
                        // خطوات التفضيل، وإلا عدّلها المستخدم على ملف الأطفال
                        profiles.switchTo(context, primaryId)
                    }
                }

                _currentUser.value = auth.currentUser
                _authState.value = AuthState.Success(auth.currentUser)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "sign-up failed: ${e.message}")
                _authState.value = AuthState.Error("", messageRes = mapAuthError(e))
            }
        }
    }

    /**
     * خروج كامل: جلسة Supabase ثم جلسة Firebase (لمن ما زال عليها)، ثم الحالة
     * المحلية التي كانت تُترك خلفها (معرّف الضيف، صفة الأدمن، نسخة قائمة
     * المشاهدة). بلا هذا يظهر حساب سابق على الجهاز بعد الخروج.
     */
    /**
     * الجهاز قال «لم أستطع إغلاق الجلسة». تُقرأ في شاشة الحساب كبوابة إلزامية:
     * جهاز لم تُغلق جلسته لا يمرّ إلى شاشة تقرأ أو تكتب باسم صاحبها السابق.
     */
    private val _signOutIncomplete = kotlinx.coroutines.flow.MutableStateFlow(false)
    val signOutIncomplete: kotlinx.coroutines.flow.StateFlow<Boolean> = _signOutIncomplete.asStateFlow()

    /**
     * مخرج من بوابة الخروج: الجهاز خرج محلياً فعلاً (AccountSession.clear)،
     * فالبوابة كانت تمنع الوصول بلا سبب — وبلا إنترنت كان لا مخرج منها إلا
     * إعادة تشغيل التطبيق. هذا يغلق الرسالة ويترك تصفية الجلسة على الخادم
     * معلّقة حتى يعود الاتصال، وتُعاد من [resumePendingSignOutCleanup].
     */
    fun continueSignedOutLocally(context: android.content.Context? = null) {
        _signOutIncomplete.value = false
        _authState.value = AuthState.Idle
        viewModelScope.launch {
            try {
                if (context != null) PreferencesManager.getInstance(context).setSignOutCleanupPending(true)
            } catch (e: Exception) {
                android.util.Log.w("AuthViewModel", "could not persist the pending sign-out cleanup: ${e.message}")
            }
            retryPendingSignOutCleanup(context)
        }
    }

    /**
     * تصفية الجلسة المؤجلة: تُنادى عند الإقلاع وبعد الخروج المحلي. محاولات
     * متباعدة، وكل محاولة تفشل تترك العلامة كما هي ليُعاد في المرة القادمة.
     */
    fun resumePendingSignOutCleanup(context: android.content.Context? = null) {
        viewModelScope.launch {
            val pending = try {
                context?.let { PreferencesManager.getInstance(it).signOutCleanupPending() } ?: false
            } catch (e: Exception) {
                false
            }
            if (pending) retryPendingSignOutCleanup(context)
        }
    }

    private suspend fun retryPendingSignOutCleanup(context: android.content.Context?) {
        repeat(6) { attempt ->
            try {
                SupabaseAuth.signOut()
                try {
                    context?.let { PreferencesManager.getInstance(it).setSignOutCleanupPending(false) }
                } catch (e: Exception) { /* العلامة تبقى، والمحاولة القادمة تكفي */ }
                return
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("AuthViewModel", "pending sign-out cleanup attempt ${attempt + 1} failed: ${e.message}")
                kotlinx.coroutines.delay(30_000L * (attempt + 1))
            }
        }
    }

    fun logoutUser(context: android.content.Context? = null) {
        val previousUid = AccountSession.cachedUid()
        viewModelScope.launch {
            // العلامة أولاً: لو انقطعت العملية بين المسح والكتابة لبقيت جلسة
            // حيّة بلا علامة ولا حاجز — وهي العلّة نفسها. العلامة أولاً تجعل
            // الحالة السيئة قابلة للاسترجاع بدل أن تكون غير مرئية.
            if (context != null) try {
                PreferencesManager.getInstance(context).setSignedOutMarker(true)
            } catch (e: Exception) {
                android.util.Log.w("AuthViewModel", "could not persist the sign-out marker: ${e.message}")
            }
            // Every step is wrapped, including the first. SupabaseAuth.signOut() used to be the
            // one unwrapped call and it is the first: offline it throws, and the throw left the
            // rest of the block unrun - no Firebase sign-out, no FCM detach, no local wipe - so
            // tapping sign out did nothing at all while the screen said it had.
            // الصف يُنهى أولاً وبالرمز الحالي: بعد signOut لا رمز، فيرد الخادم
            // 401 ويبقى الصف حياً في قائمة بقية الأجهزة
            context?.let { ctx ->
                // سقف قصير: الشبكة السيئة كانت تُبقي المستخدم منتظراً مهلة
                // البوابة قبل أن يخرج. الخروج نفسه فوري، والنداء يُترك خلفه
                runCatching {
                    kotlinx.coroutines.withTimeoutOrNull(2_500L) {
                        com.cinematixapp.app.data.SessionRegistry.end(
                            ctx,
                            com.cinematixapp.app.data.SessionRegistry.sessionId(ctx)
                        )
                    }
                }
                com.cinematixapp.app.data.SessionRegistry.forgetSession(ctx)
            }
            try {
                SupabaseAuth.signOut()
            } catch (e: Exception) {
                android.util.Log.w("AuthViewModel", "Supabase sign-out failed: ${e.message}")
            }
            try {
                auth.signOut()
            } catch (e: Exception) {
                android.util.Log.w("AuthViewModel", "Firebase sign-out failed: ${e.message}")
            }
            _currentUser.value = null
            _authState.value = AuthState.Idle
            // الخروج يزيل ملف الطفل النشط من الحساب: بلا هذا تبقى الراية على
            // قيمة الجلسة السابقة، فيدخل الكبير على كتالوج الطفل
            com.cinematixapp.app.data.ContentRepository.getInstance().refreshKidsMode()
            // The device is cleaned FIRST and the screens are told LAST.
            //
            // AccountSession is what every screen reads. Clearing it first told the account page
            // "there is no account" while the device still held the old profile, so the page
            // re-read that profile and rendered the signed-in layout with «مستخدم» on it - and
            // leaving the tab was the only way to see the login form, because that rebuilt the
            // screen from preferences that were by then empty. The clear itself was never the
            // problem: it happens below and always did. The order was.
            val ctx = context
            var wiped = ctx == null
            if (ctx != null) try {
                // الجهاز يفكّ ارتباطه بالإشعارات: بلا هذا تصل إشعارات الحساب
                // السابق إلى من يستخدم الجهاز بعده
                if (!previousUid.isNullOrEmpty()) {
                    try {
                        repository.syncFcmToken(previousUid, "")
                    } catch (e: Exception) {
                        android.util.Log.w("AuthViewModel", "FCM detach failed: ${e.message}")
                    }
                }
                // The topic subscription outlives the token: deleteToken() below fails on a
                // device with no network, and a device that signed out must not keep receiving
                // the previous account's broadcasts until the next launch re-subscribes. Both
                // are attempted, and neither failure stops the sign-out.
                try {
                    FirebaseMessaging.getInstance().unsubscribeFromTopic("all_users")
                } catch (e: Exception) {
                    android.util.Log.w("AuthViewModel", "FCM topic unsubscribe failed: ${e.message}")
                }
                try {
                    FirebaseMessaging.getInstance().deleteToken()
                } catch (e: Exception) {
                    android.util.Log.w("AuthViewModel", "FCM token delete failed: ${e.message}")
                }
                PreferencesManager.getInstance(ctx).saveFcmToken("")
                PreferencesManager.getInstance(ctx).clearAccountState()
                wiped = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "Clearing local account state failed: ${e.message}")
            }
            // الجلسة المحلية تُغلق دائماً، والقفل يُرفع على الهوية في كل الحالات: من
            // يحتاج الخروج يحتاج أن يكون خارجاً، ولحظة الحاجة إليه هي لحظة تسليم
            // الهاتف لشخص آخر. ما قد يفشل هو الإلغاء على الخادم أو مسح الملفات،
            // وكلاهما يُقال على الشاشة بدل أن يُبتلع.
            AccountSession.clear()
            val sessionLeft = try {
                SupabaseAuth.hasLocalSession()
            } catch (e: Exception) {
                // فحص فاشل ليس جلسة قائمة: يُقال إن الفحص فشل بدل أن يُبتلع
                // كأن الجلسة نظيفة.
                android.util.Log.e("AuthViewModel", "could not check the local session: ${e.message}")
                null
            }
            _signOutIncomplete.value = sessionLeft == true
            if (sessionLeft == true) {
                // الجلسة على هذا الجهاز لم تُمسح: يُقال بصراحة، والجهاز مقفل
                // على الهوية حتى دخول جديد (AccountSession.clear أعلاه).
                android.util.Log.e("AuthViewModel", "sign-out left a local session behind")
                _authState.value = AuthState.Error("", messageRes = R.string.auth_err_signout_incomplete)
            } else if (!wiped) {
                _authState.value = AuthState.Error("", messageRes = R.string.auth_err_signout_failed)
            }
        }
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }

    /**
     * الخطأ إلى جملة واحدة مفهومة.
     *
     * الترتيب مهم: كود البوابة أولاً (لأنه يصل داخل استثناء واحد يحمل كوده)،
     * ثم كود Supabase، ثم الشبكة. وحالة HTTP وحدها لا تعني شيئاً: 403 من
     * البوابة ليس باسورداً غلطاً أبداً.
     */
    private fun mapAuthError(e: Throwable): Int {
        if (e is GatewayException) {
            return when (e.code) {
                "invalid_email" -> R.string.auth_err_invalid_email
                "weak_password" -> R.string.auth_err_weak_password
                "already_registered" -> R.string.auth_err_already_registered
                "too_many" -> R.string.auth_err_too_many_device
                "not_available" -> R.string.auth_err_not_available
                "not_created" -> R.string.auth_err_not_created
                // رمز حاجز الخروج: كان يسقط إلى الرسالة العامة التي تقول
                // «تحقق من الاتصال»، وهي ليست السبب. يُقال السبب الحقيقي.
                "signed_out" -> R.string.auth_err_signed_out
                "no-session", "unauthenticated" -> R.string.auth_err_session_expired
                "not_owner" -> R.string.auth_err_not_owner
                else -> {
                    android.util.Log.e("AuthViewModel", "Unmapped gateway error: ${e.code} ${e.serverMessage}")
                    // وصلنا ردّ، فلا يجوز أن نقول «تحقّق من الاتصال»: الشبكة عملت.
                    // ما لا نعرفه لا نسمّيه؛ ونُبقي كلام البوابة نفسه في السجل.
                    R.string.auth_err_unexpected
                }
            }
        }
        val code = SupabaseAuth.errorCode(e)
        return when {
            code == "invalid_credentials" ->
                R.string.auth_err_wrong_password_hint
            // البريد غير المؤكد يُعامل كبيانات غلط: لا شاشة تأكيد تحجب الدخول
            code == "email_not_confirmed" || code == "user_not_found" ->
                R.string.auth_err_bad_credentials
            code == "email_address_invalid" || code == "validation_failed" ->
                R.string.auth_err_email_invalid
            code == "weak_password" -> R.string.auth_err_weak_password
            code == "user_already_exists" || code == "email_exists" ->
                R.string.auth_err_email_in_use
            code == "over_request_rate_limit" || code == "over_email_send_rate_limit" ->
                R.string.auth_err_too_many_short
            e is java.io.IOException -> R.string.auth_err_network
            else -> {
                // لا يُلحق نص الخادم الإنجليزي برسالة عربية
                android.util.Log.e("AuthViewModel", "Unmapped auth error: ${e.localizedMessage}")
                R.string.auth_err_unexpected
            }
        }
    }

    /**
     * إعادة التعيين لا تمرّ على رابط في الموقع: صفحة إعادة التعيين غير موجودة
     * بعد، فرابط في بريد كان سينتهي إلى صفحة فارغة — باب مغلق بوعد. الرسالة
     * تقول ما يحدث فعلاً، والباب الحقيقي هو أن نضع له باسورداً جديداً.
     */
    fun sendPasswordReset(email: String) {
        _resetMessage.value = R.string.auth_err_old_password_hint
    }

    /**
     * لا تحقق بريد يحجب أحداً: الحساب يُنشأ مؤكداً على الخادم، فالرسالة تقول
     * ذلك بدل إرسال رابط لا معنى له.
     */
    fun sendVerificationEmail() {
        _verificationMessage.value = R.string.auth_verified_already
    }

    fun clearVerificationMessage() {
        _verificationMessage.value = null
    }

    fun clearResetMessage() {
        _resetMessage.value = null
    }
}
