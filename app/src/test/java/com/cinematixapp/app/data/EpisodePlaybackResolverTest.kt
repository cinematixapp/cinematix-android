package com.cinematixapp.app.data

import com.cinematixapp.app.data.remote.EpisodeRowParser
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * الحلقة المطلوبة هي الحلقة التي تُشغَّل — على الصفّ الحقيقي نفسه.
 *
 * القراءة هنا ليست نسخة مصنوعة: `EpisodeRowParser.parse` هي الدالة التي
 * يستدعيها التطبيق على صفّ سوبابيز، والملفّان في test/resources هما صفّان
 * حقيقيان من الجدول: kcHIBxhCNadQuGZ6N633 (١٥ حلقة، موسم واحد) و
 * ZQTaF5x29ORiGookj3Zi (٤ مواسم، ٤٢٧ حلقة). الشيء الوحيد المُستبدل هو النقل:
 * الشبكة لا تُستخدم في اختبار وحدة.
 */
class EpisodePlaybackResolverTest {

    private fun load(resource: String): JSONObject {
        val stream = javaClass.classLoader!!.getResourceAsStream(resource)
        assertNotNull("fixture $resource is missing", stream)
        return JSONObject(stream!!.readBytes().toString(Charsets.UTF_8))
    }

    private fun episodesOf(resource: String, seriesId: String): List<Episode> {
        val parsed = EpisodeRowParser.parse(seriesId, load(resource))
        assertNotNull("the row must parse into episodes", parsed)
        return parsed!!
    }

    private fun resolverFor(episodes: List<Episode>, attempts: Int = 2) = EpisodePlaybackResolver(
        fetchEpisodes = { episodes },
        attempts = attempts,
        sleep = { }
    )

    // ---------- المسلسل الأول: ١٥ حلقة، موسم واحد ----------

    private val kcId = "kcHIBxhCNadQuGZ6N633"

