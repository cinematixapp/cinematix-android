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
        try {
            SupabaseClient.client.auth.signOut()
        } catch (e: Exception) {
            android.util.Log.w("SupabaseAuth", "sign-out failed: ${e.message}")
        }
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
