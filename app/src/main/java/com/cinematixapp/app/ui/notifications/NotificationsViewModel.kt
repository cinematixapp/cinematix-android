package com.cinematixapp.app.ui.notifications

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.ContentRepository
import com.cinematixapp.app.data.local.AppDatabase
import com.cinematixapp.app.data.local.NotificationEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.retryWhen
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

    // فشل قراءة الإشعارات: كان العلم يُرفع عند أول إجابة فقط، فاستعلام يفشل
    // يُبقي الشاشة على التحميل بلا نهاية. هذه حالته الثالثة ومخرجها
    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    private val retrySignal = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** إعادة الاشتراك بعد فشل: الزر في الشاشة ينادي هذا. */
    fun retryLoad() {
        _loadFailed.value = false
        retrySignal.tryEmit(Unit)
    }

    private val repo = ContentRepository.getInstance()

    // في ملف الطفل: الإشعار الذي يقود إلى عمل لا يستطيع فتحه لا يُعرض له.
    // إشعار بلا معرّف عمل خبر عام، فيبقى كما هو
    val notifications: StateFlow<List<NotificationEntity>> = combine(
        notificationDao.getAllNotifications(),
        repo.kidsOnlyFlow,
        repo.kidsSafeContentIdsFlow()
    ) { all, kids, safeIds ->
        if (!kids) all
        else all.filter { notification ->
            notification.contentId == null || notification.contentId in safeIds
        }
    }
        .retryWhen { _, _ ->
            _loadFailed.value = true
            retrySignal.first()
            _loadFailed.value = false
            true
        }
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
