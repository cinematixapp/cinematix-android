package com.cinematixapp.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * صفّ الإجراءات في صفحة العمل: يُحسم مرة واحدة عند الفتح.
 *
 * الشاشة تُفتح من الكارت ثم يحلّ المستند محلّه. الحسم مرة واحدة هو ما يمنع
 * أن يُرسم زر الإعلان أو التنزيل ثم يختفي (أو يغيب ثم يظهر) بعد وصول
 * المستند — وهو ما رآه على الشاشة.
 */
class DetailsActionsTest {

    private fun content(id: String, trailer: Boolean, download: Boolean) = Content(
        id = id,
        title = id,
        type = "movie",
        hasTrailer = trailer,
        hasDownload = download,
        visibility = "general"
    )

    @Test
    fun theFirstAnswerHoldsWhenTheDocumentSaysOtherwise() {
        // الكارت يقول: فيه إعلان وتنزيل. المستند — لو خالف — لا يغيّر الصفّ
        val card = content("a", trailer = true, download = true)
        val document = content("a", trailer = false, download = false)

        val settle = ActionSettle()
        val first = settle.once(card)
        val later = settle.once(document)

        assertTrue("the ad button must stay after the document arrives", first.hasTrailer)
        assertTrue("the download button must stay after the document arrives", first.hasDownload)
        assertEquals("the settled answer must not change", first, later)
    }

    @Test
    fun aTitleWithNoAdOrDownloadKeepsTheRowEmpty() {
        val card = content("b", trailer = false, download = false)
        val settle = ActionSettle()
        val answer = settle.once(card)
        assertFalse(answer.hasTrailer)
        assertFalse(answer.hasDownload)
    }

    @Test
    fun theDocumentDecidesWhenTheCardDidNot() {
        // بطاقة بلا مفتاحين (حمولة قديمة) لا رأي لها: المستند هو أول من يعرف
        val card = content("c", trailer = false, download = false)
        val document = content("c", trailer = true, download = true)
        val settle = ActionSettle()
        // الحسم الأول من الكارت لا يعرف، فالمستند هو الذي يحسم — مرة واحدة
        settle.reset()
        val answer = settle.once(document)
        assertTrue(answer.hasTrailer)
        assertTrue(answer.hasDownload)
        assertEquals(answer, settle.once(card))
    }

    @Test
    fun aNewPageSettlesAgain() {
        val settle = ActionSettle()
        settle.once(content("d", trailer = true, download = true))
        settle.reset()
        val second = settle.once(content("e", trailer = false, download = true))
        assertFalse(second.hasTrailer)
        assertTrue(second.hasDownload)
    }
}
