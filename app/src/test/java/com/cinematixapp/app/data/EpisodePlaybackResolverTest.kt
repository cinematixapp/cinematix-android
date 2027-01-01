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
    fun aDuplicateKeyIsAHardFailureForThatEpisodeOnly() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        // نفس الصفّ ومعرّفه مكرَّر: خطأ بيانات، لا اختيار صامت لأحدهما
        val duplicatedId = episodes[14].safeId
        val withDuplicate = episodes + episodes[14]

        val tapped = resolverFor(withDuplicate).resolve(kcId, duplicatedId)
        assertTrue("the duplicated episode must fail", tapped is EpisodePlaybackResolver.Result.Failed)
        val failed = tapped as EpisodePlaybackResolver.Result.Failed
        println("duplicate: reason=${failed.reason} id=${failed.resolvedId}")
        assertEquals(EpisodePlaybackResolver.Result.Failed.Reason.DUPLICATE_EPISODE_KEY, failed.reason)
        assertEquals(duplicatedId, failed.resolvedId)

        // الحلقات الأخرى في العمل نفسه تبقى تعمل: صفّ واحد سيّئ لا يُسقط مسلسلاً
        val other = resolverFor(withDuplicate).resolve(kcId, episodes[0].safeId)
        assertTrue("the rest of the series must keep working", other is EpisodePlaybackResolver.Result.Playable)
        assertEquals(episodes[0].safeId, (other as EpisodePlaybackResolver.Result.Playable).episode.safeId)
        println("duplicate scoped: الحلقة 1 still plays while 15 is ambiguous")
    }

    @Test
    fun missingIdsAreReportedWithoutReading() = runBlocking {
        var reads = 0
        val counting = EpisodePlaybackResolver(
            fetchEpisodes = { reads++; emptyList() },
            attempts = 2,
            sleep = { }
        )
        val noContent = counting.resolve("", "1766941646510.351")
        val noEpisode = counting.resolve(kcId, "")
        assertEquals("a missing id must not trigger a read", 0, reads)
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

    // ---------- المعرّف القادم من الواجهة: المسار كما يُبنى فعلاً ----------

    /** مسار «متابعة المشاهدة» يحمل معرّف العمل، لا معرّف الحلقة في مكانه. */
    @Test
    fun theResumeRouteCarriesTheSeriesNotTheEpisode() {
        val episodeId = "1766941646510.351"
        val route = PlayerRoute.build(
            id = episodeId,
            type = "episode",
            isResume = true,
            contentId = kcId
        )
        println("resume route: $route")
        assertTrue(route.contains("content=$kcId"))
        assertTrue("the episode id must not travel as the content id", !route.contains("content=$episodeId"))
        assertTrue(route.contains("resume=true"))
    }

    /** سجلّ تقدّم لحلقة: المسار يبني معرّفين صحيحين، والحلقة التي تُشغَّل هي المقصودة. */
    @Test
    fun aProgressRecordPlaysTheEpisodeItPointsAt() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        val progressEpisode = episodes[6] // الحلقة 7
        val route = PlayerRoute.build(
            id = progressEpisode.safeId,
            type = "episode",
            isResume = true,
            contentId = kcId
        )
        val routedId = route.substringAfter("player/").substringBefore("/")
        val routedContent = route.substringAfter("content=").substringBefore("&")
        println("progress route: $route -> id=$routedId content=$routedContent")
        val result = resolverFor(episodes).resolve(routedContent, routedId)
        assertTrue(result is EpisodePlaybackResolver.Result.Playable)
        val played = (result as EpisodePlaybackResolver.Result.Playable).episode
        assertEquals(progressEpisode.safeId, played.safeId)
        assertEquals(7, played.safeEpisodeNumber)
    }

    /** معرّف حلقة وصل مكان معرّف العمل: يُشتقّ العمل وتُشغَّل الحلقة نفسها. */
    @Test
    fun aContentIdThatIsAnEpisodeIdStillPlaysThatEpisode() = runBlocking {
        val episodes = episodesOf("series_kcHIB.json", kcId)
        val tapped = episodes[2].safeId // الحلقة 3
        val resolver = EpisodePlaybackResolver(
            fetchEpisodes = { requested -> if (requested == kcId) episodes else null },
            resolveSeriesForEpisode = { kcId },
            attempts = 2,
            sleep = { }
        )
        val result = resolver.resolve(tapped, tapped)
        assertTrue("an episode id used as the content id must still play", result is EpisodePlaybackResolver.Result.Playable)
        val played = (result as EpisodePlaybackResolver.Result.Playable).episode
        println("episode-as-content: tapped=$tapped played=${played.safeId}")
        assertEquals(tapped, played.safeId)
        assertEquals(3, played.safeEpisodeNumber)
    }

    /** معرّفان متجاوران في مسلسل واحد لا يُخلطان: الفرق في آخر خانة. */
    @Test
    fun idsOneUlpApartStayDifferent() {
        val a = "1770248958057.474"
        val b = "1770248958057.4744"
        assertTrue(!EpisodePlaybackGate.sameId(a, b))
        assertEquals(a, EpisodePlaybackGate.canonical(a))
        assertEquals(b, EpisodePlaybackGate.canonical(b))
        assertTrue(EpisodePlaybackGate.sameId(a, "1.770248958057474E12"))
        assertTrue(!EpisodePlaybackGate.sameId(b, "1.770248958057474E12"))
    }
}
