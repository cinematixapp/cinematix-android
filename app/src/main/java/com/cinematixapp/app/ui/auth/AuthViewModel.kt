package com.cinematixapp.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.cinematixapp.app.PreferencesManager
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
                
                _currentUser.value = user
                _authState.value = AuthState.Success(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authState.value = AuthState.Error(mapFirebaseError(e))
            }
        }
    }

    fun signupUser(context: android.content.Context, name: String, email: String, pass: String) {
        if (name.isBlank() || email.isBlank() || pass.isEmpty()) {
            _authState.value = AuthState.Error("يرجى ملء جميع الحقول")
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            try {
                val result = auth.createUserWithEmailAndPassword(email, pass).await()
                
                // Update display name
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                result.user?.updateProfile(profileUpdates)?.await()

                val newUser = result.user
                    ?: throw IllegalStateException("auth-user-missing")
                // لا نعلن نجاح التسجيل ووثيقة المستخدم لم تُكتب: الحساب سيبقى بلا
                // users/{uid} وبلا حالة أدمن، وهذا أسوأ من رسالة خطأ. محاولة ثانية
                // سريعة، وإن فشلت يُصلَح النقص عند أول تسجيل دخول
                val created = repository.createUserProfile(newUser.uid, name, email) ||
                    repository.createUserProfile(newUser.uid, name, email)
                if (!created) {
                    throw IllegalStateException("profile-create-failed")
                }
                
                val prefs = PreferencesManager.getInstance(context)
                prefs.saveAdminStatus(false)

                _currentUser.value = auth.currentUser
                _authState.value = AuthState.Success(auth.currentUser)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _authState.value = AuthState.Error(mapFirebaseError(e))
            }
        }
    }

    fun logoutUser() {
        auth.signOut()
        _currentUser.value = null
        _authState.value = AuthState.Idle
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }

    private fun mapFirebaseError(e: Exception): String {
        val message = e.message ?: ""
        return when {
            message.contains("network-request-failed") -> "خطأ في الاتصال بالإنترنت"
            message.contains("user-not-found") -> "المستخدم غير موجود"
            message.contains("wrong-password") -> "كلمة المرور غير صحيحة"
            message.contains("email-already-in-use") -> "البريد الإلكتروني مستخدم بالفعل"
            message.contains("invalid-email") -> "بريد إلكتروني غير صالح"
            message.contains("weak-password") -> "كلمة المرور ضعيفة جداً"
            message.contains("profile-create-failed") ->
                "تم إنشاء الحساب لكن تعذّر حفظ ملفك الشخصي. سجّل الدخول وسيُستكمل تلقائياً"
            else -> "حدث خطأ غير متوقع: ${e.localizedMessage}"
        }
    }
}
