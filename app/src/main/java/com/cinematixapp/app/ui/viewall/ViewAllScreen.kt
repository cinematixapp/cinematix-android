package com.cinematixapp.app.ui.viewall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.ui.components.StandardMediaCard
import com.cinematixapp.app.ui.components.ShimmerMovieCard
import com.cinematixapp.app.ui.components.shimmerBrush
import com.cinematixapp.app.ui.components.shimmerBackground
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewAllScreen(
    title: String,
    type: String?,
    category: String?,
    kidsMode: Boolean = false,
    ramadanMode: Boolean = false,
    showEpisodeBadge: Boolean = false,
    sourceType: String? = "latest",
    initialContent: List<com.cinematixapp.app.data.Content> = emptyList(),
    contentType: String? = "automatic",
    selectedContentIds: List<String>? = null,
    selectedContentIdsCsv: String? = null,
    onBackClick: () -> Unit,
    onItemClick: (String, String) -> Unit
) {
    // التعديل هنا: تنظيف جميع المعاملات المستقبلة من علامة + والمسافات الزائدة
    val cleanTitle = remember(title) { title.replace("+", " ").trim() }
    val cleanType = remember(type) { type?.replace("+", " ")?.trim() }
    val cleanCategory = remember(category) { category?.replace("+", " ")?.trim() }
    val cleanContentType = remember(contentType) { contentType?.replace("+", " ")?.trim() }
    val parsedSelectedIds = remember(selectedContentIdsCsv, selectedContentIds) {
        if (!selectedContentIdsCsv.isNullOrBlank() && selectedContentIdsCsv != "none") {
            selectedContentIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        } else selectedContentIds
    }
    val context = androidx.compose.ui.platform.LocalContext.current

    val viewModel: ViewAllViewModel = viewModel(
        factory = ViewAllViewModelFactory(
            context = context,
            title = cleanTitle,
            type = cleanType,
            category = cleanCategory,
            kidsMode = kidsMode,
            ramadanMode = ramadanMode,
            sourceType = sourceType,
            initialContent = initialContent,
            contentType = cleanContentType,
            selectedContentIds = parsedSelectedIds
        )
    )

    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val pagedContent by viewModel.pagedContent.collectAsState()
    val isLastPage by viewModel.isLastPage.collectAsState()
    val isLoadingNextPage by viewModel.isLoadingNextPage.collectAsState()

    val gridState = rememberLazyGridState()

    // Load more when reaching end
    LaunchedEffect(gridState, pagedContent.size) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastVisibleIndex ->
                // Trigger loading sooner to avoid gaps
                if (lastVisibleIndex != null && lastVisibleIndex >= pagedContent.size - 6) {
                    viewModel.loadNextPage()
                }
            }
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            modifier = Modifier.statusBarsPadding(),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = cleanTitle,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.1f))
                        ) {
                            Icon(
                                CupIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = CinematixBackground
                    )
                )
            },
            containerColor = CinematixBackground
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Premium Search Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CinematixBackground)
                        .padding(bottom = 8.dp)
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChange(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .height(56.dp),
                        placeholder = { Text(stringResource(R.string.search_in_hint, cleanTitle), color = Color.Gray, fontSize = 14.sp) },
                        leadingIcon = { Icon(CupIcons.Search, contentDescription = null, tint = CinematixCyan) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(CupIcons.Close, contentDescription = "Clear", tint = Color.Gray)
                                }
                            }
                        },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.1f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = CinematixCyan,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when (val state = uiState) {
                        is UiState.Loading -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize(),
                                userScrollEnabled = false
                            ) {
                                items(9) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.05f))
                                            .shimmerBackground()
                                    )
                                }
                            }
                        }
                        is UiState.Success -> {
                            if (pagedContent.isEmpty()) {
                                Text(
                                    text = if (searchQuery.isEmpty()) stringResource(R.string.empty_no_content) else stringResource(R.string.empty_no_results),
                                    color = Color.Gray,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            } else {
                                LazyVerticalGrid(
                                    state = gridState,
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(
                                        items = pagedContent,
                                        key = { _, content -> content.safeId }
                                    ) { _, content ->
                                        StandardMediaCard(
                                            content = content,
                                            showEpisodeBadge = showEpisodeBadge,
                                            contentScale = ContentScale.Crop,
                                            onClick = onItemClick
                                        )
                                    }

                                    // مؤشر أسفل الشبكة: ١٢ كارتاً كانت تُعرض دائماً ما
                                    // دامت هناك صفحة تالية، ولكل واحد وميضه الخاص —
                                    // عمل في كل إطار أثناء التمرير. الآن فقط أثناء
                                    // تحميل فعلي، وستة تكفي لملء صفّين
                                    if (isLoadingNextPage) {
                                        items(6) {
                                            ShimmerMovieCard()
                                        }
                                    }
                                }
                            }
                        }
                        is UiState.Empty -> {
                            Text(
                                text = if (searchQuery.isEmpty()) stringResource(R.string.empty_no_content) else stringResource(R.string.empty_no_results),
                                color = Color.Gray,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        is UiState.Error -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = state.message.ifBlank {
                                        state.messageRes?.let { stringResource(it) } ?: ""
                                    },
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.loadContent() },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinematixGradientGreen)
                                ) {
                                    Text(stringResource(R.string.common_retry), color = Color.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}