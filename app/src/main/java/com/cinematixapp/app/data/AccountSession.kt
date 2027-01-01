package com.cinematixapp.app.data

import com.cinematixapp.app.data.remote.SupabaseClient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * من هو المستخدم الآن، بسؤال واحد.
 *
 * بعد الانتقال إلى Supabase صار للجلسة مصدران: جلسة Supabase للحسابات التي سجّلت
 * الدخول من جديد، وجلسة Firebase لمن ما زال على جلسته القديمة حتى تنتهي. الشاشات
 * كانت تسأل Firebase مباشرة في أحد عشر موضعاً، فكان معنى «مَن المستخدم» يتغيّر
 * بتغيّر الموضع.
 *
 * هذا الكائن هو الجواب الوحيد: uid وبريد وحالة تأكيد، من Supabase إن وُجدت جلسة،
 * وإلا من Firebase. ولا يكتب شيئاً ولا يقرأ شبكة: يقرأ ما تحمله الجلستان فقط.
 */
object AccountSession {

    data class Identity(
        val uid: String,
        val email: String?,
        val emailVerified: Boolean,
        /** "supabase" أو "firebase": تُقرأ في التشخيص ولا تُعرض للمستخدم. */
        val source: String
    )

    /**
     * ثلاث حالات لا اثنتان: لم يُسأل بعد، داخل، خارج. الشاشة التي تعتمد على
     * الدخول لا ترسم شيئاً في الحالة الأولى، فلا تظهر بوابة الدخول لحظة على
     * من هو داخل ثم تختفي بعد وصول الجواب.
     */
    enum class Gate { Unknown, SignedIn, SignedOut }

    private val _gate = MutableStateFlow(Gate.Unknown)
    val gate: StateFlow<Gate> = _gate.asStateFlow()

    private val _identity = MutableStateFlow<Identity?>(null)

    // «لا جلسة» و«لم يُسأل بعد» كانا الجواب نفسه (null)، فصفحة الحساب ترسم
    // بوابة الدخول لحظة قبل أن تصل الجلسة: وميض شاشة الخروج لمن هو داخل
    private val _resolved = MutableStateFlow(false)
    val resolved: StateFlow<Boolean> = _resolved.asStateFlow()

    /**
     * بابه مغلق بعد الخروج حتى نجاح دخول جديد.
     *
     * resolve() كان يثق بأي جلسة يجدها، فجلسة نجت من انهيار أو من خروج فاشل
     * كانت تُحيي الهوية عند أول ON_RESUME أو إقلاع، بلا رسالة وبلا علم أحد.
     * فحص الخروج على شاشة الحساب يعالج الأمر ما دامت الشاشة معروضة فقط؛
     * هذه العلامة تعالج الباقي. تُرفع في clear() ولا تُخفض إلا بدخول ناجح.
     */
    @Volatile
    private var signedOutBlock = false
    val identity: StateFlow<Identity?> = _identity.asStateFlow()

    /** يُقرأ في المسارات غير التفاعلية: uid أو null. */
    suspend fun uid(): String? = resolve()?.uid

    suspend fun email(): String? = resolve()?.email

