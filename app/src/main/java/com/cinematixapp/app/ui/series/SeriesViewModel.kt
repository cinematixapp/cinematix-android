package com.cinematixapp.app.ui.series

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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.data.WatchlistSync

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
                // طلب انتهى بلا نتيجة ليس هيكلاً عائماً: محتوى أو فراغ أو فشل صريح
                repository.getHeroContentFlow("series", _isAdmin.value)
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
                        
                        // لا نعلن «نجاحاً بقائمة فارغة» كإشارة جهوزية: كانت
                        // حالة تكذب على أي قارئ لها. الشاشة تقرأ الأقسام نفسها
                        
                        // Fallback Hero
                        if (_heroState.value is UiState.Loading && flow == _recentSeries && items.isNotEmpty()) {
                            _heroState.value = UiState.Success(items.take(3))
                        }
                    }
                }
            }
        }
    }

    /**
     * انتظار إجابة كتالوج غير محفوظة، بسقف: الريفريش لا يُعلن انتهاءه على نسخة
     * قديمة، ولا يترك المؤشر معلّقاً إن لم تجب الشبكة.
     */
    suspend fun awaitFreshCatalog(timeoutMs: Long = 3_000L) {
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            repository.getAllActiveContentFlow().first { !it.isFromCache }
        }
    }

    fun refreshSeries() {
        repository.clearCache()
        observeSeries()
    }

    fun toggleMyList(content: Content) {
        WatchlistSync.toggle(viewModelScope, repository, prefs, content)
    }

    fun isInMyList(contentId: String): Boolean {
        return prefs?.isInMyList(contentId) ?: false
    }

    fun loadSeries() {
        // Obsolete: Data is now loaded via observeSeries() and addSnapshotListener
    }
}
