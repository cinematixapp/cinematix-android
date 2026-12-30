package com.cinematixapp.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * إشارة «عاد التطبيق إلى الواجهة».
 *
 * الغرض: صاحب الحساب يعدّل في البانل ثم يفتح التطبيق، فيجب أن يرى الجديد في
 * تلك اللحظة لا بعد دقائق. تُطلق من MainActivity.onResume، فيقرأ المستمعون
 * فوراً. لا تعتمد على ProcessLifecycleOwner لأن androidx.lifecycle:lifecycle-process
 * ليس على الـclasspath، والـActivity نفسها عندها onResume فلا حاجة لحزمة جديدة.
 */
object AppForeground {

    private val _resumeTick = MutableStateFlow(0)
    val resumeTick: StateFlow<Int> = _resumeTick.asStateFlow()

    fun noteResume() {
        _resumeTick.value += 1
    }
}
