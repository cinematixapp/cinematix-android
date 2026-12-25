package com.cinematixapp.app.utils

import java.util.Locale

object FormatUtils {
    /**
     * Formats view counts:
     * - 1 to 999: raw number (e.g., 500)
     * - 1000+: K notation (e.g., 1K, 1.1K)
     * - 1,000,000+: M notation (e.g., 1M, 1.5M)
     * 
     * Uses the logic provided by the user for broader suffix support and precise decimal handling.
     */
    fun formatViewsCount(views: Long): String {
        if (views < 1000) return views.toString()
        val exp = (Math.log(views.toDouble()) / Math.log(1000.0)).toInt()
        val format = String.format(Locale.US, "%.1f", views / Math.pow(1000.0, exp.toDouble()))
        val suffix = "KMGTPE"[exp - 1]
        
        return if (format.endsWith(".0")) {
            format.substring(0, format.length - 2) + suffix
        } else {
            format + suffix
        }
    }

    /**
     * Extracts the season number from strings like "الموسم 1: الحلقة 5"
     */
    fun extractSeasonNumber(episodeInfo: String?): Int {
        if (episodeInfo.isNullOrBlank()) return 1
        val regex = "الموسم\\s*(\\d+)".toRegex()
        val match = regex.find(episodeInfo)
        return match?.groupValues?.get(1)?.toIntOrNull() ?: 1
    }

    /**
     * يحول مدة العمل إلى تنسيق احترافي (1h 13m) أو (53m)
     * يدعم: أرقام، نصوص ("53:00")، أو "125 دقيقة"
     */
    fun formatDuration(duration: Any?): String {
        if (duration == null) return ""
        
        val totalMinutes: Int = when (duration) {
            is Number -> duration.toInt()
            is String -> {
                val clean = duration.trim().lowercase()
                when {
                    // الصيغة 1h 45m أو 1h أو 45m
                    clean.contains("h") || (clean.contains("m") && !clean.contains(":")) -> {
                        val hRegex = "(\\d+)\\s*h".toRegex()
                        val mRegex = "(\\d+)\\s*m".toRegex()
                        val h = hRegex.find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        val m = mRegex.find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                        
                        if (h > 0 || m > 0) {
                            h * 60 + m
                        } else {
                            clean.filter { it.isDigit() }.toIntOrNull() ?: 0
                        }
                    }
                    // HH:MM:SS أو MM:SS
                    clean.contains(":") -> {
                        val parts = clean.split(":")
                        if (parts.size >= 3) {
                            val h = parts[0].toIntOrNull() ?: 0
                            val m = parts[1].toIntOrNull() ?: 0
                            h * 60 + m
                        } else if (parts.size == 2) {
                            val m = parts[0].toIntOrNull() ?: 0
                            m
                        } else 0
                    }
                    else -> clean.filter { it.isDigit() }.toIntOrNull() ?: 0
                }
            }
            else -> 0
        }

        if (totalMinutes <= 0) return ""
        
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
