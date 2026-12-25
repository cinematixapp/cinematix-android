package com.cinematixapp.app.utils

import android.os.Build
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.text.SimpleDateFormat
import java.util.*

object SchedulerHelper {

    // قائمة بأشهر صيغ التواريخ التي قد ترسلها لوحة التحكم لضمان أقصى توافق
    private val dateFormats = arrayOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd hh:mm:ss a",
        "yyyy-MM-dd hh:mm a",
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy hh:mm:ss a",
        "dd/MM/yyyy hh:mm a",
        "dd-MM-yyyy HH:mm:ss",
        "dd-MM-yyyy HH:mm",
        "yyyy-MM-dd",
        "dd/MM/yyyy",
        "dd-MM-yyyy"
    )

    /**
     * للتحقق مما إذا كان العنصر (العمل أو الحلقة) يجب عرضه حالياً أم لا
     * @param isScheduled هل العنصر مجدول؟
     * @param scheduledAt تاريخ النشر المجدول (String ISO 8601 أو Timestamp أو Long)
     * @param isAdmin هل المستخدم الحالي مسؤول؟
     * @return true إذا كان يجب إظهار العنصر للمستخدم، false إذا يجب إخفاؤه
     */
    fun shouldDisplay(isScheduled: Boolean?, scheduledAt: Any?, isAdmin: Boolean = false): Boolean {
        // 1. إذا كان المستخدم مسؤولاً، نعرض له كل شيء للمعاينة
        if (isAdmin) {
            return true
        }

        // 2. محاولة الحصول على وقت الجدولة بالملي ثانية
        val scheduledMillis = when (scheduledAt) {
            is String -> parseScheduledDateToMillis(scheduledAt)
            is Long -> scheduledAt
            is Double -> scheduledAt.toLong()
            is com.google.firebase.Timestamp -> scheduledAt.toDate().time
            is Date -> scheduledAt.time
            else -> 0L
        }

        val currentTime = System.currentTimeMillis()
        
        // --- تطبيق المنطق المعتمد ---

        // أ. إذا كانت علامة الجدولة مفعلة والتاريخ مفقود أو غير صالح -> إخفاء (قاعدة 1)
        if (isScheduled == true && scheduledMillis <= 0L) {
            return false
        }

        // ب. إذا كان هناك تاريخ جدولة مستقبلي -> إخفاء (قاعدة 2)
        if (scheduledMillis > currentTime) {
            return false
        }

        return true
    }

    /**
     * يحسب الوقت المتبقي بالملي ثانية حتى أقرب موعد نشر مجدول في القائمة.
     * يستخدم لتشغيل تحديث تلقائي للواجهة فور وصول الموعد.
     */
    fun getDelayUntilNextPublication(items: List<com.cinematixapp.app.data.Content>): Long {
        val now = System.currentTimeMillis()
        var nextTime = Long.MAX_VALUE

        items.forEach { item ->
            // فحص العمل نفسه
            if (item.isScheduled == true) {
                val sched = parseDate(item.scheduledAt)
                if (sched > now && sched < nextTime) {
                    nextTime = sched
                }
            }
            
            // فحص الحلقات داخل المواسم (للمسلسلات)
            item.seasons.forEach { season ->
                season.episodes.forEach { ep ->
                    if (ep.isScheduled == true) {
                        val sched = parseDate(ep.scheduledAt)
                        if (sched > now && sched < nextTime) {
                            nextTime = sched
                        }
                    }
                }
            }
        }

        return if (nextTime == Long.MAX_VALUE) -1L else (nextTime - now)
    }

    private fun parseDate(date: Any?): Long {
        return try {
            when (date) {
                is com.google.firebase.Timestamp -> date.toDate().time
                is java.util.Date -> date.time
                is Long -> date
                is Double -> date.toLong()
                is String -> parseScheduledDateToMillis(date)
                else -> 0L
            }
        } catch (_: Exception) { 0L }
    }

    /**
     * يحول نصوص التواريخ بصيغ مختلفة إلى Epoch Millis بدقة
     */
    fun parseScheduledDateToMillis(dateStr: String): Long {
        if (dateStr.isBlank()) return 0L

        // 0. إذا كان النص عبارة عن أرقام فقط (Timestamp كـ String)
        val numericTime = dateStr.toLongOrNull()
        if (numericTime != null) return numericTime

        // 1. المحاولة بالطريقة الحديثة أولاً (API 26+) لدقتها مع المناطق الزمنية
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                return Instant.parse(dateStr).toEpochMilli()
            } catch (e: Exception) {
                try {
                    return OffsetDateTime.parse(dateStr).toInstant().toEpochMilli()
                } catch (e2: Exception) {
                    // استمر للمحاولة بالصيغ اليدوية
                }
            }
        }

        // 2. المحاولة اليدوية عبر قائمة الصيغ المدعومة
        for (format in dateFormats) {
            try {
                val sdf = SimpleDateFormat(format, Locale.US)
                sdf.setLenient(false) // منع المطابقة الجزئية أو التخمين الخاطئ

                if (format.contains("Z") || dateStr.endsWith("Z")) {
                    sdf.timeZone = TimeZone.getTimeZone("UTC")
                } else {
                    sdf.timeZone = TimeZone.getDefault()
                }
                
                // تنظيف النص في حال وجود حرف Z أو T لصيغ لا تدعمها SimpleDateFormat مباشرة
                var cleanDate = dateStr
                if (!format.contains("'T'") && dateStr.contains("T")) {
                    cleanDate = cleanDate.replace("T", " ")
                }
                if (!format.contains("Z") && !format.contains("'Z'") && cleanDate.endsWith("Z")) {
                    cleanDate = cleanDate.substring(0, cleanDate.length - 1)
                }

                val parsedDate = sdf.parse(cleanDate)
                if (parsedDate != null) return parsedDate.time
            } catch (e: Exception) {
                // استمر لتجربة الصيغة التالية
            }
        }
        
        return 0L
    }
}
