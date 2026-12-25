package com.cinematixapp.app.utils

object SearchUtils {
    /**
     * Normalizes Arabic text and converts to lowercase for consistent search results.
     * Replaces variations of Alif with a plain Alif, Taa Marbuta with Haa, etc.
     */
    fun normalize(text: String): String {
        return text.trim()
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ة", "ه")
            .replace("ى", "ي")
            .lowercase()
    }

    /**
     * Checks if a search query matches any relevant field in the content.
     */
    fun matches(query: String, target: String): Boolean {
        if (query.isEmpty()) return true
        return normalize(target).contains(normalize(query))
    }
}
