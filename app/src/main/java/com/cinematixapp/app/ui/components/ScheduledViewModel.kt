package com.cinematixapp.app.ui.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.CountdownState
import com.cinematixapp.app.Movie
import com.cinematixapp.app.utils.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ScheduledViewModel : ViewModel() {

    private val _countdownState = MutableStateFlow(CountdownState())
    val countdownState = _countdownState.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked = _isUnlocked.asStateFlow()

    fun startCountdown(movie: Movie) {
        if (!movie.isScheduled) {
            _isUnlocked.value = true
            return
        }

        viewModelScope.launch {
            while (true) {
                val state = TimeUtils.calculateCountdown(movie.scheduledAt)
                _countdownState.value = state
                
                if (state.isFinished) {
                    _isUnlocked.value = true
                    break
                }
                
                delay(1000) // تحديث كل ثانية
            }
        }
    }
}
