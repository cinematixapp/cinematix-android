package com.cinematixapp.app.utils

object ImageUtils {
    /**
     * Optimizes Hero Backdrop URLs for faster loading on mobile.
     * Replaces '/original/' with '/w780/' for TMDB images.
     */
    fun optimizeHeroUrl(url: String?): String = optimizeBackdropUrl(url)

    /**
     * Optimizes Backdrop URLs for TMDB.
     */
    fun optimizeBackdropUrl(url: String?): String {
        if (url.isNullOrEmpty()) return ""
        return if (url.contains("image.tmdb.org/t/p/original")) {
            url.replace("/original/", "/w780/")
        } else {
            url
        }
    }

    /**
     * Optimizes Poster URLs for TMDB.
     */
    fun optimizePosterUrl(url: String?): String {
        if (url.isNullOrEmpty()) return ""
        return if (url.contains("image.tmdb.org/t/p/original")) {
            url.replace("/original/", "/w342/")
        } else {
            url
        }
    }

    /**
     * Optimizes Logo URLs for TMDB.
     */
    fun optimizeLogoUrl(url: String?): String {
        if (url.isNullOrEmpty()) return ""
        return if (url.contains("image.tmdb.org/t/p/original")) {
            url.replace("/original/", "/w300/")
        } else {
            url
        }
    }
}
