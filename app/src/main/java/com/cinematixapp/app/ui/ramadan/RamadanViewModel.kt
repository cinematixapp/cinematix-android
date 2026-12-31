package com.cinematixapp.app.ui.ramadan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.Load
import com.cinematixapp.app.data.LOAD_COLD_START_TIMEOUT_MS
import com.cinematixapp.app.data.LOAD_FIRST_RESULT_TIMEOUT_MS
import com.cinematixapp.app.data.asLoad
import com.cinematixapp.app.data.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.data.WatchlistSync

class RamadanViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private var prefs: com.cinematixapp.app.PreferencesManager? = null

    fun setPreferencesManager(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        this.prefs = preferencesManager
        viewModelScope.launch {
            preferencesManager.isAdminFlow.collect { 
                _isAdmin.value = it
                observeRamadan()
            }
        }

        // Reactively manage jobs based on active screen to save reads
        viewModelScope.launch {
            com.cinematixapp.app.utils.GlobalPriorityManager.activeScreen.collect { activeScreen ->
                if (activeScreen != "ramadan") {
                    observeJob?.cancel()
                } else {
                    observeRamadan()
                }
            }
        }
    }

    private var observeJob: kotlinx.coroutines.Job? = null

    private val _heroState = MutableStateFlow<UiState>(UiState.Loading)
    val heroState: StateFlow<UiState> = _heroState.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _latestAdditions = MutableStateFlow<List<Content>>(emptyList())
    val latestAdditions: StateFlow<List<Content>> = _latestAdditions.asStateFlow()

    private val _top10Ramadan = MutableStateFlow<List<Content>>(emptyList())
    val top10Ramadan: StateFlow<List<Content>> = _top10Ramadan.asStateFlow()

    private val _ramadanSeries = MutableStateFlow<List<Content>>(emptyList())
    val ramadanSeries: StateFlow<List<Content>> = _ramadanSeries.asStateFlow()

    private val _ramadanPrograms = MutableStateFlow<List<Content>>(emptyList())
    val ramadanPrograms: StateFlow<List<Content>> = _ramadanPrograms.asStateFlow()

    fun observeRamadan() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch(Dispatchers.IO) {
            _heroState.value = UiState.Loading
            _uiState.value = UiState.Loading

            // 1. Observe Hero Content
            launch {
                // طلب انتهى بلا نتيجة ليس هيكلاً عائماً: محتوى أو فراغ أو فشل صريح
                repository.getHeroContentFlow("ramadan", _isAdmin.value)
                    .asLoad(
                        timeoutMs = LOAD_FIRST_RESULT_TIMEOUT_MS,
                        firstTimeoutMs = LOAD_COLD_START_TIMEOUT_MS
                    )
                    .collect { load ->
                        when (load) {
                            is Load.Content -> _heroState.value =
                                if (load.data.isEmpty()) UiState.Empty else UiState.Success(load.data)
                            is Load.Empty -> _heroState.value = UiState.Empty
                            is Load.Failed -> _heroState.value = UiState.Error(load.message, load.messageRes)
                            is Load.Loading ->
                                if (_heroState.value !is UiState.Success) _heroState.value = UiState.Loading
                        }
                    }
            }

            // 2. Observe Top 10 Ramadan
            launch {
                // الوضع الآمن وحده لم يكن كافياً: ملف الطفل يرشّح أيضاً، وهو
                // المصدر نفسه الذي ترشّح به بقية الشاشات
                val isKidsMode = com.cinematixapp.app.data.ContentRepository.getInstance().kidsOnlyFlow.value
                val firestoreTop10 = repository.fetchTop10Content(
                    pageKey = "ramadan",
                    kidsMode = isKidsMode,
                    isAdmin = _isAdmin.value
                )
                if (firestoreTop10.isNotEmpty()) {
                    _top10Ramadan.value = firestoreTop10
                }
                
                repository.getContentByCategoryFlow(
                    categories = listOf("رمضان", "مسلسلات رمضان", "حصرياً لرمضان", "برامج رمضان"),
                    limit = 50,
                    isAdmin = _isAdmin.value
                ).collect { ramadanItems ->
                    // Fallback to rating if Firestore Top 10 is empty
                    if (_top10Ramadan.value.isEmpty()) {
                        val top10 = ramadanItems.sortedByDescending { it.rating?.toString()?.toDoubleOrNull() ?: 0.0 }
                            .take(10)
                        _top10Ramadan.value = top10
                    }
                    
                    // 3. Other sections
                    val sortedRamadan = ramadanItems.sortedByDescending { it.effectiveUpdateDate }
                    _latestAdditions.value = sortedRamadan.take(10)
                    _ramadanSeries.value = ramadanItems.filter { it.categories.contains("مسلسلات رمضان") }
                        .sortedByDescending { it.effectiveUpdateDate }.take(10)
                    _ramadanPrograms.value = ramadanItems.filter { it.categories.contains("برامج رمضان") }
                        .sortedByDescending { it.effectiveUpdateDate }.take(10)
                    
                    _uiState.value = UiState.Success(ramadanItems)
                }
            }
        }
    }

    fun toggleMyList(content: Content) {
        WatchlistSync.toggle(viewModelScope, repository, prefs, content)
    }

    fun isInMyList(contentId: String): Boolean {
        return prefs?.isInMyList(contentId) ?: false
    }
}
