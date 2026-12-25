package com.cinematixapp.app.utils

import com.cinematixapp.app.CountdownState
import com.cinematixapp.app.Movie
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

object TimeUtils {

    /**
     * تحويل سلسلة ISO إلى Instant مع مراعاة المناطق الزمنية
     */
    fun parseIsoToInstant(isoString: String): Instant? {
        return try {
            ZonedDateTime.parse(isoString, DateTimeFormatter.ISO_DATE_TIME).toInstant()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * التحقق مما إذا كان العمل يجب أن يظهر للمستخدم
     */
    fun isItemVisible(item: Movie): Boolean {
        if (!item.isScheduled) return true
        val scheduledInstant = parseIsoToInstant(item.scheduledAt) ?: return true
        return Instant.now().isAfter(scheduledInstant)
    }

    /**
     * حساب الوقت المتبقي وتحويله إلى حالة العداد التنازلي
     */
    fun calculateCountdown(scheduledAt: String): CountdownState {
        val target = parseIsoToInstant(scheduledAt) ?: return CountdownState(isFinished = true)
        val now = Instant.now()
        
        if (now.isAfter(target)) {
            return CountdownState(isFinished = true, progress = 1f)
        }

        val duration = Duration.between(now, target)
        
        return CountdownState(
            days = duration.toDays(),
            hours = duration.toHours() % 24,
            minutes = duration.toMinutes() % 60,
            seconds = duration.seconds % 60,
            isFinished = false
        )
    }
}
