package com.cinematixapp.app.utils

import org.junit.Test
import org.junit.Assert.*
import java.text.SimpleDateFormat
import java.util.*

class SchedulerHelperTest {

    private val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    @Test
    fun `shouldDisplay returns true for admin even if future date`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, 1) // Tomorrow
        val futureDate = sdf.format(calendar.time)

        // Updated logic: Admin should see everything
        val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = futureDate, isAdmin = true)
        
        assertTrue("Scheduled content for tomorrow should be VISIBLE for Admin", result)
    }

    @Test
    fun `shouldDisplay returns false for future date for normal user`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, 1) // Tomorrow
        val futureDate = sdf.format(calendar.time)

        val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = futureDate, isAdmin = false)
        
        assertFalse("Scheduled content for tomorrow should be HIDDEN for normal user", result)
    }

    @Test
    fun `shouldDisplay returns false for future date even if isScheduled is false`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, 1) // Tomorrow
        val futureDate = sdf.format(calendar.time)

        // The core requirement: If date is future, hide it even if flag is missing
        val result = SchedulerHelper.shouldDisplay(isScheduled = false, scheduledAt = futureDate, isAdmin = false)
        
        assertFalse("Future date should be hidden even if isScheduled is false", result)
    }

    @Test
    fun `shouldDisplay returns true for past date`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1) // Yesterday
        val pastDate = sdf.format(calendar.time)

        val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = pastDate, isAdmin = false)
        
        assertTrue("Past scheduled content should be visible", result)
    }

    @Test
    fun `should correctly handle various time formats and NOT show future times`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.HOUR_OF_DAY, 2) // 2 hours in future (today)
        
        val formatsWithTime = listOf(
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd hh:mm a",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd'T'HH:mm"
        )
        
        formatsWithTime.forEach { format ->
            val dateStr = SimpleDateFormat(format, Locale.US).format(calendar.time)
            val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = dateStr)
            assertFalse("Scheduled content for 2 hours later today ($dateStr) should be HIDDEN with format: $format", result)
        }
    }

    @Test
    fun `should correctly handle various time formats and SHOW past times`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.HOUR_OF_DAY, -2) // 2 hours in past (today)
        
        val formatsWithTime = listOf(
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd hh:mm a",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd'T'HH:mm"
        )
        
        formatsWithTime.forEach { format ->
            val dateStr = SimpleDateFormat(format, Locale.US).format(calendar.time)
            val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = dateStr)
            assertTrue("Scheduled content from 2 hours ago today ($dateStr) should be VISIBLE with format: $format", result)
        }
    }

    @Test
    fun `shouldDisplay handles multiple date formats correctly`() {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1) // Yesterday
        
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
        
        formats.forEach { format ->
            val dateStr = SimpleDateFormat(format, Locale.US).format(calendar.time)
            val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = dateStr)
            assertTrue("Should correctly parse and show content for past date with format: $format", result)
        }
    }

    @Test
    fun `shouldDisplay returns false for missing date when scheduled`() {
        val result = SchedulerHelper.shouldDisplay(isScheduled = true, scheduledAt = null)
        assertFalse("Scheduled content with missing date should be hidden (Security First)", result)
    }

    @Test
    fun `shouldDisplay returns true for missing date when NOT scheduled`() {
        val result = SchedulerHelper.shouldDisplay(isScheduled = false, scheduledAt = null)
        assertTrue("Non-scheduled content with no date should be visible", result)
    }
}
