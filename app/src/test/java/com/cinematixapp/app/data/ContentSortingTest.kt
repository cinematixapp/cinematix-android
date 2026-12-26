package com.cinematixapp.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentSortingTest {

    @Test
    fun `effectiveUpdateDate should use scheduledAt for movie if it is in the past`() {
        val currentTime = System.currentTimeMillis()
        val fiveMinsAgo = currentTime - (5 * 60 * 1000)
        val oneDayAgo = currentTime - (24 * 60 * 60 * 1000)

        val movie = Content(
            id = "movie1",
            title = "Scheduled Movie",
            createdAt = oneDayAgo,
            scheduledAt = fiveMinsAgo
        )

        assertEquals("Should use fiveMinsAgo as effective date", fiveMinsAgo, movie.effectiveUpdateDate)
    }

    @Test
    fun `effectiveUpdateDate should use episode scheduledAt if it is the most recent past date`() {
        val currentTime = System.currentTimeMillis()
        val tenMinsAgo = currentTime - (10 * 60 * 1000)
        val oneDayAgo = currentTime - (24 * 60 * 60 * 1000)

        val episode = Episode(
            id = "ep1",
            title = "Episode 1",
            createdAt = oneDayAgo,
            scheduledAt = tenMinsAgo
        )

        val season = Season(
            id = "season1",
            episodes = listOf(episode)
        )

        val series = Content(
            id = "series1",
            title = "Scheduled Series",
            type = "series",
            createdAt = oneDayAgo,
            seasons = listOf(season)
        )

        assertEquals("Should use tenMinsAgo from episode as effective date", tenMinsAgo, series.effectiveUpdateDate)
    }

    /**
     * لا توجد أي منطقة سماح (buffer) في effectiveUpdateDate: النموذج يفلتر
     * `it in 1..now`، فأي موعد في المستقبل يُسقط ويُستخدم createdAt.
     * الاختبار ده كان يوصف سلوكًا لم يُنفّذ في أي مكان.
     */
    @Test
    fun `effectiveUpdateDate ignores a scheduledAt that is still in the future`() {
        val currentTime = System.currentTimeMillis()
        val twoMinsInFuture = currentTime + (2 * 60 * 1000)
        val oneDayAgo = currentTime - (24 * 60 * 60 * 1000)

        val movie = Content(
            id = "movie_buffer",
            title = "Buffer Movie",
            createdAt = oneDayAgo,
            scheduledAt = twoMinsInFuture
        )

        assertEquals(
            "A future scheduledAt is not an effective update date; createdAt is used instead",
            oneDayAgo,
            movie.effectiveUpdateDate
        )
    }

    @Test
    fun `parseDate should use SchedulerHelper for string dates`() {
        val isoDate = "2026-07-01T15:30:00.000Z"
        val millis = parseDate(isoDate)
        assertTrue("Millis should be greater than 0 for valid ISO date", millis > 0)
    }
}
