package com.cinematixapp.app.utils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object GlobalPriorityManager {
    private val _isPlayerActive = MutableStateFlow(false)
    val isPlayerActive: StateFlow<Boolean> = _isPlayerActive.asStateFlow()

    private val _activeScreen = MutableStateFlow<String?>("home")
    val activeScreen: StateFlow<String?> = _activeScreen.asStateFlow()

    fun setPlayerActive(active: Boolean) {
        _isPlayerActive.value = active
    }

    fun setActiveScreen(screen: String?) {
        _activeScreen.value = screen
    }

    /**
     * Checks if the given component should be active based on global priority rules.
     * @param componentKey A unique key for the component (e.g. "home", "details", "kids")
     * @return true if the component can proceed with network/resource intensive tasks.
     */
    fun shouldProcess(componentKey: String?): Boolean {
        if (_isPlayerActive.value) return false // Player has 100% priority
        if (componentKey == null) return true
        return _activeScreen.value == componentKey
    }
}
