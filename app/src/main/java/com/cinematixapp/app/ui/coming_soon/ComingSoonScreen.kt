package com.cinematixapp.app.ui.coming_soon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.*
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.ui.theme.*
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.components.*
import com.cinematixapp.app.ui.components.SharedHeroCarousel
import com.cinematixapp.app.ui.details.components.MoreInfoBottomSheet
import kotlinx.coroutines.launch

@Composable
fun ComingSoonScreen(
    viewModel: HomeViewModel = viewModel(),
    onPlayClick: (String, String) -> Unit = { _, _ -> },
    onDetailsClick: (String, String) -> Unit = { _, _ -> },
    onItemClick: (String, String) -> Unit = { _, _ -> },
    onViewAllClick: (String, String?, String?, Boolean, Boolean, Boolean, List<com.cinematixapp.app.data.Content>, String?, String?, List<String>) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onNavigate: (String) -> Unit,
    onMenuClick: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.setPreferencesManager(com.cinematixapp.app.PreferencesManager.getInstance(context))
    }
    
    DisposableEffect(Unit) {
        viewModel.prioritizePage("soon")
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
        val nothingToShow = (catalogFailed || catalogEmpty) && dynamicSections.none { it.items.isNotEmpty() }
        
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // سحب للتحديث على صفحته هو: نفس ما تفعله الأفلام والمسلسلات،
            // بمفتاح الصفحة نفسه لا بمفتاح الرئيسية
            CinematixRefreshable(
                atTop = { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 },
                onRefreshWork = { viewModel.refreshContentAndWait() },
                showResultToast = true
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // فشل بلا نسخة: الرسالة أولاً، والهيكل لا يُعرض
                if (nothingToShow) {
                    item(key = "load_failed") {
                        CatalogLoadFailedState(
                                onRetry = { viewModel.retryCatalog() },
                                title = if (catalogEmpty) stringResource(R.string.coming_soon_empty_title) else stringResource(R.string.catalog_failed_title),
                                subtitle = if (catalogEmpty) {
                                    stringResource(R.string.coming_soon_empty_body)
                                } else {
                                    stringResource(R.string.catalog_failed_subtitle)
                                }
                        )
                    }
                }
                // 1. Hero Section
                item {
                    SharedHeroCarousel(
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
                    onSectionInjected = { section, _ ->
                        // Inject Top 10 after first section
                        if (dynamicSections.indexOf(section) == 0) {
                            if (top10Items.isNotEmpty()) {
                                Top10CarouselSection(items = top10Items, onItemClick = onItemClick)
                            }
                        }
                    }
                )

                // Global Error handling
                item {
                    if (heroState is UiState.Error) {
                        val state = heroState as UiState.Error
                        ErrorState(
                            message = state.message.ifBlank {
                                state.messageRes?.let { stringResource(it) } ?: ""
                            }
                        ) {
                            viewModel.refreshContent()
                        }
                    }
                }
            }
            }

            // Floating Header
            CinematixHeader(
                showBackButton = true,
                onBackClick = { onNavigate("back") },
                onSearchClick = { onNavigate("search") },
                scrollState = listState
            )
        }
    }

    val sheetContent = selectedContentForSheet
    if (showMoreInfoSheet && sheetContent != null) {
        MoreInfoBottomSheet(
            content = sheetContent,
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

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        androidx.compose.material3.Text(text = stringResource(R.string.error_generic_title), color = Color.White, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.material3.Text(text = message, color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan)
        ) {
            androidx.compose.material3.Text(text = stringResource(R.string.common_retry), color = Color.Black)
        }
    }
}
