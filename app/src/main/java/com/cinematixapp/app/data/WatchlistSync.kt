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

    fun authUid(): String? = try {
        FirebaseAuth.getInstance().currentUser?.uid
    } catch (e: Exception) {
        null
    }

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
        scope.launch(Dispatchers.IO) {
            if (nowInList) {
                repository.addToWatchlist(uid, content)
            } else {
                repository.removeFromWatchlist(uid, content.safeId)
            }
        }
        return nowInList
    }

    /** تُنادى مرة عند الإقلاع: تهاجر قائمة الجهاز إلى الحساب إن كانت هذه أول مرة. */
    suspend fun migrateIfNeeded(prefs: PreferencesManager, repository: ContentDataSource) {
        val uid = authUid() ?: return
        val lastUid = prefs.lastWatchlistUid
        if (lastUid == uid) return

        if (lastUid != null) {
            // جهاز سبق أن دخل بحساب آخر: لا نرفع قائمة غيره إلى هذا الحساب
            prefs.lastWatchlistUid = uid
            return
        }

        val local = prefs.getMyList()
        val remote = withTimeoutOrNull(8000) { repository.getWatchlistFlow(uid).first() }
        if (remote == null) {
            // بلا شبكة ولا كاش: نؤجل، ولا نكتب شيئاً كي لا نفقد القائمة
            return
        }
        if (remote.isEmpty() && local.isNotEmpty()) {
            local.forEach { repository.addToWatchlist(uid, it) }
        } else if (remote.isNotEmpty()) {
            prefs.replaceMyList(remote)
        }
        prefs.lastWatchlistUid = uid
    }
}
