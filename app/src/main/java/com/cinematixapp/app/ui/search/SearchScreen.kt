package com.cinematixapp.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import com.cinematixapp.app.ui.components.BundledImage
import com.cinematixapp.app.ui.components.StandardMediaCard
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CinematixRefreshable
import com.cinematixapp.app.ui.components.CatalogLoadFailedState
import com.cinematixapp.app.ui.components.CupIcons

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = viewModel(),
    onItemClick: (String, String) -> Unit,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    hideBottomBar: Boolean = false
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isContentReady by viewModel.isContentReady.collectAsState()
    val contentFailed by viewModel.contentFailed.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    var isSearchBarFocused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    // داخل لامبدا: النصوص تُقرأ هنا
    val voicePrompt = stringResource(R.string.search_voice_prompt)
    val voiceUnsupported = stringResource(R.string.search_voice_unsupported)

    // Voice Search Launcher
    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0)
            if (!spokenText.isNullOrEmpty()) {
                viewModel.onSearchQueryChange(spokenText)
            }
        }
    }

    // Function to launch voice search
    val launchVoiceSearch = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
        }
        try {
            voiceSearchLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(context, voiceUnsupported, Toast.LENGTH_SHORT).show()
        }
    }

    var showHeavyContent by remember { mutableStateOf(true) }

    // Initialize Search ViewModel
    LaunchedEffect(Unit) {
        val prefs = com.cinematixapp.app.PreferencesManager.getInstance(context)
        viewModel.init(prefs)
    }

    // Handle back button: if searching, clear search instead of exiting
    BackHandler(enabled = searchQuery.isNotEmpty() || isSearchBarFocused) {
        viewModel.onSearchQueryChange("")
        focusManager.clearFocus()
        isSearchBarFocused = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(CinematixBackground) // Solid background to prevent overlap glitches
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 1. شريط البحث (بالعرض الكامل)
            SearchHeaderExact(
                query = searchQuery,
                onQueryChange = { viewModel.onSearchQueryChange(it) },
                onFocusChanged = { isSearchBarFocused = it },
                showBackButton = hideBottomBar,
                onBackClick = onBack,
                onVoiceClick = launchVoiceSearch
            )

            if (showHeavyContent) {
                if (searchQuery.isEmpty() && !isSearchBarFocused) {
                    // 2. شبكة الاستكشاف (تظهر فقط إذا كان البحث فارغاً ولم يتم تفعيل شريط البحث)
                    DiscoverGrid(onCategoryClick = { view, category ->
                        if (view == "category") {
                            val encodedTitle = android.net.Uri.encode(category ?: "")
                            val encodedCategory = android.net.Uri.encode(category ?: "")
                            onNavigate("explore_more/$encodedTitle/all/$encodedCategory?kids=false&ramadan=false")
                        } else if (view == "programs") {
                            val encodedTitle = android.net.Uri.encode("برامج")
                            val encodedCategory = android.net.Uri.encode("برامج تلفزيونية")
                            onNavigate("view_all/$encodedTitle/program/$encodedCategory?kids=false&ramadan=false")
                        } else {
                            onNavigate(view)
                        }
                    })
                } else if (searchQuery.isEmpty() && isSearchBarFocused) {
                    // 2.5 Recent Searches (When focused but empty)
                    RecentSearchesList(
                        recentSearches = recentSearches,
                        onSearchClick = {
                            viewModel.onSearchQueryChange(it)
                        },
                        onDeleteClick = { viewModel.removeRecentSearch(it) },
                        onClearAllClick = { viewModel.clearRecentSearches() }
                    )
                } else {
                    // 3. محتوى البحث (اقتراحات + تبويبات + نتائج)
                    SearchContentExact(
                        isSearching = isSearching,
                        isContentReady = isContentReady,
                        contentFailed = contentFailed,
                        onRetryContent = { viewModel.retryContentRead() },
                        query = searchQuery,
                        results = searchResults,
                        selectedTab = selectedTab,
                        suggestions = suggestions,
                        onTabSelect = { viewModel.onTabSelect(it) },
                        onQueryChange = { viewModel.onSearchQueryChange(it) },
                        onRefreshWork = { viewModel.refreshCatalog() },
                        onItemClick = { content ->
                            viewModel.addRecentSearch(content.title)
                            onItemClick(content.safeId, content.type)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun RecentSearchesList(
    recentSearches: List<String>,
    onSearchClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
    onClearAllClick: () -> Unit
) {
    if (recentSearches.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.search_start_hint),
                color = Color.Gray,
                fontSize = 14.sp
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.search_history),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.search_clear_all),
                    color = CinematixCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable { onClearAllClick() }
                )
            }
        }

        items(recentSearches) { query ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSearchClick(query) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = CupIcons.History,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = query,
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onDeleteClick(query) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = CupIcons.Close,
                        contentDescription = "Delete",
                        tint = Color.Gray,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SearchHeaderExact(
    query: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    onVoiceClick: () -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }

    // حل مشكلة المؤشر: إدارة حالة النص والمؤشر معاً بـ TextFieldValue
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
    }

    // لما تختار كلمة من الاقتراحات أو تمسح البحث، ده هيخلي المؤشر يروح لآخر الكلمة فوراً
    LaunchedEffect(query) {
        if (query != textFieldValue.text) {
            textFieldValue = textFieldValue.copy(
                text = query,
                selection = TextRange(query.length)
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBackButton) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(40.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Color.Black.copy(0.4f))
            ) {
                Icon(
                    imageVector = CupIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        BasicTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                // تحديث المؤشر فوراً بدون استدعاء السيرفر لو بتنقل المؤشر بس
                textFieldValue = newValue
                if (newValue.text != query) {
                    onQueryChange(newValue.text)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { onFocusChanged(it.isFocused) },
            textStyle = LocalTextStyle.current.copy(
                fontFamily = CairoFontFamily,
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Start
            ),
            cursorBrush = SolidColor(Color.White),
            singleLine = true,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1E2432), RoundedCornerShape(28.dp))
                        // 🔴 تم إزالة الـ clickable من هنا لأنه كان بيسرق اللمس ويمنع تحريك المؤشر بحرية
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (textFieldValue.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_field_hint),
                                    color = Color.Gray,
                                    fontSize = 15.sp
                                )
                            }
                            innerTextField()
                        }

                        if (textFieldValue.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    textFieldValue = TextFieldValue("")
                                    onQueryChange("")
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = CupIcons.Close,
                                    contentDescription = "Clear",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        IconButton(
                            onClick = onVoiceClick,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = CupIcons.Mic,
                                contentDescription = "Voice Search",
                                tint = Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Icon(
                            imageVector = CupIcons.Search,
                            contentDescription = "Search",
                            tint = Color.Gray,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        )
    }
}

