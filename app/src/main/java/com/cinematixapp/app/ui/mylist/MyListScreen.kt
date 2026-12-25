package com.cinematixapp.app.ui.mylist

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.cinematixapp.app.data.WatchlistSync

// أنماط العرض المتاحة في القائمة
enum class ViewMode { GRID_3, GRID_2, LIST }

// خيارات الترتيب
enum class SortOption(val label: String) {
    RECENT("الأحدث إضافتاً"),
    RATING("الأعلى تقييماً"),
    TITLE("الترتيب الأبجدي")
}

/**
 * ViewModel لإدارة القائمة، الفلترة، البحث، وأنماط العرض.
 */
class MyListViewModel(private val prefs: PreferencesManager) : ViewModel() {
    private val repository: com.cinematixapp.app.data.ContentDataSource =
        com.cinematixapp.app.data.DataSource.get()

    private val _myList = MutableStateFlow<List<Content>>(emptyList())
    val myList: StateFlow<List<Content>> = _myList.asStateFlow()

    private val _selectedFilter = MutableStateFlow("all")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.RECENT)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _viewMode = MutableStateFlow(ViewMode.GRID_3)
    val viewMode: StateFlow<ViewMode> = _viewMode.asStateFlow()

    init {
        // المحلي يكتب دائماً. كان مقيّداً بـ«قبل وصول أول لقطة من الحساب»، وبعد
        // أول لقطة (يُعيد Firestore تشغيلها من الكاش بلا شبكة) كان كل إضافة أو
        // حذف بلا شبكة يبقى غير مرئي في الشاشة حتى تعود الشبكة. ثمن الفك: قد
        // تفوز نسخة محلية قديمة للحظات عند الإقلاع، وهو أرحم من فعل يبدو مُهمَلاً
        viewModelScope.launch {
            prefs.myListFlow.collect { local ->
                _myList.value = local
            }
        }
        // والحساب يكتب فقط حين يصل غير فارغ: لقطة فارغة لا تُفرغ الشاشة
        val profileId = prefs.activeProfileId()
        if (profileId.isNotEmpty()) {
            WatchlistSync.authUid()?.let { uid ->
                viewModelScope.launch {
                    repository.getWatchlistFlow(uid, profileId).collect { remote ->
                        if (remote.isNotEmpty()) _myList.value = remote
                    }
                }
            }
        }
    }

    fun removeFromList(contentId: String) {
        // يتم في الخلفية، والواجهة ستتحدث تلقائياً بفضل الـ Flow
        viewModelScope.launch(Dispatchers.IO) {
            prefs.removeFromMyList(contentId)
            val profileId = prefs.activeProfileId()
            WatchlistSync.authUid()?.let { uid ->
                if (profileId.isNotEmpty()) repository.removeFromWatchlist(uid, profileId, contentId)
            }
        }
    }

    fun setFilter(filter: String) { _selectedFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setSortOption(option: SortOption) { _sortOption.value = option }
    fun setViewMode(mode: ViewMode) { _viewMode.value = mode }
}

