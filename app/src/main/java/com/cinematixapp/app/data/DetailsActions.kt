package com.cinematixapp.app.data

/**
 * قرار صفّ الإجراءات في صفحة العمل: الإعلان والتنزيل.
 *
 * يُحسب مرة واحدة عند فتح الصفحة، من أول نسخة من العمل تعرف الجواب — وهي
 * الكارت، لأنه يحمل المفتاحين صريحين. وبعدها لا يُعاد حسابه من نسخة أخرى.
 *
 * السبب: الصفحة تُفتح من الكارت، ثم يصل المستند فيحلّ محلّه. أي إعادة حساب
 * عندها تعني أن زرّاً قد يُرسم ثم يختفي أو يغيب ثم يظهر، وهو ما رآه على
 * الشاشة. الحسم مرة واحدة يجعل الصفّ يُرسم نهائياً من أول إطار.
 */
data class DetailsActions(
    val hasTrailer: Boolean,
    val hasDownload: Boolean
) {
    companion object {
        /** الجواب كما تعرفه نسخة العمل: الكارت والمستند يحملان نفس المفتاحين */
        fun of(content: Content): DetailsActions =
            DetailsActions(hasTrailer = content.hasTrailer, hasDownload = content.hasDownload)
    }
}

/**
 * حسم واحد لكل صفحة: أول جواب يصل يبقى، وما بعده لا يغيّره.
 *
 * `once` هي القاعدة كلها. تُستدعى مع كل نسخة من العمل، وتعيد الجواب الأول
 * دائماً، فحتى لو وصلت نسخة تقول غير ذلك لا يتغيّر الصفّ بعد رسمه.
 */
class ActionSettle {
    private var settled: DetailsActions? = null

    fun once(content: Content): DetailsActions =
        settled ?: DetailsActions.of(content).also { settled = it }

    /** صفحة جديدة: حسم جديد */
    fun reset() {
        settled = null
    }

    /** للاختبار والتشخيص: ما حُسم فعلاً، أو null قبل أول حسم */
    fun current(): DetailsActions? = settled
}
