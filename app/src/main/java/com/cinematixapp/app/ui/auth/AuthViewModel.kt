package com.cinematixapp.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import com.cinematixapp.app.ui.account.ProfileAvatars
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    data class Success(val user: FirebaseUser?) : AuthState()
    data class Error(val message: String) : AuthState()
}

class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()
    private val repository: com.cinematixapp.app.data.ContentDataSource =
        com.cinematixapp.app.data.DataSource.get()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _resetMessage = MutableStateFlow<String?>(null)
    val resetMessage: StateFlow<String?> = _resetMessage.asStateFlow()

    // رسائل التوثيق منفصلة عن رسائل الدخول: الأولى تخصّ شاشة الحساب،
    // والثانية شاشة الدخول، ولو اشتركا لظهرت رسالة في شاشة لم تطلبها
    private val _verificationMessage = MutableStateFlow<String?>(null)
    val verificationMessage: StateFlow<String?> = _verificationMessage.asStateFlow()

    fun loginUser(context: android.content.Context, email: String, pass: String) {
        if (email.isBlank() || pass.isEmpty()) {
            _authState.value = AuthState.Error("يرجى إدخال البريد الإلكتروني وكلمة المرور")
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val result = auth.signInWithEmailAndPassword(email, pass).await()
                val user = result.user
                    ?: throw IllegalStateException("auth-user-missing")

                // ثلاث حالات لا تُخلط: وثيقة موجودة، غائبة فعلاً، أو فشل قراءة.
                // الإصلاح يعمل في حالة الغياب وحدها، فلا يكتب فوق وثيقة قائمة
                // لأن القراءة فشلت بصلاحيات أو بنوع حقل
                var profile: com.cinematixapp.app.data.UserProfile? = null
                var profileAbsent = false
                try {
                    profile = repository.fetchUserProfile(user.uid)
                    profileAbsent = profile == null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("AuthViewModel", "Profile read failed: ${e.message}")
                }
                if (profileAbsent) {
                    // حساب سُجّل ووثيقته لم تُكتب (انقطاع أثناء التسجيل): تُنشأ هنا
                    repository.createUserProfile(
                        user.uid,
                        user.displayName ?: "",
                        user.email ?: ""
                    )
                }
                val prefs = PreferencesManager.getInstance(context)
                if (profile != null) {
                    prefs.saveAdminStatus(profile.isAdmin)
                } else if (profileAbsent) {
                    prefs.saveAdminStatus(false)
                }
                // أساس قاعدة الاستحواذ: جهاز دخل بحسابين لا يُنسب سجل مشاهدة
                // واحد منهما لأول ملف أُنشئ عليه
                prefs.markAccountSeen(user.uid)

                // ملفات الحساب تُجلب عند الدخول: الشاشات تقرأ اسم الملف من
                // الجهاز، وبلا هذا يبقى الاسم فارغاً على جهاز جديد فيظهر
                // الحساب كأنه زائر
                ProfileRepository.getInstance().refresh(context, user.uid)

                _currentUser.value = user
                _authState.value = AuthState.Success(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authState.value = AuthState.Error(mapFirebaseError(e))
            }
        }
    }

    /**
     * التسجيل: اسم أول واسم عائلة منفصلان (كما في شاهد)، والاسم الكامل يُحفظ
     * اسم عرض للحساب، وأول ملف يأخذ الاسم الأول وحده.
     *
     * الملف الأول يُنشأ هنا لا في الشاشة التالية: من يسجّل ولا يمرّ على خطوات
     * الإعداد يجب أن يجد ملفاً باسمه حين يفتح «من يشاهد؟». وإن كان للحساب
     * ملف على الموقع فذاك ملفه، ولا يُنشأ ثانٍ بجانبه.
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
            _authState.value = AuthState.Error("يرجى ملء جميع الحقول")
            return
        }
        // نفس شرط اسم الملف، وقبل إنشاء الحساب: التحقق في المستودع وحده كان
        // يترك حساباً أُنشئ فعلاً بلا ملف أساسي
        if (first.length < com.cinematixapp.app.data.ProfileRepository.MIN_NAME) {
            _authState.value = AuthState.Error("الاسم الأول يجب أن يكون حرفين على الأقل")
            return
        }
        val fullName = listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ")

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val result = auth.createUserWithEmailAndPassword(email, pass).await()

                // Update display name
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(fullName)
                    .build()
                result.user?.updateProfile(profileUpdates)?.await()

                val newUser = result.user
                    ?: throw IllegalStateException("auth-user-missing")
                // لا نعلن نجاح التسجيل ووثيقة المستخدم لم تُكتب: الحساب سيبقى بلا
                // users/{uid} وبلا حالة أدمن، وهذا أسوأ من رسالة خطأ. محاولة ثانية
                // سريعة، وإن فشلت يُصلَح النقص عند أول تسجيل دخول
                val created = repository.createUserProfile(newUser.uid, fullName, email) ||
                    repository.createUserProfile(newUser.uid, fullName, email)
                if (!created) {
                    throw IllegalStateException("profile-create-failed")
                }

                val prefs = PreferencesManager.getInstance(context)
                prefs.saveAdminStatus(false)
                prefs.markAccountSeen(newUser.uid)

                // ترتيب الموقع: الحساب أولاً، ثم ملف واحد افتراضي غير مخصص
                // للأطفال مع الحساب. وإن كان على الجهاز ملف جهازي فهو يُرقّى
                // إلى الملف الأول بدل إنشاء ملف ثانٍ يحمل اسمه
                val profiles = ProfileRepository.getInstance()
                val localProfileId = prefs.activeProfileId().takeIf { it.startsWith("local_") }

                if (profiles.siteProfiles(context, newUser.uid).isNotEmpty()) {
                    // للحساب ملف على الموقع: يُقرأ ويُستوعب في مخزن التطبيق
                    // بدل إنشاء ملف جديد بجانبه
                    profiles.refresh(context, newUser.uid)
                } else {
                    val promoted = profiles.promoteLocalProfile(context, newUser.uid, localProfileId)
                    if (promoted == null) {
                        val profileName = first.take(ViewingProfile.MAX_NAME)
                        val primary = profiles.create(
                            context = context,
                            uid = newUser.uid,
                            name = profileName,
                            avatarUrl = ProfileAvatars.default,
                            gender = "",
                            birthYear = "",
                            birthMonth = "",
                            isKids = false
                        )
                        if (primary.isFailure) {
                            // بلا شبكة أو برفض من القاعدة: ملف محلي بالاسم نفسه
                            // حتى لا يدخل الحساب على شاشة «لا يوجد ملف بعد»
                            android.util.Log.w(
                                "AuthViewModel",
                                "Primary profile not created: ${primary.exceptionOrNull()?.message}"
                            )
                            profiles.create(
                                context = context,
                                uid = null,
                                name = profileName,
                                avatarUrl = ProfileAvatars.default,
                                gender = "",
                                birthYear = "",
                                birthMonth = "",
                                isKids = false
                            )
                        }
                    }
                }

                // شكل شاهد: الحساب الجديد يحمل ملفين لا ملفاً — الأساسي باسم
                // الاسم الأول، و«أطفال» بمحتواه المخصص وحده. وإن كان للحساب
                // ملف أطفال أصلاً (حساب موقع مثلاً) لا يُضاف ثانٍ
                val afterSignup = profiles.cachedProfiles(prefs)
                if (afterSignup.isNotEmpty() && afterSignup.none { it.isKids } &&
                    profiles.canAddMore(prefs)
                ) {
                    val primaryId = prefs.activeProfileId()
                    val kids = profiles.create(
                        context = context,
                        uid = newUser.uid,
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
                    } else {
                        android.util.Log.w(
                            "AuthViewModel",
                            "Kids profile not created: ${kids.exceptionOrNull()?.message}"
                        )
                    }
                }

                // تحقق البريد يُرسل ولا يحجب: حساب ببريد غير مؤكد يعمل كاملاً
                try {
                    newUser.sendEmailVerification()
                } catch (e: Exception) {
                    android.util.Log.w("AuthViewModel", "Verification email not sent: ${e.message}")
                }

                _currentUser.value = auth.currentUser
                _authState.value = AuthState.Success(auth.currentUser)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authState.value = AuthState.Error(mapFirebaseError(e))
            }
        }
    }

    /**
     * خروج كامل: جلسة Firebase أولاً، ثم الحالة المحلية التي كانت تُترك خلفها
     * (معرّف الضيف، صفة الأدمن، نسخة قائمة المشاهدة). بلا هذا يظهر حساب سابق
     * على الجهاز بعد الخروج.
     */
    fun logoutUser(context: android.content.Context? = null) {
        val previousUid = auth.currentUser?.uid
        // التوكن بيتاخد قبل signOut: النداء اللي بيمسح الرمز من السيرفر محتاج توكن صالح،
        // وبعد signOut مفيش توكن خالص. الـTask بيتحل جوه الكوروتين تحت.
        val detachToken = if (!previousUid.isNullOrEmpty()) auth.currentUser?.getIdToken(false) else null
        auth.signOut()
        _currentUser.value = null
        _authState.value = AuthState.Idle
        val ctx = context ?: return
        viewModelScope.launch {
            try {
                // الجهاز يفكّ ارتباطه بالإشعارات: بلا هذا تصل إشعارات الحساب
                // السابق إلى من يستخدم الجهاز بعده. الجهاز الآخر للحساب نفسه
                // يعيد تسجيل رمزه عند أول إقلاع، لأن الرمز يُزامن عند الإقلاع
                if (detachToken != null) {
                    try {
                        val token = detachToken.await().token
                        if (!token.isNullOrEmpty()) repository.clearFcmToken(token)
                    } catch (e: Exception) {
                        android.util.Log.w("AuthViewModel", "FCM detach failed: ${e.message}")
                    }
                }
                try {
                    FirebaseMessaging.getInstance().deleteToken()
                } catch (e: Exception) {
                    android.util.Log.w("AuthViewModel", "FCM token delete failed: ${e.message}")
                }
                PreferencesManager.getInstance(ctx).saveFcmToken("")
                PreferencesManager.getInstance(ctx).clearAccountState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "Clearing local account state failed: ${e.message}")
            }
        }
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }

    /**
     * الرموز لا الرسائل. `errorCode` يعيد ERROR_* بأحرف كبيرة وشرطات سفلية،
     * وما كان يُفحص هنا نصّ الرسالة الإنجليزي، فلا يتحقق شرط أبداً ويسقط كل
     * خطأ إلى جملة Firebase الإنجليزية. النص المطبَّع يقبل الشكلين: القديم
     * بشرطات (wrong-password) والجديد (ERROR_WRONG_PASSWORD).
     */
    private fun mapFirebaseError(e: Exception): String {
        val code = (e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode
            ?.uppercase()?.replace('-', '_') ?: ""
        return when {
            code.contains("NETWORK_REQUEST_FAILED") -> "خطأ في الاتصال بالإنترنت"
            code.contains("USER_NOT_FOUND") -> "المستخدم غير موجود"
            code.contains("WRONG_PASSWORD") || code.contains("INVALID_CREDENTIAL") ||
                code.contains("INVALID_LOGIN_CREDENTIALS") -> "كلمة المرور غير صحيحة"
            code.contains("EMAIL_ALREADY_IN_USE") -> "البريد الإلكتروني مستخدم بالفعل"
            code.contains("INVALID_EMAIL") -> "بريد إلكتروني غير صالح"
            code.contains("WEAK_PASSWORD") -> "كلمة المرور ضعيفة جداً"
            code.contains("TOO_MANY_REQUESTS") -> "محاولات كثيرة، حاول بعد قليل"
            e.message?.contains("profile-create-failed") == true ->
                "تم إنشاء الحساب لكن تعذّر حفظ ملفك الشخصي. سجّل الدخول وسيُستكمل تلقائياً"
            else -> {
                // لا يُلحق نص Firebase الإنجليزي برسالة عربية: كان يظهر
                // للمستخدم في كل خطأ غير مصنّف
                android.util.Log.e("AuthViewModel", "Unmapped auth error: ${e.localizedMessage}")
                "تعذّر إتمام العملية. تحقّق من الاتصال وحاول مرة أخرى"
            }
        }
    }

    /** رابط إعادة تعيين كلمة المرور. بلا بريد صالح لا نرسل ولا نرمي استثناء. */
    fun sendPasswordReset(email: String) {
        val address = email.trim()
        if (address.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            _resetMessage.value = "اكتب بريدك الإلكتروني أولاً ثم اضغط «نسيت كلمة السر»"
            return
        }
        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(address).await()
                _resetMessage.value = "أرسلنا رابط إعادة التعيين إلى $address"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _resetMessage.value = mapFirebaseError(e)
            }
        }
    }

    /**
     * إعادة إرسال رابط التحقق. لا يحجب شيئاً، ولا يغيّر حالة الدخول، ولا
     * يُرسل لحساب مؤكَّد أصلاً: الرسالة نفسها تقول ذلك بدل إرسال بلا معنى.
     */
    fun sendVerificationEmail() {
        val user = auth.currentUser ?: return
        if (user.isEmailVerified) {
            _verificationMessage.value = "بريدك مؤكَّد بالفعل"
            return
        }
        viewModelScope.launch {
            try {
                user.sendEmailVerification()
                _verificationMessage.value =
                    "بعتنالك لينك التوثيق على ${user.email ?: "بريدك"}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _verificationMessage.value = mapFirebaseError(e)
            }
        }
    }

    fun clearVerificationMessage() {
        _verificationMessage.value = null
    }

    fun clearResetMessage() {
        _resetMessage.value = null
    }
}
