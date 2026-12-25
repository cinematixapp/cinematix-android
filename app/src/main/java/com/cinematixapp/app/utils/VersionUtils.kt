package com.cinematixapp.app.utils

object VersionUtils {
    /**
     * Compares two semantic versions.
     * Returns true if latestVersion is greater than currentVersion.
     */
    fun isUpdateAvailable(currentVersion: String, latestVersion: String): Boolean {
        if (latestVersion.isEmpty()) return false
        
        val currentParts = currentVersion.split(".").map { it.toIntOrNull() ?: 0 }
        val latestParts = latestVersion.split(".").map { it.toIntOrNull() ?: 0 }

        val length = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until length) {
            val c = currentParts.getOrElse(i) { 0 }
            val l = latestParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (c > l) return false
        }
        return false
    }
}
