package com.cinematixapp.app.ui.kids

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.data.LOAD_COLD_START_TIMEOUT_MS
import com.cinematixapp.app.data.LOAD_FIRST_RESULT_TIMEOUT_MS
import com.cinematixapp.app.data.Load
import com.cinematixapp.app.data.asLoad
import com.cinematixapp.app.data.toUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.data.WatchlistSync
import com.cinematixapp.app.R

class KidsViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private var prefs: com.cinematixapp.app.PreferencesManager? = null

    fun setPreferencesManager(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        this.prefs = preferencesManager
        viewModelScope.launch {
            preferencesManager.isAdminFlow.collect { 
                _isAdmin.value = it
                observeKids()
            }
        }

        // Reactively manage jobs based on active screen to save reads
        viewModelScope.launch {
            com.cinematixapp.app.utils.GlobalPriorityManager.activeScreen.collect { activeScreen ->
                if (activeScreen != "kids") {
                    observeJob?.cancel()
                } else {
                    observeKids()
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

    private val _latestKids = MutableStateFlow<List<Content>>(emptyList())
    val latestKids: StateFlow<List<Content>> = _latestKids.asStateFlow()

    private val _kidsMovies = MutableStateFlow<List<Content>>(emptyList())
    val kidsMovies: StateFlow<List<Content>> = _kidsMovies.asStateFlow()

    private val _kidsSeries = MutableStateFlow<List<Content>>(emptyList())
    val kidsSeries: StateFlow<List<Content>> = _kidsSeries.asStateFlow()

    fun observeKids() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch(Dispatchers.IO) {
            _heroState.value = UiState.Loading
            _uiState.value = UiState.Loading

            // البطل: حالة نهائية مضمونة (محتوى أو فراغ أو فشل) لا هيكل عائم
            launch {
                repository.getHeroContentFlow("kids", _isAdmin.value)
                    .asLoad(timeoutMs = LOAD_FIRST_RESULT_TIMEOUT_MS, firstTimeoutMs = LOAD_COLD_START_TIMEOUT_MS)
                    .collect { load -> _heroState.value = load.toUiState() }
            }

            // فشل الكتالوج يجب أن يصل لكل شاشة تعتمد عليه، لا للرئيسية وحدها
            launch {
                repository.catalogFailedFlow().collect { failed ->
                    if (failed && _uiState.value is UiState.Loading) {
                        _uiState.value = UiState.Error("", R.string.home_load_failed_title)
                    }
                }
            }

            launch {
                repository.getContentByCategoryFlow(
                    categories = listOf("افلام أنميشن", "مسلسلات أنميشن", "كرتون"),
                    limit = 50,
                    kidsMode = true,
                    isAdmin = _isAdmin.value
                ).collect { kidsItems ->
                    _latestKids.value = kidsItems.take(10)
                    _kidsMovies.value = kidsItems.filter { it.categories.contains("افلام أنميشن") || it.categories.contains("أفلام أنيميشن") }.take(10)
                    _kidsSeries.value = kidsItems.filter { it.categories.contains("مسلسلات أنميشن") || it.categories.contains("مسلسلات أنيميشن") }.take(10)
                    
                    // فراغ ≠ محتوى: الحالة الفارغة لها شاشتها ونصّها
                    _uiState.value = if (kidsItems.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Success(kidsItems)
                    }
                    
                    if (_heroState.value is UiState.Loading && kidsItems.isNotEmpty()) {
                        _heroState.value = UiState.Success(kidsItems.take(3))
                    }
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
