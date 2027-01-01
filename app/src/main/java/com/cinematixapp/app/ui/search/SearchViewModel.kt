package com.cinematixapp.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.utils.SearchUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()

    /** تحديث نتائج البحث: كتالوج جديد فعلاً، ثم انتظار إجابة ليست من النسخة المحفوظة. */
    suspend fun refreshCatalog(timeoutMs: Long = 3_000L) {
        repository.retryCatalog()
        kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
            repository.getAllActiveContentFlow().first { !it.isFromCache }
        }
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Content>>(emptyList())
    val searchResults: StateFlow<List<Content>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _selectedTab = MutableStateFlow("الكل")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    // هل أجاب الكتالوج مرة واحدة على الأقل؟ بلا هذا كان البحث يفرّق بين
    // «لا نتائج» و«لم يُقرأ الكتالوج بعد» بالفراغ نفسه، فيقول «لا توجد نتائج»
    // على عنوان موجود لمجرد أن الكاش لم يصل
    private val _isContentReady = MutableStateFlow(false)
    val isContentReady: StateFlow<Boolean> = _isContentReady.asStateFlow()

    // فشل قراءة الكتالوج. كان العلم الوحيد هو «أجاب مرة»، فطلب فشل يُبقي
    // الشاشة على مؤشر لا ينتهي بلا مخرج. الفشل حالة ثالثة لها إعادة محاولة
    private val _contentFailed = MutableStateFlow(false)
    val contentFailed: StateFlow<Boolean> = _contentFailed.asStateFlow()

    private var allContentCache: List<Content> = emptyList()
    private var allContentJob: Job? = null
    private var searchJob: Job? = null
    private var prefsManager: com.cinematixapp.app.PreferencesManager? = null

    init {
        // Obsolete initialization, moved to activity/fragment context to provide preferencesManager
    }

    fun init(preferencesManager: com.cinematixapp.app.PreferencesManager) {
        this.prefsManager = preferencesManager
        loadRecentSearches()
        
        viewModelScope.launch {
            preferencesManager.isAdminFlow.collect { 
                _isAdmin.value = it
                observeAllContent()
            }
        }

        // Reactively manage jobs based on active screen
        viewModelScope.launch {
            com.cinematixapp.app.utils.GlobalPriorityManager.activeScreen.collect { activeScreen ->
                if (activeScreen?.startsWith("search") == true) {
                    if (allContentJob?.isActive != true) {
                        observeAllContent()
                    }
                } else {
                    searchJob?.cancel()
                }
            }
        }
    }

    private fun observeAllContent() {
        allContentJob?.cancel()
        allContentJob = viewModelScope.launch(Dispatchers.IO) {
            try {
            repository.getAllContentForSearch(_isAdmin.value).collect { wrapper ->
                allContentCache = wrapper.data
                _isContentReady.value = true
                _contentFailed.value = false
                // Re-run search if query is not empty to update results live
                if (_searchQuery.value.isNotEmpty()) {
                    performSearch(_searchQuery.value)
                }
            }
            } catch (e: Exception) {
                // بلا جواب سابق لا شيء يُعرض: تُعلَن الحالة فشلاً ويُعطى مخرج
                if (!_isContentReady.value) _contentFailed.value = true
            }
        }
    }

    /** إعادة قراءة الكتالوج بعد فشلها. */
    fun retryContentRead() {
        _contentFailed.value = false
        observeAllContent()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        
        if (query.trim().length >= 1) { 
            if (query.trim().length >= 2) {
                _isSearching.value = true
                searchJob = viewModelScope.launch {
                    delay(300) 
                    performSearch(query)
                }
            }
        } else {
            _searchResults.value = emptyList()
            _isSearching.value = false
            _suggestions.value = emptyList()
        }
    }

    fun onTabSelect(tab: String) {
        _selectedTab.value = tab
    }

    fun addRecentSearch(query: String) {
        if (query.trim().isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            prefsManager?.saveRecentSearch(query)
            loadRecentSearches()
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsManager?.removeRecentSearch(query)
            loadRecentSearches()
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch(Dispatchers.IO) {
            prefsManager?.clearRecentSearches()
            loadRecentSearches()
        }
    }

    private fun loadRecentSearches() {
        viewModelScope.launch(Dispatchers.IO) {
            val history = prefsManager?.getRecentSearches() ?: emptyList()
            _recentSearches.value = history
        }
    }

    private suspend fun performSearch(query: String) {
        val results = withContext(Dispatchers.Default) {
            val normalizedQuery = SearchUtils.normalize(query)
            allContentCache.filter { content ->
                SearchUtils.normalize(content.title).contains(normalizedQuery) ||
                SearchUtils.normalize(content.originalTitle).contains(normalizedQuery) ||
                content.alternativeTitles.any { SearchUtils.normalize(it).contains(normalizedQuery) } ||
                content.categories.any { SearchUtils.normalize(it).contains(normalizedQuery) } ||
                content.genres.any { SearchUtils.normalize(it).contains(normalizedQuery) } ||
                content.cast.any { SearchUtils.normalize(it).contains(normalizedQuery) }
            }
        }
        
        val newSuggestions = withContext(Dispatchers.Default) {
            val normalizedQuery = SearchUtils.normalize(query)
            val titleSuggestions = allContentCache
                .filter { SearchUtils.normalize(it.title).contains(normalizedQuery) }
                .map { it.title }
            
            val castSuggestions = allContentCache
                .flatMap { it.cast }
                .filter { SearchUtils.normalize(it).contains(normalizedQuery) }
            
            (titleSuggestions + castSuggestions)
                .distinct()
                .take(10) // زيادة الحد الأقصى إلى 10
        }

        _searchResults.value = results
        _suggestions.value = newSuggestions
        _isSearching.value = false
    }
}
