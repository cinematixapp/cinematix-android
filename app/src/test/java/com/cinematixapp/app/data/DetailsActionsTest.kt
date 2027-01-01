package com.cinematixapp.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * صفّ الإجراءات في صفحة العمل: يُحسم مرة واحدة، من نسخة تعرف الجواب.
 *
 * الشاشة تُفتح من الكارت ثم يحلّ المستند محلّه. الحسم مرة واحدة هو ما يمنع
 * أن يُرسم زر الإعلان أو التنزيل ثم يختفي (أو يغيب ثم يظهر) بعد وصول المستند.
 */
class DetailsActionsTest {

    private fun content(
        id: String,
        trailer: Boolean,
        download: Boolean,
        known: Boolean = true,
        upcoming: Boolean = false
    ) = Content(
        id = id,
        title = id,
        type = "movie",
        hasTrailer = trailer,
        hasDownload = download,
        hasTrailerKnown = known,
        hasDownloadKnown = known,
        isUpcoming = upcoming,
        visibility = "general"
    )

    @Test
    fun theFirstAnswerHoldsWhenTheDocumentSaysOtherwise() {
        val card = content("a", trailer = true, download = true)
        val document = content("a", trailer = false, download = false)

        val settle = ActionSettle()
        val first = settle.once(card)
        val later = settle.once(document)

        assertTrue("the ad button must stay after the document arrives", first!!.hasTrailer)
        assertTrue("the download button must stay after the document arrives", first.hasDownload)
        assertEquals("the settled answer must not change", first, later)
    }

    @Test
    fun aCardWithoutTheAnswerSettlesNothing() {
        // حمولة قديمة بلا المفتاحين: لا رأي، فلا يُحسم جواب ولا يُرسم زر
        val silentCard = content("b", trailer = false, download = false, known = false)
        val settle = ActionSettle()

        assertNull("an unknown card must not settle the row", settle.once(silentCard))
        assertNull("still unknown until a copy that knows arrives", settle.current())

        // المستند يعرف دائماً: هو الذي يحسم، مرة واحدة
        val document = content("b", trailer = true, download = true)
        val answer = settle.once(document)
        assertTrue(answer!!.hasTrailer)
        assertTrue(answer.hasDownload)
        assertEquals("the document's answer is the settled one", answer, settle.once(silentCard))
    }

    @Test
    fun aTitleWithNoAdOrDownloadKeepsTheRowEmpty() {
        val card = content("c", trailer = false, download = false)
        val answer = ActionSettle().once(card)
        assertFalse(answer!!.hasTrailer)
        assertFalse(answer.hasDownload)
    }

    @Test
    fun anUpcomingTitleIsSettledWithTheRest() {
        val card = content("d", trailer = true, download = true, upcoming = true)
        val document = content("d", trailer = true, download = true, upcoming = false)
        val settle = ActionSettle()
        val answer = settle.once(card)
        assertTrue("a title that is upcoming at open stays upcoming for the row", answer!!.isUpcoming)
        assertEquals("the document cannot un-settle it", answer, settle.once(document))
    }

    @Test
    fun theEpisodeCountIsSettledWithTheRest() {
        // عنوان التبويب يحمل العدد من أول رسم: وصول الحلقات بعدها لا يغيّره
        val card = Content(
            id = "s",
            title = "s",
            type = "series",
            hasTrailer = true,
            hasDownload = true,
            cardEpisodic = true,
            firestoreMaxEpisodeNumber = 15,
            visibility = "general"
        )
        val document = Content(
            id = "s",
            title = "s",
            type = "series",
            hasTrailer = true,
            hasDownload = true,
            cardEpisodic = true,
            firestoreMaxEpisodeNumber = 0,
            visibility = "general"
        )
        val settle = ActionSettle()
        val answer = settle.once(card)
        assertEquals("the tab shows the card's count from the first paint", 15, answer!!.episodeCount)
        assertEquals("a later copy cannot change the tab label", 15, settle.once(document)!!.episodeCount)
    }

    @Test
    fun aNewPageSettlesAgain() {
        val settle = ActionSettle()
        settle.once(content("e", trailer = true, download = true))
        settle.reset()
        val second = settle.once(content("f", trailer = false, download = true))
        assertFalse(second!!.hasTrailer)
        assertTrue(second.hasDownload)
    }
}
