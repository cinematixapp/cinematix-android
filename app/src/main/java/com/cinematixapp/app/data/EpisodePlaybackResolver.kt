package com.cinematixapp.app.data

/**
 * نقطة واحدة تُنتج الحلقة التي ستُشغَّل، من معرّفين نصّيين فقط.
 *
 *  - المدخل اثنان: معرّف العمل ومعرّف الحلقة، كلاهما نصّ دقيق.
 *  - القراءة واحدة: صفّ العمل من سوبابيز، ثم الحلقة داخله بمعرّفها.
 *  - لا كاش، ولا فهرس، ولا «آخر حلقة معروفة»، ولا خريطة تُعيد كائناً آخر.
 *  - ما يُعاد هو الحلقة نفسها التي طُلبت، أو فشل مكتوب. لا استبدال.
 *  - المحاولة محدودة: محاولتان، والفشل بعدهما خطأ يُقال، لا انتظار.
 *
 * ومعرّف العمل قد يصل خطأً كمعرّف حلقة (مسار «متابعة المشاهدة» كان يبني
 * `content=<episodeId>`). عندها لا صفّ يُقرأ، ولا يصحّ أن نقول «المصدر غير
 * متاح» على حلقة سليمة: يُشتقّ العمل من معرّف الحلقة مرة واحدة، ويُعاد
 * الاستعلام به. هذا المعرّف الذي كان مع المتصل أصلاً، لا مصدر ثانٍ.
 */
class EpisodePlaybackResolver(
    private val fetchEpisodes: suspend (contentId: String) -> List<Episode>?,
    private val resolveSeriesForEpisode: (suspend (episodeId: String) -> String?)? = null,
    private val attempts: Int = DEFAULT_ATTEMPTS,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val sleep: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) }
) {

    sealed class Result {
        /** الحلقة المطلوبة نفسها، من صفّ عملها. */
        data class Playable(val episode: Episode) : Result()

        /** فشل مكتوب: يُعرض للمستخدم، ولا يُشغَّل شيء بالنيابة. */
        data class Failed(
            val reason: Reason,
            val tappedId: String,
            val contentId: String,
            val resolvedId: String? = null,
            val attempts: Int = 0
        ) : Result() {
            enum class Reason {
                /** لا معرّف عمل: لا نعرف أين نقرأ. */
                CONTENT_ID_MISSING,

                /** لا معرّف حلقة: لا شيء نطلبه. */
                EPISODE_ID_MISSING,

                /** قراءة الصفّ فشلت في كل المحاولات. */
                READ_FAILED,

                /** الصفّ قُرئ، ولا حلقة بهذا المعرّف. */
                EPISODE_MISSING,

                /** قُرئت حلقة، لكنها ليست المطلوبة: يُرفض التشغيل ويُسجَّل الاثنان. */
                ID_MISMATCH,

                /**
                 * الحلقة المطلوبة نفسها مكرّرة في الصفّ: خطأ بيانات، ولا يُختار
                 * أحد الاثنين بصمت. الحلقات الأخرى في العمل لا تتأثر.
                 */
                DUPLICATE_EPISODE_KEY
            }
        }
    }

    suspend fun resolve(contentId: String, episodeId: String): Result {
        val content = contentId.trim()
        val tapped = episodeId.trim()
        if (content.isEmpty()) {
            return Result.Failed(Result.Failed.Reason.CONTENT_ID_MISSING, tapped, content)
        }
        if (tapped.isEmpty()) {
            return Result.Failed(Result.Failed.Reason.EPISODE_ID_MISSING, tapped, content)
        }

        var candidate = content
        var derived = false
        val seriesLookup = resolveSeriesForEpisode
        while (true) {
            val outcome = attempt(candidate, tapped)
            // معرّف عمل لا صفّ له: يُشتقّ من الحلقة مرة واحدة، لا مراراً
            if (outcome is Result.Failed &&
                outcome.reason == Result.Failed.Reason.READ_FAILED &&
                !derived &&
                seriesLookup != null
            ) {
                derived = true
                val series = runCatching { seriesLookup.invoke(tapped) }.getOrNull()
                if (!series.isNullOrBlank() && series.trim() != candidate) {
                    candidate = series.trim()
                    continue
                }
            }
            return outcome
        }
    }

    private suspend fun attempt(content: String, tapped: String): Result {
        var reason = Result.Failed.Reason.READ_FAILED
        var attempt = 0
        while (attempt < attempts) {
            if (attempt > 0) sleep(retryDelayMs)
            attempt++
            val episodes = fetchEpisodes(content)
            if (episodes == null) {
                reason = Result.Failed.Reason.READ_FAILED
                continue
            }

            // التكرار يُحكم على الحلقة المطلوبة وحدها: صفّ فيه معرّف مكرّر
            // لحلقة أخرى لا يمنع تشغيل هذه. الحلقات الأخرى تبقى تعمل،
            // والمطلوبة المكرّرة تفشل بصوت عالٍ
            val tappedKey = EpisodePlaybackGate.canonical(tapped)
            val occurrences = episodes.count { EpisodePlaybackGate.canonical(it.safeId) == tappedKey }
            if (occurrences > 1) {
                return Result.Failed(
                    Result.Failed.Reason.DUPLICATE_EPISODE_KEY,
                    tapped,
                    content,
                    tappedKey,
                    attempt
                )
            }

            val exact = episodes.firstOrNull { EpisodePlaybackGate.sameId(tapped, it.safeId) }
            if (exact == null) {
                reason = Result.Failed.Reason.EPISODE_MISSING
                continue
            }
            // البوابة الأخيرة: نفس الحلقة أو لا شيء
            return when (val gate = EpisodePlaybackGate.accept(tapped, exact)) {
                is EpisodePlaybackGate.Resolution.Accepted ->
                    Result.Playable(gate.episode.copy(seriesId = content))
                is EpisodePlaybackGate.Resolution.Mismatch ->
                    Result.Failed(Result.Failed.Reason.ID_MISMATCH, tapped, content, gate.resolvedId, attempt)
                EpisodePlaybackGate.Resolution.Missing ->
                    Result.Failed(Result.Failed.Reason.EPISODE_MISSING, tapped, content, null, attempt)
            }
        }
        return Result.Failed(reason, tapped, content, null, attempt)
    }

    companion object {
        /** محاولتان: الأولى، ثم واحدة بعد فاصل قصير. الفشل بعدهما يُقال. */
        const val DEFAULT_ATTEMPTS = 2
        const val DEFAULT_RETRY_DELAY_MS = 400L
    }
}
