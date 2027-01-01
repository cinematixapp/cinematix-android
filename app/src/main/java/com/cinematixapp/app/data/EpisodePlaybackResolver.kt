package com.cinematixapp.app.data

/**
 * نقطة واحدة تُنتج الحلقة التي ستُشغَّل، من معرّفين نصّيين فقط.
 *
 * الشكل القديم كان يقرأ الحلقة من الكاش، ثم من الفهرس، ثم من الصفّ، ثم من
 * الخريطة المدمجة — أربعة مصادر يمكن أن يعود كلٌّ منها بحلقة مختلفة، وفحص
 * واحد على فرعٍ واحد. هنا:
 *
 *  - المدخل اثنان لا ثالث: معرّف العمل ومعرّف الحلقة، كلاهما نصّ دقيق.
 *  - القراءة واحدة: صفّ العمل من سوبابيز، ثم الحلقة داخله بمعرّفها.
 *  - لا كاش، ولا فهرس، ولا «آخر حلقة معروفة»، ولا خريطة تُعيد كائناً آخر.
 *  - ما يُعاد هو الحلقة نفسها التي طُلبت، أو فشل مكتوب. لا استبدال.
 *  - المحاولة محدودة: محاولتان، والفشل بعدهما خطأ يُقال، لا انتظار.
 *
 * الدوال مُمرَّرة من الخارج (fetchEpisodes) لتُختبر القاعدة بلا شبكة.
 */
class EpisodePlaybackResolver(
    private val fetchEpisodes: suspend (contentId: String) -> List<Episode>?,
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
                 * الصفّ نفسه يحمل المعرّف مرتين: خطأ بيانات، لا يُختار أحدهما
                 * بصمت. الفشل يُقال ويُسجَّل المعرّف المكرّر.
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

        var reason = Result.Failed.Reason.READ_FAILED
        var attempt = 0
        while (attempt < attempts) {
            if (attempt > 0) sleep(retryDelayMs)
            attempt++
            val episodes = fetchEpisodes(content)
            if (episodes == null) {
                // لا جواب: خطأ قراءة، وتُعاد المحاولة داخل الحدّ
                reason = Result.Failed.Reason.READ_FAILED
                continue
            }
            // مفتاح مكرّر في الصفّ نفسه: خطأ بيانات يُقال، ولا يُختار أحد
            // الاثنين بصمت كما كان يحدث حين كانت خريطة تكتب فوق المفتاح
            val duplicate = episodes
                .groupBy { EpisodePlaybackGate.canonical(it.safeId) }
                .entries
                .firstOrNull { it.key.isNotEmpty() && it.value.size > 1 }
            if (duplicate != null) {
                return Result.Failed(
                    Result.Failed.Reason.DUPLICATE_EPISODE_KEY,
                    tapped,
                    content,
                    duplicate.key,
                    attempt
                )
            }
            val exact = episodes.firstOrNull { EpisodePlaybackGate.sameId(tapped, it.safeId) }
            if (exact == null) {
                // الصفّ قُرئ فعلاً وليس فيه هذه الحلقة: لا شيء يُشغَّل
                reason = Result.Failed.Reason.EPISODE_MISSING
                continue
            }
            // البوابة الأخيرة: نفس الحلقة أو لا شيء. لا تُشغَّل حلقة بالنيابة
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
