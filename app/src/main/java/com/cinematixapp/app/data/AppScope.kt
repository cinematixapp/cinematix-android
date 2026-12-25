package com.cinematixapp.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * نطاق يعيش مع العملية، لكتابات لا يجوز أن تُلغى بمجرد الخروج من الشاشة
 * (حفظ الملف الشخصي مثلاً). ليس بديلاً عن viewModelScope للعمل المرتبط بالواجهة.
 */
internal val appWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
