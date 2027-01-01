package com.cinematixapp.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * إثبات مسار الحلقة إلى التشغيل على المعرّفات الحقيقية للمسلسل
 * kcHIBxhCNadQuGZ6N633 (نص الشعب اسمه محمد، ١٥ حلقة): الحلقات ١ و٣ و٧ و١٥،
 * على مسار المحاولة الأولى ومسار إعادة المحاولة، وعلى حالات الفشل.
 */
class EpisodePlaybackResolverTest {

    private val seriesId = "kcHIBxhCNadQuGZ6N633"

    /** المعرّفات كما في الصفّ، بترتيبها، مع عنوان كل حلقة. */
    private val episodes: List<Episode> = listOf(
        1 to "1766941646510.351",
        2 to "1766941646511.8108",
        3 to "1766941646512.2239",
        4 to "1766941646513.4133",
        5 to "1766941646514.5593",
        6 to "1766941646515.0627",
        7 to "1766941646516.6199",
        8 to "1766941646517.5002",
        9 to "1766941646518.229",
        10 to "1766941646519.0327",
        11 to "1766941646520.145",
        12 to "1766941646521.4634",
        13 to "1766941646522.234",
        14 to "1766941646523.5662",
        15 to "1766941646524.775"
    ).map { (number, id) ->
        Episode(id = id, seriesId = seriesId, title = "الحلقة $number", episodeNumber = number, seasonNumber = 1)
    }

    private val wanted = listOf(1, 3, 7, 15)

    private fun resolver(
        answers: List<List<Episode>?>,
        attempts: Int = 2
    ): EpisodePlaybackResolver {
        var call = 0
        return EpisodePlaybackResolver(
            fetchEpisodes = { answers[minOf(call++, answers.lastIndex)] },
            attempts = attempts,
            sleep = { }
        )
    }

    /** المحاولة الأولى تُرجع الصفّ: كل ضغطة تُشغّل حلقتها. */
    @Test
    fun firstAttemptPlaysTheTappedEpisode() = runBlocking {
        for (number in wanted) {
            val id = episodes[number - 1].safeId
            val result = resolver(listOf(episodes)).resolve(seriesId, id)
            assertTrue("episode $number must be playable", result is EpisodePlaybackResolver.Result.Playable)
            val played = (result as EpisodePlaybackResolver.Result.Playable).episode
            println("first attempt: tapped=$id played=${played.safeId} number=${played.safeEpisodeNumber}")
            assertEquals(id, played.safeId)
            assertEquals(number, played.safeEpisodeNumber)
            assertEquals(seriesId, played.safeSeriesId)
        }
    }

    /** الأولى بلا جواب، والثانية تُرجع الصفّ: نفس الحلقة، لا غيرها. */
    @Test
    fun retryPlaysTheTappedEpisode() = runBlocking {
        for (number in wanted) {
            val id = episodes[number - 1].safeId
            val result = resolver(listOf(null, episodes)).resolve(seriesId, id)
            assertTrue("episode $number must be playable on the retry", result is EpisodePlaybackResolver.Result.Playable)
            val played = (result as EpisodePlaybackResolver.Result.Playable).episode
            println("retry: tapped=$id played=${played.safeId} number=${played.safeEpisodeNumber}")
            assertEquals(id, played.safeId)
            assertEquals(number, played.safeEpisodeNumber)
        }
    }

    /** صفّ لا يحوي الحلقة المطلوبة لا يُشغّل غيرها: فشل مكتوب. */
    @Test
    fun aRowWithoutTheEpisodePlaysNothing() = runBlocking {
        val onlyLast = listOf(episodes.last())
        for (number in listOf(1, 3, 7)) {
            val id = episodes[number - 1].safeId
            val result = resolver(listOf(onlyLast)).resolve(seriesId, id)
            assertTrue(
                "tapping $number must not play episode 15",
                result is EpisodePlaybackResolver.Result.Failed
            )
            val failed = result as EpisodePlaybackResolver.Result.Failed
            println("missing: tapped=${failed.tappedId} reason=${failed.reason} attempts=${failed.attempts}")
            assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.EPISODE_MISSING, failed.reason)
        }
    }

    /** قراءة فاشلة في كل المحاولات: خطأ قراءة يُقال، ولا تشغيل. */
    @Test
    fun aFailedReadIsAnErrorNotAWait() = runBlocking {
        val result = resolver(listOf(null)).resolve(seriesId, episodes[0].safeId)
        assertTrue(result is EpisodePlaybackResolver.Result.Failed)
        val failed = result as EpisodePlaybackResolver.Result.Failed
        assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.READ_FAILED, failed.reason)
        assertEquals(2, failed.attempts)
        println("read failed: reason=${failed.reason} attempts=${failed.attempts}")
    }

    /** بلا معرّف عمل أو بلا معرّف حلقة: لا قراءة أصلاً. */
    @Test
    fun missingIdsAreReportedWithoutReading() = runBlocking {
        val noContent = resolver(listOf(episodes)).resolve("", episodes[0].safeId)
        val noEpisode = resolver(listOf(episodes)).resolve(seriesId, "")
        assertEquals(
            EpisodePlaybackResolver.Result.Failed.Reason.CONTENT_ID_MISSING,
            (noContent as EpisodePlaybackResolver.Result.Failed).reason
        )
        assertEquals(
            EpisodePlaybackResolver.Result.Failed.Reason.EPISODE_ID_MISSING,
            (noEpisode as EpisodePlaybackResolver.Result.Failed).reason
        )
    }

    /** المعرّف بصيغته الأسّية يُطابق الحلقة نفسها. */
    @Test
    fun theExponentFormOfTheSameIdResolves() = runBlocking {
        val result = resolver(listOf(episodes)).resolve(seriesId, "1.766941646510351E12")
        assertTrue(result is EpisodePlaybackResolver.Result.Playable)
        val played = (result as EpisodePlaybackResolver.Result.Playable).episode
        assertEquals("1766941646510.351", played.safeId)
        assertEquals(1, played.safeEpisodeNumber)
    }
}
