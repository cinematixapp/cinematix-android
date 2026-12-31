package com.cinematixapp.app.ui.movies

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
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.cinematixapp.app.data.WatchlistSync

class MoviesViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private var observeJob: Job? = null
    private var prefs: com.cinematixapp.app.PreferencesManager? = null

    fun setPreferencesManager(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        this.prefs = preferencesManager
        viewModelScope.launch {
            preferencesManager.isAdminFlow.collect { 
                _isAdmin.value = it
                observeMovies()
            }
        }

        // Reactively manage jobs based on active screen to save reads
        viewModelScope.launch {
            com.cinematixapp.app.utils.GlobalPriorityManager.activeScreen.collect { activeScreen ->
                if (activeScreen != "movies") {
                    observeJob?.cancel()
                } else {
                    observeMovies()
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
    private val _recentMovies = MutableStateFlow<List<Content>>(emptyList())
    val recentMovies: StateFlow<List<Content>> = _recentMovies.asStateFlow()

    private val _arabicMovies = MutableStateFlow<List<Content>>(emptyList())
    val arabicMovies: StateFlow<List<Content>> = _arabicMovies.asStateFlow()

    private val _turkishMovies = MutableStateFlow<List<Content>>(emptyList())
    val turkishMovies: StateFlow<List<Content>> = _turkishMovies.asStateFlow()

    private val _foreignMovies = MutableStateFlow<List<Content>>(emptyList())
    val foreignMovies: StateFlow<List<Content>> = _foreignMovies.asStateFlow()

    private val _indianMovies = MutableStateFlow<List<Content>>(emptyList())
    val indianMovies: StateFlow<List<Content>> = _indianMovies.asStateFlow()

    private val _animationMovies = MutableStateFlow<List<Content>>(emptyList())
    val animationMovies: StateFlow<List<Content>> = _animationMovies.asStateFlow()

    fun observeMovies() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch(Dispatchers.IO) {
            _heroState.value = UiState.Loading
            _uiState.value = UiState.Loading

            // 1. Observe Hero/Pinned Content specifically for 'movies' page
            launch {
                // طلب انتهى بلا نتيجة ليس هيكلاً عائماً: محتوى أو فراغ أو فشل صريح
                repository.getHeroContentFlow("movies", _isAdmin.value)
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
                Triple(_recentMovies, "movie", null),
                Triple(_arabicMovies, "movie", "افلام عربي"),
                Triple(_turkishMovies, "movie", "افلام تركي"),
                Triple(_foreignMovies, "movie", "افلام اجنبي"),
                Triple(_indianMovies, "movie", "افلام هندي"),
                Triple(_animationMovies, "movie", "افلام انميشن")
            )

            categories.forEach { (flow, type, keyword) ->
                launch {
                    repository.getContentByCategoryFlow(type, categories = keyword?.let { listOf(it) }, limit = 10, isAdmin = _isAdmin.value).collect { items ->
                        flow.value = items
                        
                        // لا نعلن «نجاحاً بقائمة فارغة» كإشارة جهوزية: كانت
                        // حالة تكذب على أي قارئ لها. الشاشة تقرأ الأقسام نفسها
                        
                        // Fallback Hero handled by repository now, but keeping this as extra safety
                        if (_heroState.value is UiState.Loading && flow == _recentMovies && items.isNotEmpty()) {
                            _heroState.value = UiState.Success(items.take(3))
                        }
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

    /**
     * انتظار إجابة كتالوج غير محفوظة، بسقف: الريفريش لا يُعلن انتهاءه على نسخة
     * قديمة، ولا يترك المؤشر معلّقاً إن لم تجب الشبكة.
     */
    suspend fun awaitFreshCatalog(timeoutMs: Long = 3_000L) {
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            repository.getAllActiveContentFlow().first { !it.isFromCache }
        }
    }

    fun refreshMovies() {
        repository.clearCache()
        observeMovies()
    }

    fun loadMovies() {
        // Obsolete: Data is now loaded via observeMovies() and addSnapshotListener
    }
}
