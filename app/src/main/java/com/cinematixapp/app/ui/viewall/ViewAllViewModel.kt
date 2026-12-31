package com.cinematixapp.app.ui.viewall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.UiState
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class ViewAllViewModel(
    private val title: String,
    private val type: String?,
    private val category: String?,
    private val kidsMode: Boolean,
    private val ramadanMode: Boolean,
    private val sourceType: String? = "latest",
    initialContent: List<Content> = emptyList(),
    private val preferencesManager: com.cinematixapp.app.PreferencesManager? = null,
    private val contentType: String? = "automatic",
    private val selectedContentIds: List<String>? = null
) : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private val baseInitialContent: List<Content> = initialContent

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pagedContent = MutableStateFlow<List<Content>>(emptyList())
    val pagedContent: StateFlow<List<Content>> = _pagedContent.asStateFlow()

    private val _isLastPage = MutableStateFlow<Boolean>(false)
    val isLastPage: StateFlow<Boolean> = _isLastPage.asStateFlow()

    private val _isLoadingNextPage = MutableStateFlow<Boolean>(false)
    val isLoadingNextPage: StateFlow<Boolean> = _isLoadingNextPage.asStateFlow()

    private var isNextPageLoading = false
    private var pageSize = 21 // Multiples of 3 for the grid
    private var currentLimit = 21
    private var contentJob: kotlinx.coroutines.Job? = null

    // فراغ الكتالوج نفسه، لا فراغ نتيجة الترشيح: به تصير UiState.Empty حالة
    // يمكن الوصول إليها بدل أن تبقى فرعاً ميتاً
    @Volatile
    private var catalogIsEmpty = false

    init {
        if (baseInitialContent.isNotEmpty()) {
            _pagedContent.value = baseInitialContent
            _uiState.value = UiState.Success(baseInitialContent)
            _isLastPage.value = false
            currentLimit = baseInitialContent.size.coerceAtLeast(pageSize)
        }

        viewModelScope.launch {
            preferencesManager?.isAdminFlow?.collect { 
                _isAdmin.value = it
                observeContent()
            }
        }
        
        viewModelScope.launch {
            repository.catalogEmptyFlow().collect { catalogIsEmpty = it }
        }

        observeContent()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        currentLimit = pageSize // Reset limit on search
        observeContent()
    }

    fun loadContent() {
        observeContent()
    }

    private fun observeContent() {
        contentJob?.cancel()
        contentJob = viewModelScope.launch {
            val query = _searchQuery.value.trim()

            if (_pagedContent.value.isEmpty()) {
                _uiState.value = UiState.Loading
            }
            
            try {
            repository.getFilteredContentFlow(
                type = type,
                category = category,
                searchQuery = query,
                kidsMode = kidsMode,
                ramadanMode = ramadanMode,
                isAdmin = _isAdmin.value,
                sourceType = sourceType,
                contentType = contentType,
                selectedContentIds = selectedContentIds
            ).collect { filteredList ->
                val pagedList = filteredList.take(currentLimit)
                
                _isLastPage.value = pagedList.size >= filteredList.size
                _pagedContent.value = pagedList
                _uiState.value = if (pagedList.isEmpty() && catalogIsEmpty) {
                    UiState.Empty
                } else {
                    UiState.Success(pagedList)
                }
                _isLoadingNextPage.value = false
                isNextPageLoading = false
            }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // فشل صريح بدل هيكل لا ينتهي: الحالة كانت تبقى Loading للأبد
                _uiState.value = UiState.Error(
                    e.message.orEmpty(),
                    com.cinematixapp.app.R.string.home_load_failed_title
                )
            }
        }
    }

    fun loadNextPage() {
        if (_isLastPage.value || isNextPageLoading) return

        isNextPageLoading = true
        _isLoadingNextPage.value = true
        currentLimit += pageSize
        observeContent()
    }
}

class ViewAllViewModelFactory(
    private val context: android.content.Context,
    private val title: String,
    private val type: String?,
    private val category: String?,
    private val kidsMode: Boolean,
    private val ramadanMode: Boolean,
    private val sourceType: String? = "latest",
    private val initialContent: List<Content> = emptyList(),
    private val contentType: String? = "automatic",
    private val selectedContentIds: List<String>? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ViewAllViewModel::class.java)) {
            val prefs = com.cinematixapp.app.PreferencesManager.getInstance(context)
            @Suppress("UNCHECKED_CAST")
            return ViewAllViewModel(
                title = title,
                type = type,
                category = category,
                kidsMode = kidsMode,
                ramadanMode = ramadanMode,
                sourceType = sourceType,
                initialContent = initialContent,
                preferencesManager = prefs,
                contentType = contentType,
                selectedContentIds = selectedContentIds
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