    /**
     * أحدث جواب متاح. Supabase أولاً لأنها المصدر بعد الانتقال، ثم Firebase.
     * لا تُخزَّن النتيجة في حقل ثابت: الجلستان تتغيّران، والقراءة رخيصة.
     */
    suspend fun resolve(): Identity? {
        if (signedOutBlock) {
            _identity.value = null
            _resolved.value = true
            _gate.value = Gate.SignedOut
            return null
        }
        val supabaseUid = SupabaseClient.currentUserIdOrNull()
        if (!supabaseUid.isNullOrBlank()) {
            val identity = Identity(
                uid = supabaseUid,
                email = SupabaseClient.currentUserEmailOrNull(),
                // Supabase لا يعطي هنا علماً بالتأكيد؛ الحساب المؤكد هو ما يسمح
                // بالدخول أصلاً، فلا يُبنى على هذا الحقل قرار
                emailVerified = true,
                source = "supabase"
            )
            _identity.value = identity
            _resolved.value = true
            _gate.value = Gate.SignedIn
            return identity
        }
        val firebaseUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (e: Exception) {
            null
        } ?: run {
            // لا جلسة في سوبابيز ولا في فايربيس. لكن «لا جلسة الآن» ليست
            // «خرج»: قراءة الجلسة تفشل لحظياً أثناء تجديد الرمز أو عند عودة
            // التطبيق إلى الواجهة، وكان ذلك يُنزل هوية قائمة إلى null فتُرسم
            // بوابة الدخول لثوانٍ ثم تختفي. الهوية القائمة تبقى حتى يُثبت
            // الخروج نفسه (clear) أو حتى لا تكون هناك هوية سابقة أصلاً
            _resolved.value = true
            if (_identity.value != null) return _identity.value
            _gate.value = Gate.SignedOut
            return null
        }
        val identity = Identity(
            uid = firebaseUser.uid,
            email = firebaseUser.email,
            emailVerified = firebaseUser.isEmailVerified,
            source = "firebase"
        )
        _identity.value = identity
        _resolved.value = true
        _gate.value = Gate.SignedIn
        return identity
    }

    /**
     * نفس الجواب لكن بلا suspend، للمواضع التي لا تستطيع الانتظار: يُقرأ
     * المخزون أولاً (جلسة Supabase المحمّلة، ثم آخر جواب)، ثم Firebase إن لم
     * يكن هناك شيء. هذا هو الترتيب نفسه الذي في [resolve]، لا ترتيب ثانٍ.
     */
    fun cachedUid(): String? =
        if (signedOutBlock) null
        else SupabaseClient.cachedUserIdOrNull()
            ?: _identity.value?.uid
            ?: firebaseUser()?.uid

    /** بريد المستخدم من الجلسة المحمّلة أو من Firebase، بلا suspend. */
    fun cachedEmail(): String? =
        if (signedOutBlock) null
        else SupabaseClient.cachedUserEmailOrNull()
            ?: _identity.value?.email
            ?: firebaseUser()?.email

    private fun firebaseUser(): com.google.firebase.auth.FirebaseUser? = try {
        FirebaseAuth.getInstance().currentUser
    } catch (e: Exception) {
        null
    }

    /** يُنادى بعد الخروج: لا جلسة على أي من المصدرين، والباب مغلق حتى دخول جديد. */
    fun clear() {
        _identity.value = null
        signedOutBlock = true
    }

    /**
     * يُنادى عند الإقلاع بالعلامة المخزّنة، قبل أي resolve. المستخدم الذي لم
     * يخرج لا تكون العلامة عنده، فلا يتغيّر شيء في مساره.
     */
    fun restoreSignedOutBlock(marked: Boolean) {
        if (!marked) return
        signedOutBlock = true
        // رفع الحاجز هو نفسه نسيان الهوية: خطوة الإقلاع تعمل في كوروتين خلف
        // خطوات أخرى، وقد تُركَّب شاشة الحساب قبلها فتقرأ هوية سابقة. لو
        // بقيت في الحالة لظلّت الشاشة تعرضها بعد أن صار resolve() يعيد null.
        _identity.value = null
    }

    /**
     * هل الجهاز في حالة «خارج الحساب»؟ تقرأها مسارات الكتابة.
     *
     * الحاجز يمنع التطبيق من قراءة هوية، لكن عميل Supabase يحمل جلسته ويضع
     * رمزها على كل طلب. فجهاز قيل له «لم تُغلق الجلسة» كان لا يزال يكتب
     * باسم الحساب السابق. مسارات الكتابة تسأل هذا قبل أن ترسل.
     */
    fun isBlocked(): Boolean = signedOutBlock

    /** يُنادى بعد دخول ناجح: الباب يُفتح من جديد. */
    fun markSignedIn() {
        signedOutBlock = false
    }
}
