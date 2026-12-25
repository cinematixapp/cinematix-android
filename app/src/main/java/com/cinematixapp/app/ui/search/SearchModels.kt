package com.cinematixapp.app.ui.search

data class DiscoverCategory(
    val name: String,
    val imageUrl: String,
    val view: String? = null
)

val DISCOVER_CATEGORIES = listOf(
    DiscoverCategory("مصري", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/EGYPTIAN_AR/original/EGYPTIAN_AR.png"),
    DiscoverCategory("عربي", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/Arabic_AR/original/Arabic_AR.png"),
    DiscoverCategory("تركي", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/TURKISH_AR/original/TURKISH_AR.png"),
    DiscoverCategory("أجنبي", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/Western_AR/original/Western_AR.png"),
    DiscoverCategory("برامج", "https://shahid.mbc.net/mediaObject/6c144cf5-b749-4949-80d4-e0a526e934e2?width=150&version=1&type=avif&q=80", "programs"),
    DiscoverCategory("رمضان", "https://i.suar.me/Pzmwp/l", "ramadan"),
    DiscoverCategory("أطفال", "https://i.suar.me/5L97M/l", "kids"),
    DiscoverCategory("بوليوود", "https://shahid.mbc.net/mediaObject/0a0b4301-e7ec-4bac-92da-69cf7b5592b3?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("كوري", "https://shahid.mbc.net/mediaObject/415d1bbb-1f6c-44bb-ad0a-4574c17593a6?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("رومانسي", "https://shahid.mbc.net/mediaObject/8863e770-c5b3-4f39-9feb-458f28fe016e?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("عائلي", "https://shahid.mbc.net/mediaObject/45b5f1b0-0ea8-490c-9f1e-109a595980d7?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("كوميديا", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/Comedy_AR/original/Comedy_AR.png"),
    DiscoverCategory("دراما", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/Drama_AR/original/Drama_AR.png"),
    DiscoverCategory("أكشن", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/ACTION_AR/original/ACTION_AR.png"),
    DiscoverCategory("جريمة", "https://shahid.mbc.net/mediaObject/36a4d2df-1cd6-4a7f-bd0a-3926be7b7415?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("خيال علمي", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/FANTASY_SCI_FI_AR/original/FANTASY_SCI_FI_AR.png"),
    DiscoverCategory("رعب", "https://shahid.mbc.net/mediaObject/d53069d1-63a3-4e89-9f41-0ae1220b7eab?width=150&version=1&type=avif&q=80"),
    DiscoverCategory("تركي مدبلج", "https://shahid.mbc.net/mediaObject/c7e6b36b-1b50-4a22-bbef-05288dd2d511"),
    DiscoverCategory("مسرح", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/THEATRE_AR/original/THEATRE_AR.png"),
    DiscoverCategory("قريباً", "https://shahid.mbc.net/mediaObject/Curation_2024/Explore/Items/SOON_AR/original/SOON_AR.png", "coming_soon")
)
