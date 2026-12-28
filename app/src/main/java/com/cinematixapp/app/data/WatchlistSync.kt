package com.cinematixapp.app.data

import com.cinematixapp.app.PreferencesManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * الجسر الوحيد بين القائمة المحلية وحساب Firebase.
 *
 * المحلي أولاً ودائماً: القائمة تُعرض من القرص بلا شبكة، ولا يعتمد ظهورها على
 * وصول أي شيء من الشبكة. الحساب نسخة ثانية تُكتب في الخلفية بلا انتظار.
 *
 * الهجرة مرة واحدة في عمر الجهاز: إن لم يُسجَّل دخول هنا من قبل وكانت قائمة
 * الحساب فارغة، تُرفع قائمة الجهاز. وإن سبق أن سُجّل دخول بحساب آخر، لا تُرفع
 * قائمة غيرنا إلى هذا الحساب.
 */
object WatchlistSync {

    /**
     * هل قراءة المصادقة تعمل؟ false تعني أن القائمة تُكتب محلياً وحدها.
     * كانت القراءة تُرجع null عند أي استثناء، فيُقرأ الفشل «غير مسجّل» ويصمت
     * المزامنة إلى الأبد بلا أن يعرف أحد.
     */
    private val _syncAvailable = kotlinx.coroutines.flow.MutableStateFlow(true)
    val syncAvailable: kotlinx.coroutines.flow.StateFlow<Boolean> = _syncAvailable

    fun authUid(): String? = try {
        val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
        _syncAvailable.value = true
        uid
    } catch (e: Exception) {
        _syncAvailable.value = false
        android.util.Log.e("WatchlistSync", "auth read failed: ${e.message}", e)
        null
    }

    /**
     * وجهة الكتابة في الحساب: الملف النشط. قائمة الحساب صارت لكل ملف، فبلا
     * معرّف ملف لا كتابة عن بُعد — والقائمة المحلية وحدها تبقى صحيحة.
     */
    fun profileId(prefs: PreferencesManager?): String = prefs?.activeProfileId() ?: ""

    /**
     * يقلب العضوية محلياً ثم يكتب الحالة الناتجة نفسها إلى الحساب.
     * الحساب قد يكون في حالة مختلفة (تسجيل دخول جديد، جهاز آخر)، فإرسال
     * "اقلب" إليه كان سيعكس النتيجة بدل أن يطابقها.
     */
    fun toggle(
        scope: CoroutineScope,
        repository: ContentDataSource,
        prefs: PreferencesManager?,
        content: Content
    ): Boolean {
        val local = prefs ?: return false
        val nowInList = !local.isInMyList(content.safeId)
        if (nowInList) local.addToMyList(content) else local.removeFromMyList(content.safeId)

        val uid = authUid() ?: return nowInList
        val profileId = profileId(local)
        if (profileId.isEmpty()) return nowInList
        scope.launch(Dispatchers.IO) {
            if (nowInList) {
                repository.addToWatchlist(uid, profileId, content)
            } else {
                repository.removeFromWatchlist(uid, profileId, content.safeId)
            }
        }
        return nowInList
    }

    /**
     * تُنادى مرة عند الإقلاع: قائمة الحساب القديمة تُنسخ إلى الملف النشط، ثم
     * تُرفع قائمة الجهاز إن كان هذا الملف لم يزامن على هذا الجهاز من قبل.
     *
     * كانت الحماية القديمة «لا ترفع قائمة غيرنا» شرطاً على آخر uid. صارت
     * بنيوية: مفتاح القائمة المحلية يحمل معرّف الملف، والقائمة تُمحى عند
     * الخروج، فما يُرفع هنا يخصّ هذا الملف دائماً. الشرط الباقي يحمي حالة
     * واحدة: حساب دخل على جهاز سبق أن دخل بحساب آخر.
     */
    suspend fun migrateIfNeeded(prefs: PreferencesManager, repository: ContentDataSource) {
        val uid = authUid() ?: return
        val profileId = prefs.activeProfileId()
        if (profileId.isEmpty()) return

        val marker = "$uid/$profileId"
        if (prefs.lastWatchlistUid == marker) return

        // 1) القائمة التي كانت على مستوى الحساب قبل الملفات تُنسخ لهذا الملف مرة واحدة
        repository.migrateAccountWatchlistToProfile(uid, profileId)

        val previousMarker = prefs.lastWatchlistUid
        val sameAccount = previousMarker != null && previousMarker.substringBefore('/') == uid

        val local = prefs.getMyList()
        val remote = try {
            // failOnError: فشل المستمع ليس قائمة فارغة، وإلا رُفعت القائمة
            // المحلية فوق حساب سليم لأن القراءة فشلت
            withTimeoutOrNull(8000) {
                repository.getWatchlistFlow(uid, profileId, failOnError = true).first()
            }
        } catch (e: Exception) {
            android.util.Log.e("WatchlistSync", "remote read failed: ${e.message}")
            null
        }
        if (remote == null) {
            // بلا شبكة ولا كاش: نؤجل، ولا نكتب شيئاً كي لا نفقد القائمة
            return
        }
        if (remote.isEmpty() && local.isNotEmpty() && (previousMarker == null || sameAccount)) {
            // نتيجة كل كتابة تُفحص: كان يُعلَّم «تمّت المزامنة» ولو فشلت كلها
            var allWritten = true
            local.forEach { item ->
                if (repository.addToWatchlist(uid, profileId, item).isFailure) allWritten = false
            }
            if (!allWritten) return
        } else if (remote.isNotEmpty()) {
            // دمج لا استبدال: الإضافات المحلية التي لم تُرفع بعد كانت تُمحى
            val merged = (remote + local).distinctBy { it.safeId }
            prefs.replaceMyList(merged)
            local.filter { l -> remote.none { it.safeId == l.safeId } }.forEach { item ->
                repository.addToWatchlist(uid, profileId, item)
            }
        }
        prefs.lastWatchlistUid = marker
    }
}