@Composable
fun SearchContentExact(
    isSearching: Boolean,
    isContentReady: Boolean = true,
    contentFailed: Boolean = false,
    onRetryContent: () -> Unit = {},
    query: String,
    results: List<com.cinematixapp.app.data.Content>,
    selectedTab: String,
    suggestions: List<String>,
    onTabSelect: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onItemClick: (com.cinematixapp.app.data.Content) -> Unit,
    onRefreshWork: suspend () -> Unit = {}
) {
    // حالتا تمرير: القائمة في تبويب «الكل»، والشبكة في بقية التبويبات
    val resultsColumnState = androidx.compose.foundation.lazy.rememberLazyListState()
    val resultsGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    Column(modifier = Modifier.fillMaxSize()) {

        // 1. الاقتراحات
        if (suggestions.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(
                    items = suggestions,
                    key = { it }
                ) { suggestion ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { onQueryChange(suggestion) }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = suggestion,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. التبويبات (تظهر فقط إذا كان هناك نتائج فعلية تصنفها)
        val tabs = remember(results) {
            val baseTabs = mutableListOf("الكل")
            if (results.any { it.type == "series" }) baseTabs.add("مسلسلات")
            if (results.any { it.type == "movie" }) baseTabs.add("أفلام")
            if (results.any { it.type == "program" }) baseTabs.add("برامج")
            if (results.any {
                    it.type == "kids" ||
                            it.title.contains("أنيميشن") || it.title.contains("أنميشن") ||
                            it.categories.any { cat -> cat.contains("أنيميشن") || cat.contains("أنميشن") }
                }) baseTabs.add("أطفال")
            baseTabs
        }

        // إخفاء شريط التبويبات بالكامل إذا لم يكن هناك سوى تبويب "الكل"
        // أو إذا كانت النتائج فارغة تماماً أثناء البحث
        if (tabs.size > 1 && results.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs) { tab ->
                    val isSelected = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) Color.White else Color(0xFF1E2432))
                            .clickable { onTabSelect(tab) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = searchTabText(tab),
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 3. النتائج أو التحميل
        // الكتالوج لم يصل بعد: هذا تحميل لا «لا نتائج»
        if (contentFailed && !isContentReady && results.isEmpty()) {
            // الكتالوج فشل: الحالة تنتهي بمخرج، ولا يبقى المؤشر يدور للأبد
            CatalogLoadFailedState(
                onRetry = onRetryContent,
                title = stringResource(R.string.catalog_failed_title),
                subtitle = stringResource(R.string.no_internet_body)
            )
        } else if (isSearching || (!isContentReady && query.isNotEmpty() && results.isEmpty())) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinematixCyan)
            }
        } else if (results.isEmpty() && query.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.search_no_results, query), color = Color.White, textAlign = TextAlign.Center)
            }
        } else if (results.isNotEmpty()) {
            val filteredResults = when (selectedTab) {
                "مسلسلات" -> results.filter { it.type == "series" }
                "أفلام" -> results.filter { it.type == "movie" }
                "برامج" -> results.filter { it.type == "program" }
                "أطفال" -> results.filter {
                    it.type == "kids" ||
                            it.title.contains("أنيميشن") || it.title.contains("أنميشن") ||
                            it.categories.any { cat -> cat.contains("أنيميشن") || cat.contains("أنميشن") }
                }
                else -> results
            }

            CinematixRefreshable(
                atTop = {
                    if (selectedTab == "الكل") {
                        resultsColumnState.firstVisibleItemIndex == 0 &&
                            resultsColumnState.firstVisibleItemScrollOffset == 0
                    } else {
                        resultsGridState.firstVisibleItemIndex == 0 &&
                            resultsGridState.firstVisibleItemScrollOffset == 0
                    }
                },
                onRefreshWork = onRefreshWork
            ) {
            if (selectedTab == "الكل") {
                CategorizedResultsExact(
                    results = filteredResults,
                    onItemClick = onItemClick,
                    listState = resultsColumnState
                )
            } else {
                LazyVerticalGrid(
                    state = resultsGridState,
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = filteredResults,
                        key = { it.safeId }
                    ) { item ->
                        StandardMediaCard(
                            content = item,
                            showEpisodeBadge = false,
                            onClick = { _, _ -> onItemClick(item) }
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
fun CategorizedResultsExact(
    results: List<com.cinematixapp.app.data.Content>,
    onItemClick: (com.cinematixapp.app.data.Content) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState =
        androidx.compose.foundation.lazy.rememberLazyListState()
) {
    // التأكد من فلترة الأقسام عشان لو مفيش نتائج متظهرش كعناوين فارغة
    val series = results.filter { it.type == "series" }
    val movies = results.filter { it.type == "movie" }
    val programs = results.filter { it.type == "program" }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        if (series.isNotEmpty()) {
            item(key = "series_header") { ResultSectionHeaderExact(stringResource(R.string.mylist_plural_series)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = series,
                        key = { it.safeId }
                    ) { item ->
                        Box(modifier = Modifier.width(115.dp)) {
                            StandardMediaCard(
                                content = item,
                                showEpisodeBadge = false,
                                onClick = { _, _ -> onItemClick(item) }
                            )
                        }
                    }
                }
            }
        }

        if (programs.isNotEmpty()) {
            item(key = "programs_header") { ResultSectionHeaderExact(stringResource(R.string.mylist_plural_programs)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = programs,
                        key = { it.safeId }
                    ) { item ->
                        Box(modifier = Modifier.width(115.dp)) {
                            StandardMediaCard(
                                content = item,
                                showEpisodeBadge = false,
                                onClick = { _, _ -> onItemClick(item) }
                            )
                        }
                    }
                }
            }
        }

        if (movies.isNotEmpty()) {
            item(key = "movies_header") { ResultSectionHeaderExact(stringResource(R.string.mylist_plural_movies)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = movies,
                        key = { it.safeId }
                    ) { item ->
                        Box(modifier = Modifier.width(115.dp)) {
                            StandardMediaCard(
                                content = item,
                                showEpisodeBadge = false,
                                onClick = { _, _ -> onItemClick(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResultSectionHeaderExact(title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = CupIcons.KeyboardArrowLeft,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun DiscoverGrid(onCategoryClick: (String, String?) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(
            span = { GridItemSpan(maxLineSpan) },
            key = "discover_more_header"
        ) {
            Text(
                text = stringResource(R.string.search_discover_more),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        items(
            items = DISCOVER_CATEGORIES,
            key = { it.name }
        ) { category ->
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (category.view != null) {
                            onCategoryClick(category.view, null)
                        } else {
                            val cleanName = category.name.trim()
                            onCategoryClick("category", cleanName)
                        }
                    }
            ) {
                BundledImage(
                    value = category.imageUrl,
                    contentDescription = category.labelRes?.let { stringResource(it) } ?: category.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}

/**
 * اسم التبويب المعروض. التبويب نفسه يبقى النص العربي الذي تقارنه الشاشة،
 * فالعرض وحده يتبع اللغة.
 */
@Composable
private fun searchTabText(tab: String): String = when (tab) {
    "الكل" -> stringResource(R.string.search_tab_all)
    "مسلسلات" -> stringResource(R.string.mylist_plural_series)
    "أفلام" -> stringResource(R.string.mylist_plural_movies)
    "برامج" -> stringResource(R.string.mylist_plural_programs)
    "أطفال" -> stringResource(R.string.search_tab_kids)
    else -> tab
}
