package com.cinematixapp.app.ui.search

import com.cinematixapp.app.R
import com.cinematixapp.app.ui.components.BundledImages

data class DiscoverCategory(
    /** مفتاح التصفية المحفوظ: يبقى عربياً لأنه يُقارن ببيانات الخادم */
    val name: String,
    val imageUrl: String,
    val view: String? = null,
    /** معرّف النص المعروض (وصف الصورة) */
    val labelRes: Int? = null
)

val DISCOVER_CATEGORIES = listOf(
    DiscoverCategory("مصري", BundledImages.token("discover_egyptian"), labelRes = R.string.discover_egyptian),
    DiscoverCategory("عربي", BundledImages.token("discover_arabic"), labelRes = R.string.discover_arabic),
    DiscoverCategory("تركي", BundledImages.token("discover_turkish"), labelRes = R.string.discover_turkish),
    DiscoverCategory("أجنبي", BundledImages.token("discover_western"), labelRes = R.string.discover_foreign),
    DiscoverCategory("برامج", BundledImages.token("discover_programs"), "programs", labelRes = R.string.discover_programs),
    DiscoverCategory("رمضان", BundledImages.token("discover_ramadan"), "ramadan", labelRes = R.string.discover_ramadan),
    DiscoverCategory("أطفال", BundledImages.token("discover_kids"), "kids", labelRes = R.string.discover_kids),
    DiscoverCategory("بوليوود", BundledImages.token("discover_bollywood"), labelRes = R.string.discover_bollywood),
    DiscoverCategory("كوري", BundledImages.token("discover_korean"), labelRes = R.string.discover_korean),
    DiscoverCategory("رومانسي", BundledImages.token("discover_romantic"), labelRes = R.string.discover_romantic),
    DiscoverCategory("عائلي", BundledImages.token("discover_family"), labelRes = R.string.discover_family),
    DiscoverCategory("كوميديا", BundledImages.token("discover_comedy"), labelRes = R.string.discover_comedy),
    DiscoverCategory("دراما", BundledImages.token("discover_drama"), labelRes = R.string.discover_drama),
    DiscoverCategory("أكشن", BundledImages.token("discover_action"), labelRes = R.string.discover_action),
    DiscoverCategory("جريمة", BundledImages.token("discover_crime"), labelRes = R.string.discover_crime),
    DiscoverCategory("خيال علمي", BundledImages.token("discover_sci_fi"), labelRes = R.string.discover_scifi),
    DiscoverCategory("رعب", BundledImages.token("discover_horror"), labelRes = R.string.discover_horror),
    DiscoverCategory("تركي مدبلج", BundledImages.token("discover_turkish_dubbed"), labelRes = R.string.discover_turkish_dubbed),
    DiscoverCategory("مسرح", BundledImages.token("discover_theatre"), labelRes = R.string.discover_theatre),
    DiscoverCategory("قريباً", BundledImages.token("discover_coming_soon"), "coming_soon", labelRes = R.string.discover_coming_soon),
)
