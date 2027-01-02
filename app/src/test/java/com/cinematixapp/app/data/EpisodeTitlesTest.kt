package com.cinematixapp.app.data

import com.cinematixapp.app.util.EpisodeTitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * عنوان الحلقة: النص المولَّد «الحلقة N» يُبنى من رقم الحلقة بلغة التطبيق،
 * والعنوان الحقيقي يبقى كما خُزّن.
 *
 * كل العناوين في الكتالوج اليوم مولَّدة، فالقاعدة تخصّ 10,525 حلقة؛ والفرع
 * الآخر يخصّ أول عنوان حقيقي يُكتب في اللوحة.
 */
class EpisodeTitlesTest {

    @Test
    fun aGeneratedTitleYieldsItsNumber() {
        assertEquals(4, EpisodeTitles.displayNumber("الحلقة 4", 9))
        assertEquals(15, EpisodeTitles.displayNumber("الحلقة 15", 1))
        assertEquals(7, EpisodeTitles.displayNumber("الحلقة7", 1))
    }

    @Test
    fun arabicIndicDigitsCount() {
        assertEquals(12, EpisodeTitles.displayNumber("الحلقة ١٢", 1))
    }

    @Test
    fun aRealTitleIsKept() {
        assertEquals(0, EpisodeTitles.displayNumber("البداية", 4))
        assertEquals(0, EpisodeTitles.displayNumber("الحلقة الأخيرة", 4))
        assertFalse(EpisodeTitles.isGenerated("الحلقة الأخيرة"))
    }

    @Test
    fun anEmptyTitleFallsBackToTheEpisodeNumber() {
        assertEquals(6, EpisodeTitles.displayNumber("", 6))
        assertEquals(0, EpisodeTitles.displayNumber("", 0))
        assertTrue(EpisodeTitles.isGenerated("الحلقة 1"))
    }
}
