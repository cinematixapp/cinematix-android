package com.cinematixapp.app.data

/**
 * قاعدة واحدة تحدّد سجلّ تنزيل ميتاً — قابلة للاختبار بلا ملفات ولا أندرويد.
 *
 * السجلّ الميت هو ما لا ملف مكتمل له **ولا** ملف حالة أجزاء. وجود ملف الحالة
 * يعني تنزيلاً قائماً لم يكتمل: ملفه المكتمل غائب لأن ذلك تعريف «لم يكتمل
 * بعد»، لا لأن السجلّ مات. لذلك لا يُمسّ.
 */
object DownloadPurgePolicy {

    fun isDead(hasSegmentedState: Boolean, hasFile: Boolean): Boolean =
        !hasSegmentedState && !hasFile
}
