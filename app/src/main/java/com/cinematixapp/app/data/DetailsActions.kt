package com.cinematixapp.app.data

/**
 * قرار صفّ الإجراءات في صفحة العمل: الإعلان، التنزيل، وهل العمل «قريباً».
 *
 * يُحسم مرة واحدة عند فتح الصفحة، من أول نسخة من العمل تعرف الجواب — وهي
 * الكارت، لأنه يحمل المفتاحين صريحين. وبعدها لا يُعاد حسابه من نسخة أخرى.
 *
 * السبب: الصفحة تُفتح من الكارت ثم يحلّ المستند محلّه. أي إعادة حساب عندها
 * تعني أن زرّاً قد يُرسم ثم يختفي أو يغيب ثم يظهر، وهو ما رآه على الشاشة.
 */
data class DetailsActions(
    val hasTrailer: Boolean,
    val hasDownload: Boolean,
    val isUpcoming: Boolean,
    /** عدد حلقات الموسم الأخير كما يعرفه الكارت، فلا يتغيّر عنوان التبويب */
    val episodeCount: Int
) {
    companion object {
        /** هل تحمل هذه النسخة جواباً؟ مفتاح غائب في الكارت = لا رأي بعد */
        fun knows(content: Content): Boolean =
            content.hasTrailerKnown && content.hasDownloadKnown

        fun of(content: Content): DetailsActions = DetailsActions(
            hasTrailer = content.hasTrailer,
            hasDownload = content.hasDownload,
            isUpcoming = content.isUpcoming,
            episodeCount = content.getMaxEpisodeNumber()
        )
    }
}

/**
 * حسم واحد لكل صفحة: أول نسخة تعرف الجواب تحسمه، وما بعدها لا يغيّره.
 *
 * `once` تعيد null حتى تصل نسخة تعرف — فلا يُحسم جواب من نسخة بلا رأي،
 * ولا يُرسم زر على تخمين. وبعد أول حسم تعيد الجواب نفسه دائماً.
 */
class ActionSettle {
    private var settled: DetailsActions? = null

    fun once(content: Content): DetailsActions? {
        settled?.let { return it }
        if (!DetailsActions.knows(content)) return null
        return DetailsActions.of(content).also { settled = it }
    }

    /** صفحة جديدة: حسم جديد */
    fun reset() {
        settled = null
    }

    /** ما حُسم فعلاً، أو null قبل أول حسم */
    fun current(): DetailsActions? = settled
}
