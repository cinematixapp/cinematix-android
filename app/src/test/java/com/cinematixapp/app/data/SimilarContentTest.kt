package com.cinematixapp.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «الأعمال المشابهة»: تُملأ لعمل له أشباه، ولا تُعلن فراغاً إلا حين لا يوجد
 * شبيه فعلاً. القيم هنا من الكتالوج الحيّ نفسه (تصنيفات وأنواع حقيقية).
 */
class SimilarContentTest {

    private fun movie(id: String, title: String, categories: List<String>, genres: List<String>) =
        Content(id = id, title = title, type = "movie", categories = categories, genres = genres, visibility = "general")

    private fun series(id: String, title: String, categories: List<String>, genres: List<String>) =
        Content(id = id, title = title, type = "series", categories = categories, genres = genres, visibility = "general")

    // فيلم أنيميشن (Swapped) وفيلم آخر يشترك معه في النوع
    private val swapped = movie(
        "1007757", "Swapped",
        listOf("أفلام أنيميشن", "Netflix"),
        listOf("مغامرة", "رسوم متحركة", "عائلي", "فانتازيا")
    )
    private val bolt = movie(
        "9evAkLLzJhyCWe9O7xNu", "بولت",
        listOf("أفلام أنيميشن"),
        listOf("رسوم متحركة", "عائلي", "مغامرة")
    )
    private val cars = movie(
        "BmTkIxVGn77RY9XjZrRo", "Cars 2",
        listOf("أفلام أنيميشن"),
        listOf("رسوم متحركة", "عائلي", "مغامرة")
    )
    // مسلسل دراما يشترك مع مسلسل آخر في التصنيف
    private val hebAswad = series("F6KkMU1Tn9cAp7AoS4Oy", "حب أسود", listOf("مسلسلات عربية"), listOf("دراما"))
    private val anotherDrama = series("4v6dEUkrAwf1XSA2WEJZ", "منورة باهلها", listOf("مسلسلات عربية"), listOf("دراما"))
    // عمل لا يشترك مع شيء
    private val comedy = movie("ZzNoOverlap", "Standup", listOf("مسرحيات"), listOf("كوميدي"))

    @Test
    fun aMovieWithSimilarTitlesGetsThem() {
        val catalogue = listOf(swapped, bolt, cars, hebAswad, anotherDrama, comedy)
        val picked = SimilarContentPicker.pick(
            source = catalogue,
            currentId = swapped.safeId,
            categories = swapped.categories + swapped.type,
            limit = 12,
            isAdmin = false
        )
        println("movie similar: " + picked.map { it.title })
        assertTrue("a movie with similar titles must get some", picked.isNotEmpty())
        assertTrue("the movie itself must not be in its own list", picked.none { it.safeId == swapped.safeId })
    }

    @Test
    fun aSeriesWithSimilarTitlesGetsThem() {
        val catalogue = listOf(swapped, bolt, cars, hebAswad, anotherDrama, comedy)
        val picked = SimilarContentPicker.pick(
            source = catalogue,
            currentId = hebAswad.safeId,
            categories = hebAswad.categories + hebAswad.type,
            limit = 12,
            isAdmin = false
        )
        println("series similar: " + picked.map { it.title })
        assertTrue("a series with similar titles must get some", picked.isNotEmpty())
        assertTrue("the series itself must not be in its own list", picked.none { it.safeId == hebAswad.safeId })
    }

    @Test
    fun aTitleWithNoSimilarTitlesGetsAnEmptyListNotAnError() {
        val catalogue = listOf(swapped, bolt, cars, comedy)
        val picked = SimilarContentPicker.pick(
            source = catalogue,
            currentId = comedy.safeId,
            categories = comedy.categories + comedy.type,
            limit = 12,
            isAdmin = false
        )
        assertEquals(emptyList<Content>(), picked)
    }

    @Test
    fun theClosestTitlesSurviveTheLimit() {
        // نفس العمل: تصنيفان. القريب يشترك في الاثنين، والبعيد في واحد فقط
        // ومعرّفه يتقدّم أبجدياً. الحد ١: القريب هو الذي يبقى، ولو كان الترتيب
        // بالمعرّف وحده لعاد البعيد
        val current = movie("Cur", "الحالي", listOf("أفلام أنيميشن", "Netflix"), emptyList())
        val weak = movie("0Weak", "بعيد", listOf("Netflix"), emptyList())
        val strong = movie("9Strong", "قريب", listOf("أفلام أنيميشن", "Netflix"), emptyList())
        val picked = SimilarContentPicker.pick(
            source = listOf(weak, current, strong),
            currentId = current.safeId,
            categories = current.categories + current.type,
            limit = 1,
            isAdmin = false
        )
        assertEquals(listOf("9Strong"), picked.map { it.safeId })
    }

    @Test
    fun theSameTitleAlwaysGetsTheSameList() {
        val catalogue = listOf(swapped, bolt, cars, hebAswad, anotherDrama, comedy)
        val first = SimilarContentPicker.pick(catalogue, swapped.safeId, swapped.categories + swapped.type, 12, false)
        // ترتيب الكتالوج يختلف بين قراءة وأخرى: النتيجة يجب أن تبقى هي نفسها
        val shuffled = listOf(comedy, anotherDrama, cars, swapped, hebAswad, bolt)
        val second = SimilarContentPicker.pick(shuffled, swapped.safeId, swapped.categories + swapped.type, 12, false)
        println("deterministic: " + first.map { it.title } + " vs " + second.map { it.title })
        assertEquals(first.map { it.safeId }, second.map { it.safeId })
    }

    @Test
    fun theDownloadPurgeSparesAnUnfinishedDownload() {
        // ملف حالة موجود، والملف المكتمل غائب: تنزيل قائم، لا يُمسّ
        assertTrue(!DownloadPurgePolicy.isDead(hasSegmentedState = true, hasFile = false))
    }

    @Test
    fun theDownloadPurgeRemovesADeadRecord() {
        // لا حالة ولا ملف: سجلّ ميت
        assertTrue(DownloadPurgePolicy.isDead(hasSegmentedState = false, hasFile = false))
    }

    @Test
    fun theDownloadPurgeSparesACompletedDownload() {
        assertTrue(!DownloadPurgePolicy.isDead(hasSegmentedState = false, hasFile = true))
        assertTrue(!DownloadPurgePolicy.isDead(hasSegmentedState = true, hasFile = true))
    }
}
