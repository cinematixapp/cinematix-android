package com.cinematixapp.app.data.remote

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email

/**
 * الدخول على Supabase: باب واحد.
 *
 * التسجيل لا يمرّ من هنا: تسجيل الحسابات مغلق في المشروع، فيُنشأ الحساب عبر
 * البوابة (create_account) ثم يدخل صاحبه بنفس البريد وكلمة المرور على هذا
 * الباب. فلا يوجد في التطبيق طريقان للدخول، ولا يُجرَّب الباسورد على Firebase.
 *
 * رموز الخطأ تُقرأ كما يعيدها الخادم (`invalid_credentials`،
 * `email_not_confirmed`، ...) ولا تُترجم إلى كلام عام هنا: الشاشة هي التي تقرر
 * الجملة، لأن الخطأ نفسه قد يحتاج جملة مختلفة في شاشة الدخول عنها في التسجيل.
 */
object SupabaseAuth {

    /** يرمي [AuthRestException] عند رفض بيانات الدخول، و[Exception] عند انقطاع الشبكة. */
    suspend fun signIn(email: String, password: String) {
        SupabaseClient.client.auth.signInWith(Email) {
            this.email = email.trim().lowercase()
            this.password = password
        }
    }

    /**
     * خروج من الجلسة المحلية وحدها. الجلسة تُلغى على هذا الجهاز، ولا تُلغى
     * جلسات الأجهزة الأخرى للحساب نفسه.
     */
    suspend fun signOut() {
        var requestFailed = false
        try {
            SupabaseClient.client.auth.signOut()
        } catch (e: Exception) {
            requestFailed = true
            android.util.Log.w("SupabaseAuth", "sign-out request failed: ${e.message}")
        }
        // الجلسة المحلية تُمسح مهما حدث. الخروج لا يجوز أن يعتمد على نجاح طلب
        // شبكة: من يحتاج الخروج يحتاج أن يكون خارجاً، وأسوأ ما في هذا الملف
        // كان جلسة تبقى حيّة بعد زرّ خروج ناجح على الشاشة.
        try {
            SupabaseClient.client.auth.clearSession()
        } catch (e: Exception) {
            android.util.Log.e("SupabaseAuth", "could not clear the local session: ${e.message}")
        }
        if (requestFailed) {
            android.util.Log.w("SupabaseAuth", "signed out locally; the server-side revoke failed")
        }
    }

    /**
     * هل بقيت جلسة على هذا الجهاز بعد محاولة الخروج؟ يُقرأ للتحقق لا للافتراض.
     * ثلاث حالات: true، false، وnull إذا فشل الفحص نفسه — والفشل ليس جلسة
     * نظيفة، فإرجاع false عنه كان يجعل التحذير الصادق لا يظهر أبداً.
     */
    suspend fun hasLocalSession(): Boolean? = try {
        SupabaseClient.client.auth.currentSessionOrNull() != null
    } catch (e: Exception) {
        android.util.Log.w("SupabaseAuth", "could not read the local session: ${e.message}")
        null
    }

    /** رابط إعادة تعيين كلمة المرور. redirectUrl فارغ: يُستخدم Site URL للمشروع. */
    suspend fun requestPasswordReset(email: String) {
        SupabaseClient.client.auth.resetPasswordForEmail(email.trim().lowercase(), null)
    }

    /** كود الخطأ الخام من Supabase، أو "" إن لم يكن خطأ مصادقة. */
    fun errorCode(e: Throwable): String = (e as? AuthRestException)?.error.orEmpty()

    /** حالة HTTP: 400 لبيانات غلط، 429 لمحاولات كثيرة. صفر لغير خطأ مصادقة. */
    fun statusCode(e: Throwable): Int = (e as? AuthRestException)?.statusCode ?: 0
}
