package com.cinematixapp.app.ui.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SeriesViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private var observeJob: Job? = null
    private var prefs: com.cinematixapp.app.PreferencesManager? = null

    fun setPreferencesManager(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        this.prefs = preferencesManager
        viewModelScope.launch {
            preferencesManager.isAdminFlow.collect { 
                _isAdmin.value = it
                observeSeries()
            }
        }

        // Reactively manage jobs based on active screen to save reads
        viewModelScope.launch {
            com.cinematixapp.app.utils.GlobalPriorityManager.activeScreen.collect { activeScreen ->
                if (activeScreen != "series") {
                    observeJob?.cancel()
                } else {
                    observeSeries()
                }
            }
        }
    }

    private val _heroState = MutableStateFlow<UiState>(UiState.Loading)
    val heroState: StateFlow<UiState> = _heroState.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // Categorized Flows
    private val _recentSeries = MutableStateFlow<List<Content>>(emptyList())
    val recentSeries: StateFlow<List<Content>> = _recentSeries.asStateFlow()

    private val _arabicSeries = MutableStateFlow<List<Content>>(emptyList())
    val arabicSeries: StateFlow<List<Content>> = _arabicSeries.asStateFlow()

    private val _turkishSeries = MutableStateFlow<List<Content>>(emptyList())
    val turkishSeries: StateFlow<List<Content>> = _turkishSeries.asStateFlow()

    private val _foreignSeries = MutableStateFlow<List<Content>>(emptyList())
    val foreignSeries: StateFlow<List<Content>> = _foreignSeries.asStateFlow()

    fun observeSeries() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch(Dispatchers.IO) {
            _heroState.value = UiState.Loading
            _uiState.value = UiState.Loading

            // 1. Observe Hero/Pinned Content specifically for 'series' page
            launch {
                repository.getHeroContentFlow("series", _isAdmin.value).collect { wrapper ->
                    val heroList = wrapper.data
                    if (heroList.isNotEmpty()) {
                        _heroState.value = UiState.Success(heroList)
                    }
                }
            }

            // 2. Individual Limited Category Observables
            val categories = listOf(
                Triple(_recentSeries, "series", null),
                Triple(_arabicSeries, "series", "مسلسلات عربي"),
                Triple(_turkishSeries, "series", "مسلسلات تركي"),
                Triple(_foreignSeries, "series", "مسلسلات اجنبي")
            )

            categories.forEach { (flow, type, keyword) ->
                launch {
                    repository.getContentByCategoryFlow(type, categories = keyword?.let { listOf(it) }, limit = 10, isAdmin = _isAdmin.value).collect { items ->
                        flow.value = items
                        
                        // Signal ready if we have basic data
                        if (_uiState.value is UiState.Loading && items.isNotEmpty()) {
                            _uiState.value = UiState.Success(emptyList())
                        }
                        
                        // Fallback Hero
                        if (_heroState.value is UiState.Loading && flow == _recentSeries && items.isNotEmpty()) {
                            _heroState.value = UiState.Success(items.take(3))
                        }
                    }
                }
            }
        }
    }

    fun refreshSeries() {
        repository.clearCache()
        observeSeries()
    }

    fun toggleMyList(content: Content) {
        prefs?.let { p ->
            if (p.isInMyList(content.safeId)) {
                p.removeFromMyList(content.safeId)
            } else {
                p.addToMyList(content)
            }
        }
    }

    fun isInMyList(contentId: String): Boolean {
        return prefs?.isInMyList(contentId) ?: false
    }

    fun loadSeries() {
        // Obsolete: Data is now loaded via observeSeries() and addSnapshotListener
    }
}
