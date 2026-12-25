package com.cinematixapp.app.data

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * نطاق يعيش مع العملية، لكتابات لا يجوز أن تُلغى بمجرد الخروج من الشاشة
 * (حفظ الملف الشخصي مثلاً). ليس بديلاً عن viewModelScope للعمل المرتبط بالواجهة.
 *
 * أي استثناء لا يلتقطه المستدعي يُسجَّل هنا بدل أن يُسقط التطبيق: نطاق بلا
 * معالج يمرّر الاستثناء إلى معالج الافتراضي الذي يقتل العملية.
 */
private val appWriteHandler = CoroutineExceptionHandler { _, throwable ->
    android.util.Log.e("AppScope", "Uncaught error in app write scope: ${throwable.message}")
}

internal val appWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + appWriteHandler)