@Composable
fun MyListScreen(
    onBack: () -> Unit,
    onItemClick: (String, String) -> Unit,
    onExploreClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val viewModel: MyListViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MyListViewModel(prefs) as T
            }
        }
    )

    val myList by viewModel.myList.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()

    var isSearchActive by remember { mutableStateOf(false) }

    // معالجة الفلترة، البحث، والترتيب لحظياً
    val processedList = remember(myList, selectedFilter, searchQuery, sortOption) {
        var list = myList

        if (selectedFilter != "all") {
            list = list.filter { it.type == selectedFilter }
        }

        if (searchQuery.isNotBlank()) {
            list = list.filter {
                it.title.contains(searchQuery.trim(), ignoreCase = true)
            }
        }

        when (sortOption) {
            SortOption.RECENT -> list
            SortOption.RATING -> list.sortedByDescending {
                it.rating?.toString()?.toDoubleOrNull() ?: 0.0
            }
            SortOption.TITLE -> list.sortedBy { it.title }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
                .clickable(enabled = isSearchActive) { focusManager.clearFocus() }
        ) {
            // الخلفية السينمائية الفاخرة تغطي الشاشة بالكامل بما فيها خلف شريط الحالة
            Box(modifier = Modifier.fillMaxSize().background(PremiumBackgroundGradient))

            Column(modifier = Modifier.fillMaxSize()) {

                // =========================================================================
                // الهيدر المطور: مع إضافة statusBarsPadding() ومسافات علوية آمنة ومريحة
                // =========================================================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 16.dp, start = 18.dp, end = 18.dp, bottom = 10.dp)
                ) {
                    // الصف الأول: أزرار التحكم والتنقل
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // الجزء الأيمن: زر الرجوع + عنوان الصفحة الحر في سطر واحد
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isSearchActive) {
                                        isSearchActive = false
                                        viewModel.setSearchQuery("")
                                    } else {
                                        onBack()
                                    }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "عودة",
                                    tint = Color.White
                                )
                            }

                            if (!isSearchActive) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "قائمتي",
                                        color = Color.White,
                                        fontSize = 22.sp, // تم تعديل المقاس ليتناسب بدون أي نزول لسطر ثاني
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (myList.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .background(Color.White.copy(0.12f), RoundedCornerShape(8.dp))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "${myList.size}",
                                                color = Color.White.copy(0.9f),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // شريط البحث المدمج عند التفعيل
                        if (isSearchActive) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = {
                                    Text("ابحث في قائمتك...", color = Color.White.copy(0.4f), fontSize = 13.sp)
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.White.copy(0.5f),
                                    unfocusedBorderColor = Color.White.copy(0.15f),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    cursorColor = Color.White
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            )
                        }

                        // الجزء الأيسر: أزرار الإجراءات (بحث + ترتيب + تغيير نمط العرض)
                        if (myList.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // زر البحث
                                IconButton(
                                    onClick = {
                                        isSearchActive = !isSearchActive
                                        if (!isSearchActive) viewModel.setSearchQuery("")
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(if (isSearchActive) Color.White else Color.White.copy(0.08f), CircleShape)
                                ) {
                                    Icon(
                                        if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                                        contentDescription = "بحث",
                                        tint = if (isSearchActive) Color.Black else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                if (!isSearchActive) {
                                    // زر تبديل نمط العرض السريع
                                    ViewModeIconButton(
                                        currentMode = viewMode,
                                        onModeChanged = { viewModel.setViewMode(it) }
                                    )
                                }
                            }
                        }
                    }

                    // الصف الثاني: كبسولات الفلترة العائمة (Pills)
                    if (myList.isNotEmpty() && !isSearchActive) {
                        Spacer(modifier = Modifier.height(18.dp))
                        FilterPillsRow(
                            selectedFilter = selectedFilter,
                            onFilterSelected = { viewModel.setFilter(it) },
                            allCount = myList.size,
                            moviesCount = myList.count { it.type == "movie" },
                            seriesCount = myList.count { it.type == "series" },
                            programsCount = myList.count { it.type == "program" },
                            playsCount = myList.count { it.type == "play" },
                            concertsCount = myList.count { it.type == "concert" }
                        )
                    }
                }

                // =========================================================================
                // منطقة المحتوى الأساسي (تدفق انسيابي رائع)
                // =========================================================================
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    AnimatedContent(
                        targetState = Pair(myList.isEmpty(), processedList.isEmpty()),
                        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(250)) },
                        label = "ListStateAnimation"
                    ) { (isListEmpty, isFilterEmpty) ->
                        when {
                            isListEmpty -> EmptyListState(onExploreClick ?: onBack)
                            isFilterEmpty -> EmptyFilterState(selectedFilter, searchQuery)
                            else -> {
                                when (viewMode) {
                                    ViewMode.GRID_3 -> MyListGrid3(
                                        items = processedList,
                                        onItemClick = onItemClick,
                                        onRemoveClick = { viewModel.removeFromList(it) }
                                    )
                                    ViewMode.GRID_2 -> MyListGrid2(
                                        items = processedList,
                                        onItemClick = onItemClick,
                                        onRemoveClick = { viewModel.removeFromList(it) }
                                    )
                                    ViewMode.LIST -> MyListListView(
                                        items = processedList,
                                        onItemClick = onItemClick,
                                        onRemoveClick = { viewModel.removeFromList(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * زر دائري لتبديل أنماط العرض بسلاسة بالضغط المتكرر.
 */
@Composable
fun ViewModeIconButton(currentMode: ViewMode, onModeChanged: (ViewMode) -> Unit) {
    val nextMode = when (currentMode) {
        ViewMode.GRID_3 -> ViewMode.GRID_2
        ViewMode.GRID_2 -> ViewMode.LIST
        ViewMode.LIST -> ViewMode.GRID_3
    }
    val icon = when (currentMode) {
        ViewMode.GRID_3 -> Icons.Default.Apps
        ViewMode.GRID_2 -> Icons.Default.Dashboard
        ViewMode.LIST -> Icons.AutoMirrored.Filled.List
    }

    IconButton(
        onClick = { onModeChanged(nextMode) },
        modifier = Modifier
            .size(40.dp)
            .background(Color.White.copy(0.08f), CircleShape)
    ) {
        Icon(
            icon,
            contentDescription = "نمط العرض",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * كبسولات الفلترة العائمة (Floating Pills) الأنيقة.
 */
@Composable
fun FilterPillsRow(
    selectedFilter: String,
    onFilterSelected: (String) -> Unit,
    allCount: Int,
    moviesCount: Int,
    seriesCount: Int,
    programsCount: Int,
    playsCount: Int,
    concertsCount: Int
) {
    androidx.compose.foundation.lazy.LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        item { FilterPill("الكل ($allCount)", selectedFilter == "all") { onFilterSelected("all") } }
        item { FilterPill("أفلام ($moviesCount)", selectedFilter == "movie") { onFilterSelected("movie") } }
        item { FilterPill("مسلسلات ($seriesCount)", selectedFilter == "series") { onFilterSelected("series") } }
        item { FilterPill("برامج ($programsCount)", selectedFilter == "program") { onFilterSelected("program") } }
        item { FilterPill("مسرحيات ($playsCount)", selectedFilter == "play") { onFilterSelected("play") } }
        item { FilterPill("حفلات ($concertsCount)", selectedFilter == "concert") { onFilterSelected("concert") } }
    }
}

@Composable
fun FilterPill(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (isSelected) Color.White else Color.White.copy(alpha = 0.06f), label = "bg")
    val textColor by animateColorAsState(if (isSelected) Color.Black else Color.White.copy(alpha = 0.8f), label = "text")
    val borderColor by animateColorAsState(if (isSelected) Color.White else Color.White.copy(alpha = 0.1f), label = "border")

    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * دالة مساعدة للحصول على اسم النوع بالعربية
 */
fun getArabicTypeName(type: String): String {
    return when (type) {
        "movie" -> "فيلم"
        "series" -> "مسلسل"
        "program" -> "برنامج"
        "play" -> "مسرحية"
        "concert" -> "حفلة"
        else -> "محتوى"
    }
}

/**
 * دالة مساعدة للحصول على لون النوع
 */
fun getTypeColor(type: String): Color {
    return when (type) {
        "series", "program" -> Color(0xFFE50914)
        else -> Color(0xFF2B2B2B).copy(0.9f)
    }
}

// =========================================================================
// 1. نمط الشبكة المدمجة (3 أعمدة) - بوستر نقي ونص عائم (مثل شاهد)
// =========================================================================
@Composable
fun MyListGrid3(items: List<Content>, onItemClick: (String, String) -> Unit, onRemoveClick: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(items, key = { it.safeId }) { content ->
            Grid3Card(
                content = content,
                onClick = { onItemClick(content.safeId, content.type) },
                onRemove = { onRemoveClick(content.safeId) },
                modifier = Modifier.animateItem(placementSpec = tween(250))
            )
        }
    }
}

@Composable
fun Grid3Card(content: Content, onClick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ratingStr = content.rating?.toString()?.trim() ?: ""

    Column(modifier = modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1E1E1E))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(content.poster).crossfade(true).build(),
                contentDescription = content.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // تدرج لوني علوي خفيف لحماية الأزرار فقط
            Box(
                modifier = Modifier.fillMaxWidth().height(45.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(0.7f), Color.Transparent)))
            )

            // وسام النوع في أعلى اليمين (RTL)
            if (content.type.isNotEmpty()) {
                Box(
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(getTypeColor(content.type), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(getArabicTypeName(content.type), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            // زر الحذف في مقابل وسام النوع
            IconButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp).glassMorphism(CircleShape, baseAlpha = 0.4f)
            ) {
                Icon(Icons.Default.Close, contentDescription = "حذف", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }

        // النص عائم وحر أسفل البوستر بدون خلفية
        Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 2.dp, end = 2.dp)) {
            Text(content.title.ifEmpty { "بدون عنوان" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(11.dp))
                    Text(ratingStr, color = Color.White.copy(0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            } else Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

// =========================================================================
// 2. نمط الشبكة السينمائية (عمودين) - بوسترات أكبر مع زر تشغيل سريع
// =========================================================================
@Composable
fun MyListGrid2(items: List<Content>, onItemClick: (String, String) -> Unit, onRemoveClick: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        items(items, key = { it.safeId }) { content ->
            Grid2Card(
                content = content,
                onClick = { onItemClick(content.safeId, content.type) },
                onRemove = { onRemoveClick(content.safeId) },
                modifier = Modifier.animateItem(placementSpec = tween(250))
            )
        }
    }
}

@Composable
fun Grid2Card(content: Content, onClick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ratingStr = content.rating?.toString()?.trim() ?: ""

    Column(modifier = modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.7f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1E1E1E))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(content.poster).crossfade(true).build(),
                contentDescription = content.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(0.6f), Color.Transparent, Color.Black.copy(0.8f))))
            )

            IconButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp).glassMorphism(CircleShape, baseAlpha = 0.4f)
            ) {
                Icon(Icons.Default.Close, contentDescription = "حذف", tint = Color.White, modifier = Modifier.size(16.dp))
            }

            // زر تشغيل سريع في المنتصف
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(46.dp)
                    .glassMorphism(CircleShape, baseAlpha = 0.3f)
                    .background(Color.White.copy(0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.White, modifier = Modifier.size(26.dp))
            }

            if (content.type.isNotEmpty()) {
                Box(
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                        .background(getTypeColor(content.type), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(getArabicTypeName(content.type), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp)) {
            Text(content.title.ifEmpty { "بدون عنوان" }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(13.dp))
                    Text(ratingStr, color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// =========================================================================
// 3. نمط القائمة الأفقية الفاخرة (List View) - تفاصيل كاملة وتحكم سريع
// =========================================================================
@Composable
fun MyListListView(items: List<Content>, onItemClick: (String, String) -> Unit, onRemoveClick: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.safeId }) { content ->
            ListViewCard(
                content = content,
                onClick = { onItemClick(content.safeId, content.type) },
                onRemove = { onRemoveClick(content.safeId) },
                modifier = Modifier.animateItem(placementSpec = tween(250))
            )
        }
    }
}

@Composable
fun ListViewCard(content: Content, onClick: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ratingStr = content.rating?.toString()?.trim() ?: ""

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(0.04f))
            .border(1.dp, Color.White.copy(0.06f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .width(62.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF222222))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(content.poster).crossfade(true).build(),
                contentDescription = content.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            if (content.type.isNotEmpty()) {
                Text(
                    getArabicTypeName(content.type),
                    color = if (content.type == "series" || content.type == "program") Color(0xFFE50914) else Color.White.copy(0.5f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                content.title.ifEmpty { "بدون عنوان" },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(12.dp))
                    Text(ratingStr, color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = Color.Black, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(36.dp).background(Color.White.copy(0.06f), CircleShape)
            ) {
                Icon(Icons.Default.Close, contentDescription = "حذف", tint = Color.White.copy(0.7f), modifier = Modifier.size(16.dp))
            }
        }
    }
}

// =========================================================================
// الشاشات الفارغة السينمائية
// =========================================================================
@Composable
fun EmptyListState(onExploreClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.size(110.dp).background(Color.White.copy(0.03f), CircleShape))
                Box(modifier = Modifier.size(140.dp).background(Color.White.copy(0.02f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.White.copy(0.3f))
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text("قائمتك فارغة حالياً", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(10.dp))
            Text("احفظ أفلامك ومسلسلاتك المفضلة هنا لمتابعتها في أي وقت وبضغطة زر واحدة.", color = Color.White.copy(0.6f), fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
            Spacer(modifier = Modifier.height(36.dp))
            Button(
                onClick = onExploreClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Text("استعرض المحتوى الآن", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun EmptyFilterState(filterType: String, searchQuery: String) {
    Box(modifier = Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.White.copy(0.2f))
            Spacer(modifier = Modifier.height(16.dp))
            if (searchQuery.isNotEmpty()) {
                Text("لا توجد نتائج مطابقة لـ \"$searchQuery\"", color = Color.White.copy(0.8f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("جرب البحث بكلمات أخرى أو تأكد من الكتابة الصحيحة", color = Color.White.copy(0.4f), fontSize = 13.sp)
            } else {
                val pluralTypeName = when(filterType) {
                    "movie" -> "أفلام"
                    "series" -> "مسلسلات"
                    "program" -> "برامج"
                    "play" -> "مسرحيات"
                    "concert" -> "حفلات"
                    else -> "محتويات"
                }
                Text("لا توجد $pluralTypeName في قائمتك", color = Color.White.copy(0.7f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("قم بتبديل الفلتر لعرض باقي العناصر المحفوظة", color = Color.White.copy(0.4f), fontSize = 13.sp)
            }
        }
    }
}