    @Test
    fun kcFirstAttemptPlaysTheTappedEpisode() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        assertEquals(15, episodes.size)
        for (number in listOf(1, 3, 7, 15)) {
            val tapped = episodes[number - 1].safeId
            val result = resolverFor(episodes).resolve(kcId, tapped)
            assertTrue("الحلقة $number must be playable", result is EpisodePlaybackResolver.Result.Playable)
            val played = (result as EpisodePlaybackResolver.Result.Playable).episode
            println("kc first attempt: tapped=$tapped played=${played.safeId} number=${played.safeEpisodeNumber}")
            assertEquals(tapped, played.safeId)
            assertEquals(number, played.safeEpisodeNumber)
            assertEquals(kcId, played.safeSeriesId)
        }
    }

    @Test
    fun kcRetryPlaysTheTappedEpisode() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        for (number in listOf(1, 3, 7, 15)) {
            val tapped = episodes[number - 1].safeId
            var call = 0
            val result = EpisodePlaybackResolver(
                fetchEpisodes = { if (call++ == 0) null else episodes },
                attempts = 2,
                sleep = { }
            ).resolve(kcId, tapped)
            assertTrue("الحلقة $number must be playable on the retry", result is EpisodePlaybackResolver.Result.Playable)
            val played = (result as EpisodePlaybackResolver.Result.Playable).episode
            println("kc retry: tapped=$tapped played=${played.safeId} number=${played.safeEpisodeNumber}")
            assertEquals(tapped, played.safeId)
            assertEquals(number, played.safeEpisodeNumber)
        }
    }

    /** لا حلقة واحدة من الـ١٥ تُشغّل غيرها. */
    @Test
    fun kcEveryEpisodeResolvesToItself() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        for (episode in episodes) {
            val result = resolverFor(episodes).resolve(kcId, episode.safeId)
            val played = (result as EpisodePlaybackResolver.Result.Playable).episode
            assertEquals(episode.safeId, played.safeId)
            assertEquals(episode.safeEpisodeNumber, played.safeEpisodeNumber)
        }
    }

    // ---------- المسلسل الثاني: ٤ مواسم ----------

    private val multiId = "ZQTaF5x29ORiGookj3Zi"

    @Test
    fun multiSeasonFirstAttemptAndRetry() = runBlocking {
        val episodes = episodesOf("series_multi_season.json", multiId)
        assertEquals(427, episodes.size)
        val season2 = episodes.filter { it.safeSeasonNumber == 2 }
        val season4 = episodes.filter { it.safeSeasonNumber == 4 }
        val probes = listOf(
            season2.first(),
            season2[4],
            season4.first(),
            season4.last()
        )
        for (probe in probes) {
            val tapped = probe.safeId
            val first = resolverFor(episodes).resolve(multiId, tapped)
            assertTrue(first is EpisodePlaybackResolver.Result.Playable)
            val playedFirst = (first as EpisodePlaybackResolver.Result.Playable).episode
            assertEquals(tapped, playedFirst.safeId)
            assertEquals(probe.safeSeasonNumber, playedFirst.safeSeasonNumber)
            println("multi first: tapped=$tapped played=${playedFirst.safeId} season=${playedFirst.safeSeasonNumber} number=${playedFirst.safeEpisodeNumber}")

            var call = 0
            val retry = EpisodePlaybackResolver(
                fetchEpisodes = { if (call++ == 0) null else episodes },
                attempts = 2,
                sleep = { }
            ).resolve(multiId, tapped)
            assertTrue(retry is EpisodePlaybackResolver.Result.Playable)
            val playedRetry = (retry as EpisodePlaybackResolver.Result.Playable).episode
            assertEquals(tapped, playedRetry.safeId)
            println("multi retry: tapped=$tapped played=${playedRetry.safeId} season=${playedRetry.safeSeasonNumber}")
        }
    }

    // ---------- الفشل: مكتوب، لا انتظار ولا بديل ----------

    @Test
    fun aRowWithoutTheEpisodePlaysNothing() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        val onlyLast = listOf(episodes.last())
        for (number in listOf(1, 3, 7)) {
            val tapped = episodes[number - 1].safeId
            val result = resolverFor(onlyLast).resolve(kcId, tapped)
            assertTrue(result is EpisodePlaybackResolver.Result.Failed)
            val failed = result as EpisodePlaybackResolver.Result.Failed
            println("missing: tapped=${failed.tappedId} reason=${failed.reason} attempts=${failed.attempts}")
            assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.EPISODE_MISSING, failed.reason)
            assertEquals(2, failed.attempts)
        }
    }

    @Test
    fun aFailedReadIsAWrittenError() = runBlocking {
        val result = EpisodePlaybackResolver(
            fetchEpisodes = { null },
            attempts = 2,
            sleep = { }
        ).resolve(kcId, "1766941646510.351")
        assertTrue(result is EpisodePlaybackResolver.Result.Failed)
        val failed = result as EpisodePlaybackResolver.Result.Failed
        assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.READ_FAILED, failed.reason)
        assertEquals(2, failed.attempts)
        println("read failed: reason=${failed.reason} attempts=${failed.attempts}")
    }

    @Test
    fun aDuplicateKeyIsAHardFailure() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        // نفس الصفّ ومعرّفه مكرَّر: خطأ بيانات، لا اختيار صامت لأحدهما
        val withDuplicate = episodes + episodes[14]
        val result = resolverFor(withDuplicate).resolve(kcId, episodes[0].safeId)
        assertTrue(result is EpisodePlaybackResolver.Result.Failed)
        val failed = result as EpisodePlaybackResolver.Result.Failed
        println("duplicate: reason=${failed.reason} id=${failed.resolvedId}")
        assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.DUPLICATE_EPISODE_KEY, failed.reason)
        assertEquals(episodes[14].safeId, failed.resolvedId)
    }

    @Test
    fun missingIdsAreReportedWithoutReading() = runBlocking {
        val noContent = resolverFor(emptyList()).resolve("", "1766941646510.351")
        val noEpisode = resolverFor(emptyList()).resolve(kcId, "")
        assertEquals(
            EpisodePlaybackResolver.Result.Failed.Reason.CONTENT_ID_MISSING,
            (noContent as EpisodePlaybackResolver.Result.Failed).reason
        )
        assertEquals(
            EpisodePlaybackResolver.Result.Failed.Reason.EPISODE_ID_MISSING,
            (noEpisode as EpisodePlaybackResolver.Result.Failed).reason
        )
    }

    @Test
    fun theExponentFormOfTheSameIdResolves() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        val result = resolverFor(episodes).resolve(kcId, "1.766941646510351E12")
        assertTrue(result is EpisodePlaybackResolver.Result.Playable)
        val played = (result as EpisodePlaybackResolver.Result.Playable).episode
        assertEquals("1766941646510.351", played.safeId)
        assertEquals(1, played.safeEpisodeNumber)
    }
}
