package com.cinematixapp.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * إثبات البوابة على المعرّفات الحقيقية لمسلسل kcHIBxhCNadQuGZ6N633
 * (نص الشعب اسمه محمد، ١٥ حلقة) — الحلقات ١ و٣ و٧ و١٥، وعلى المسارين:
 * نجاح المحاولة الأولى، ونجاح إعادة المحاولة بعد فشل الأولى.
 */
class EpisodePlaybackGateTest {

    private val ids = linkedMapOf(
        1 to "1766941646510.351",
        3 to "1766941646512.2239",
        7 to "1766941646516.6199",
        15 to "1766941646524.775"
    )

    private fun episode(id: String, title: String) = Episode(id = id, title = title)

    /** المسار الأول: المحاولة الأولى تُرجع الحلقة المطلوبة. */
    @Test
    fun firstAttemptPathPlaysOnlyTheTappedEpisode() {
        for ((number, id) in ids) {
            val result = EpisodePlaybackGate.accept(id, episode(id, "الحلقة $number"))
            assertTrue("episode $number must be accepted on the first attempt", result is EpisodePlaybackGate.Resolution.Accepted)
            val accepted = (result as EpisodePlaybackGate.Resolution.Accepted).episode
            println("first attempt: tapped=$id resolved=${accepted.safeId} number=$number accepted=true")
            assertEquals(id, accepted.safeId)
        }
    }

    /** مسار إعادة المحاولة: الأولى بلا جواب، والثانية تُرجع المطلوبة نفسها. */
    @Test
    fun retryPathPlaysOnlyTheTappedEpisode() {
        for ((number, id) in ids) {
            val first = EpisodePlaybackGate.accept(id, null)
            assertTrue("a null answer is Missing, not an episode", first is EpisodePlaybackGate.Resolution.Missing)
            val second = EpisodePlaybackGate.accept(id, episode(id, "الحلقة $number"))
            assertTrue("episode $number must be accepted on the retry", second is EpisodePlaybackGate.Resolution.Accepted)
            val accepted = (second as EpisodePlaybackGate.Resolution.Accepted).episode
            println("retry: tapped=$id resolved=${accepted.safeId} number=$number accepted=true")
            assertEquals(id, accepted.safeId)
        }
    }

    /** إعادة المحاولة لا تستطيع أن تُبدّل الحلقة: أي حلقة أخرى تُرفض. */
    @Test
    fun retryCannotSubstituteAnotherEpisode() {
        // ١٥ ليست استبدالاً لنفسها، فالمدى ١ و٣ و٧
        for ((number, id) in ids.filterKeys { it != 15 }) {
            val wrong = ids.getValue(15)
            val result = EpisodePlaybackGate.accept(id, episode(wrong, "الحلقة 15"))
            assertTrue(
                "tapping $number must be refused when the answer is episode 15",
                result is EpisodePlaybackGate.Resolution.Mismatch
            )
            val mismatch = result as EpisodePlaybackGate.Resolution.Mismatch
            println("substitution: tapped=${mismatch.tappedId} resolved=${mismatch.resolvedId} number=$number accepted=false")
            assertEquals(id, mismatch.tappedId)
            assertEquals(wrong, mismatch.resolvedId)
        }
    }

    /** المعرّف نفسه بصيغتين: عشرية كاملة وأُسّية. كانت تُفشل المقارنة النصّية. */
    @Test
    fun theSameIdInExponentFormStillMatches() {
        val plain = "1766941646510.351"
        val exponent = "1.766941646510351E12"
        assertTrue(EpisodePlaybackGate.sameId(plain, exponent))
        assertTrue(EpisodePlaybackGate.accept(plain, episode(exponent, "الحلقة 1")) is EpisodePlaybackGate.Resolution.Accepted)
        println("form: plain=$plain exponent=$exponent accepted=true")
    }

    /** معرّف فارغ لا يُطابق شيئاً: لا تشغيل بمعرّف مجهول. */
    @Test
    fun anEmptyIdNeverMatches() {
        assertTrue(EpisodePlaybackGate.accept("", episode("", "بلا معرّف")) is EpisodePlaybackGate.Resolution.Mismatch)
        assertTrue(EpisodePlaybackGate.accept("", episode("1766941646510.351", "الحلقة 1")) is EpisodePlaybackGate.Resolution.Mismatch)
    }
}
