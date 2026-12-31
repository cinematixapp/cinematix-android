package com.cinematixapp.app.ui.notifications

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.local.AppDatabase
import com.cinematixapp.app.data.local.NotificationEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotificationsViewModel(application: Application) : AndroidViewModel(application) {
    private val notificationDao = AppDatabase.getDatabase(application).notificationDao()

    init {
        cleanupOldNotifications()
    }

    private fun cleanupOldNotifications() {
        viewModelScope.launch {
            val sevenDaysInMillis = 7 * 24 * 60 * 60 * 1000L
            val threshold = System.currentTimeMillis() - sevenDaysInMillis
            notificationDao.deleteOldNotifications(threshold)
        }
    }

    private val _selectedNotification = MutableStateFlow<NotificationEntity?>(null)
    val selectedNotification = _selectedNotification.asStateFlow()

    // القائمة تبدأ فارغة من stateIn، فكانت الشاشة تعرض «لا توجد إشعارات» قبل
    // أن تقرأ القاعدة شيئاً. هذه العلامة تفصل «لم تُقرأ بعد» عن «لا شيء»
    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    val notifications: StateFlow<List<NotificationEntity>> = notificationDao.getAllNotifications()
        .onEach { _isLoaded.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun markAllAsRead() {
        viewModelScope.launch {
            notificationDao.markAllAsRead()
        }
    }

    fun deleteNotification(id: Int) {
        viewModelScope.launch {
            notificationDao.deleteNotification(id)
        }
    }

    fun selectNotification(id: Int) {
        viewModelScope.launch {
            // Find and set the selected notification from current state immediately
            val notification = notifications.value.find { it.id == id }
            if (notification != null) {
                _selectedNotification.value = notification
            }
            
            // Mark as read in DB in background
            notificationDao.markAsRead(id)
        }
    }

    fun clearSelectedNotification() {
        _selectedNotification.value = null
    }
}
