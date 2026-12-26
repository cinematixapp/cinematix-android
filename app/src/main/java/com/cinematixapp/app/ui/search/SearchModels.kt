package com.cinematixapp.app.ui.search

import com.cinematixapp.app.ui.components.BundledImages

data class DiscoverCategory(
    val name: String,
    val imageUrl: String,
    val view: String? = null
)

val DISCOVER_CATEGORIES = listOf(
    DiscoverCategory("مصري", BundledImages.token("discover_egyptian")),
    DiscoverCategory("عربي", BundledImages.token("discover_arabic")),
    DiscoverCategory("تركي", BundledImages.token("discover_turkish")),
    DiscoverCategory("أجنبي", BundledImages.token("discover_western")),
    DiscoverCategory("برامج", BundledImages.token("discover_programs"), "programs"),
    DiscoverCategory("رمضان", BundledImages.token("discover_ramadan"), "ramadan"),
    DiscoverCategory("أطفال", BundledImages.token("discover_kids"), "kids"),
    DiscoverCategory("بوليوود", BundledImages.token("discover_bollywood")),
    DiscoverCategory("كوري", BundledImages.token("discover_korean")),
    DiscoverCategory("رومانسي", BundledImages.token("discover_romantic")),
    DiscoverCategory("عائلي", BundledImages.token("discover_family")),
    DiscoverCategory("كوميديا", BundledImages.token("discover_comedy")),
    DiscoverCategory("دراما", BundledImages.token("discover_drama")),
    DiscoverCategory("أكشن", BundledImages.token("discover_action")),
    DiscoverCategory("جريمة", BundledImages.token("discover_crime")),
    DiscoverCategory("خيال علمي", BundledImages.token("discover_sci_fi")),
    DiscoverCategory("رعب", BundledImages.token("discover_horror")),
    DiscoverCategory("تركي مدبلج", BundledImages.token("discover_turkish_dubbed")),
    DiscoverCategory("مسرح", BundledImages.token("discover_theatre")),
    DiscoverCategory("قريباً", BundledImages.token("discover_coming_soon"), "coming_soon")
)
