package com.cinematixapp.app.ui.movies

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.R
import com.cinematixapp.app.*
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.ui.theme.*
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.components.*
import com.cinematixapp.app.ui.components.SharedHeroCarousel
import com.cinematixapp.app.ui.details.components.MoreInfoBottomSheet
import kotlinx.coroutines.launch

@Composable
fun MoviesScreen(
    viewModel: HomeViewModel = viewModel(), // Using HomeViewModel for consistency and lazy loading support
    onItemClick: (String, String) -> Unit,
    onPlayClick: (String, String) -> Unit,
    onDetailsClick: (String, String) -> Unit,
    onViewAllClick: (String, String?, String?, Boolean, Boolean, Boolean, List<com.cinematixapp.app.data.Content>, String?, String?, List<String>) -> Unit,
    onNavigate: (String) -> Unit,
    onMenuClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.setPreferencesManager(com.cinematixapp.app.PreferencesManager.getInstance(context))
    }
    
    DisposableEffect(Unit) {
        viewModel.prioritizePage("movies")
        onDispose { }
    }

    val heroState by viewModel.heroState.collectAsState()
    val top10Items by viewModel.top10State.collectAsState()
    val dynamicSections by viewModel.dynamicSections.collectAsState()
    val isDynamicLoading by viewModel.isDynamicLoading.collectAsState()
    val isPageRefreshing by viewModel.isPageRefreshing.collectAsState()
    val catalogFailed by viewModel.catalogFailed.collectAsState()
    val catalogEmpty by viewModel.catalogEmpty.collectAsState()

    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var selectedContentForSheet by remember { mutableStateOf<com.cinematixapp.app.data.Content?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(CinematixBackground)
    ) {
        val listState = rememberLazyListState()
        
        // فشل بلا نسخة على الجهاز: لا هيكل عظمي بلا نهاية، بل رسالة وزر
        val nothingToShow = (catalogFailed || catalogEmpty) && dynamicSections.isEmpty()
        
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
                CinematixRefreshable(
                    atTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 },
                    // الشاشة تستخدم HomeViewModel نفسه: تحديثه يعرف صفحته
                    onRefreshWork = { viewModel.refreshContentAndWait() },
                    // سحب بلا جواب يبدو عطلاً: نفس رسالة الرئيسية
                    showResultToast = true
                ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                    // فشل بلا نسخة: الرسالة أولاً، والهيكل لا يُعرض
                    if (nothingToShow) {
                        item(key = "load_failed") {
                            CatalogLoadFailedState(
                                    onRetry = { viewModel.retryCatalog() },
                                    title = stringResource(
                                        if (catalogEmpty) R.string.home_empty_title else R.string.home_load_failed_title
                                    ),
                                    subtitle = stringResource(
                                        if (catalogEmpty) R.string.home_empty_body else R.string.home_load_failed_body
                                    )
                            )
                        }
                    }
                    // 1. Hero Section
                    item(key = "hero_section_movies") {
                        SharedHeroCarousel(
                            // سحب: شكل البداية الباردة — هيكل عظمي كامل ثم الصفحة
                            heroState = if (isPageRefreshing) UiState.Loading else heroState,
                            showShimmer = !nothingToShow,
                            onDetailsClick = onDetailsClick,
                            onMoreInfoClick = { content ->
                                selectedContentForSheet = content
                                showMoreInfoSheet = true
                            },
                            onToggleMyList = { viewModel.toggleMyList(it) },
                            isInMyList = { viewModel.isInMyList(it) },
                            hasProgress = { viewModel.hasProgress(it) },
                            onPlayTrailer = { url -> onPlayClick(url, "trailer") }
                        )
                    }

                    // 2. Dynamic Sections
                    standardDynamicSections(
                        dynamicSections = if (isPageRefreshing) emptyList() else dynamicSections,
                        isDynamicLoading = (isPageRefreshing && !nothingToShow) ||
                            (isDynamicLoading && !nothingToShow),
                        onItemClick = onItemClick,
                        onViewAllClick = onViewAllClick,
                        defaultType = "movie",
                        onSectionInjected = { section, _ ->
                            // Inject Top 10 after "Recent Movies" or first section
                            if (section.id == "recent_movies" || (dynamicSections.indexOf(section) == 0 && !dynamicSections.any { it.id == "recent_movies" })) {
                                if (top10Items.isNotEmpty()) {
                                    Top10CarouselSection(items = top10Items, onItemClick = onItemClick, pageKey = "movies")
                                }
                            }
                        }
                    )
                }
                }

                // Floating Header
                CinematixHeader(
                    onMenuClick = onMenuClick,
                    onSearchClick = { onNavigate("search") },
                    scrollState = listState
                )
            }
        }

        val sheetContent = selectedContentForSheet
        if (showMoreInfoSheet && sheetContent != null) {
            MoreInfoBottomSheet(
                content = sheetContent,
                isInMyList = viewModel.isInMyList(sheetContent.safeId),
                onDismiss = { showMoreInfoSheet = false },
                onDetailsClick = {
                    showMoreInfoSheet = false
                    onDetailsClick(sheetContent.safeId, sheetContent.type)
                },
                onTrailerClick = { trailerUrl ->
                    showMoreInfoSheet = false
                    onPlayClick(sheetContent.safeId, "trailer")
                },
                onMyListClick = {
                    viewModel.toggleMyList(sheetContent)
                }
            )
    }
}
