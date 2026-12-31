package com.cinematixapp.app.ui.mylist

import androidx.compose.animation.*
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num

// أنماط العرض المتاحة في القائمة
enum class ViewMode { GRID_3, GRID_2, LIST }

// خيارات الترتيب
// التسمية تُعرض من موارد الشاشة؛ لا نص عربي في الحالة
enum class SortOption { RECENT, RATING, TITLE }

/**
 * ViewModel لإدارة القائمة، الفلترة، البحث، وأنماط العرض.
 */
class MyListViewModel(private val prefs: PreferencesManager) : ViewModel() {
    private val repository: com.cinematixapp.app.data.ContentDataSource =
        com.cinematixapp.app.data.DataSource.get()

    private val _myList = MutableStateFlow<List<Content>>(emptyList())
    val myList: StateFlow<List<Content>> = _myList.asStateFlow()

    /**
     * أول قراءة للقائمة المحلية لم تصل بعد. كان المستخدم يرى بطاقة «قائمتي
     * فارغة» لبرهة ثم تظهر عناصره، فيبدو الأمر كأن القائمة فُقدت. الشاشة
     * ترسم هياكل بدل ذلك حتى تصل أول قراءة.
     */
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * ملصقات الكتالوج لبطاقة «قائمتي» الفارغة: من الكتالوج الحيّ لا من صور
     * محزومة، فتبقى البطاقة على أحدث ما أضافه.
     */
    private val _collagePosters = MutableStateFlow<List<String>>(emptyList())
    val collagePosters: StateFlow<List<String>> = _collagePosters.asStateFlow()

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
                _isLoading.value = false
            }
        }
        viewModelScope.launch {
            repository.getAllActiveContentFlow().collect { data ->
                val posters = data.data.asSequence()
                    .map { it.poster }
                    .filter { it.isNotBlank() }
                    .take(12)
                    .toList()
                if (posters.isNotEmpty()) _collagePosters.value = posters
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
    val isLoading by viewModel.isLoading.collectAsState()
    val collagePosters by viewModel.collagePosters.collectAsState()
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

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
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
                                    CupIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back),
                                    tint = Color.White
                                )
                            }

                            if (!isSearchActive) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.nav_my_list),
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
                                    Text(stringResource(R.string.mylist_search_hint), color = Color.White.copy(0.4f), fontSize = 13.sp)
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
                                            Icon(CupIcons.Clear, contentDescription = null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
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
                                        if (isSearchActive) CupIcons.Close else CupIcons.Search,
                                        contentDescription = stringResource(R.string.common_search),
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
                            isListEmpty -> if (isLoading) {
                                MyListSkeleton()
                            } else {
                                EmptyListState(onExploreClick ?: onBack, collagePosters)
                            }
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
        ViewMode.GRID_3 -> CupIcons.Apps
        ViewMode.GRID_2 -> CupIcons.Dashboard
        ViewMode.LIST -> CupIcons.List
    }

    IconButton(
        onClick = { onModeChanged(nextMode) },
        modifier = Modifier
            .size(40.dp)
            .background(Color.White.copy(0.08f), CircleShape)
    ) {
        Icon(
            icon,
            contentDescription = stringResource(R.string.mylist_view_mode),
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
        item { FilterPill(stringResource(R.string.mylist_filter_all, num(allCount)), selectedFilter == "all") { onFilterSelected("all") } }
        item { FilterPill(stringResource(R.string.mylist_filter_movies, num(moviesCount)), selectedFilter == "movie") { onFilterSelected("movie") } }
        item { FilterPill(stringResource(R.string.mylist_filter_series, num(seriesCount)), selectedFilter == "series") { onFilterSelected("series") } }
        item { FilterPill(stringResource(R.string.mylist_filter_programs, num(programsCount)), selectedFilter == "program") { onFilterSelected("program") } }
        item { FilterPill(stringResource(R.string.mylist_filter_plays, num(playsCount)), selectedFilter == "play") { onFilterSelected("play") } }
        item { FilterPill(stringResource(R.string.mylist_filter_concerts, num(concertsCount)), selectedFilter == "concert") { onFilterSelected("concert") } }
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
@Composable
fun getArabicTypeName(type: String): String {
    return when (type) {
        "movie" -> stringResource(R.string.mylist_type_movie)
        "series" -> stringResource(R.string.mylist_type_series)
        "program" -> stringResource(R.string.mylist_type_program)
        "play" -> stringResource(R.string.mylist_type_play)
        "concert" -> stringResource(R.string.mylist_type_concert)
        else -> stringResource(R.string.mylist_type_other)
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 48.dp),
        // صفّ ناقص (عمل واحد أو اثنان) كان يلتصق بحافة البداية ويترك فراغاً
        // كبيراً إلى جانبه؛ التوسيط يجعله يبدو مقصوداً
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(22.dp)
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
                .clip(RoundedCornerShape(16.dp))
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

            // زر الحذف في مقابل وسام النوع: ٣٠dp بلا حشو زائد ليبقى في متناول
            // الإصبع داخل شبكة ثلاثة أعمدة، وبعيداً عن العنوان والتقييم تحته
            IconButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(30.dp).glassMorphism(CircleShape, baseAlpha = 0.45f)
            ) {
                Icon(CupIcons.Close, contentDescription = stringResource(R.string.common_delete), tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }

        // النص عائم وحر أسفل البوستر بدون خلفية
        Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, start = 2.dp, end = 2.dp)) {
            Text(
                content.title.ifEmpty { stringResource(R.string.mylist_untitled) },
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(CupIcons.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(11.dp))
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
                Icon(CupIcons.Close, contentDescription = stringResource(R.string.common_delete), tint = Color.White, modifier = Modifier.size(16.dp))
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
                Icon(CupIcons.PlayArrow, contentDescription = stringResource(R.string.mylist_play_cd), tint = Color.White, modifier = Modifier.size(26.dp))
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
            Text(content.title.ifEmpty { stringResource(R.string.mylist_untitled) }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(CupIcons.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(13.dp))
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
                content.title.ifEmpty { stringResource(R.string.mylist_untitled) },
                color = Color.White,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (ratingStr.isNotEmpty() && ratingStr != "0.0" && ratingStr != "0") {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(CupIcons.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(12.dp))
                    Text(ratingStr, color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White).clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(CupIcons.PlayArrow, contentDescription = stringResource(R.string.mylist_play_cd), tint = Color.Black, modifier = Modifier.size(20.dp))
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(32.dp).background(Color.White.copy(0.08f), CircleShape)
            ) {
                Icon(CupIcons.Close, contentDescription = stringResource(R.string.common_delete), tint = Color.White.copy(0.75f), modifier = Modifier.size(15.dp))
            }
        }
    }
}

/**
 * هياكل التحميل: نفس شبكة الملصقات (ثلاثة أعمدة، 0.68 نسبة) بلا صور، بنبض
 * خفيف. تحل مكان بطاقة «قائمتي فارغة» أثناء أول قراءة.
 */
@Composable
fun MyListSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "mylist_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mylist_skeleton_alpha"
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        userScrollEnabled = false
    ) {
        items(9) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.68f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = alpha))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = alpha))
                )
            }
        }
    }
}

// =========================================================================
// الشاشات الفارغة السينمائية
// =========================================================================
@Composable
fun EmptyListState(onExploreClick: () -> Unit, posters: List<String> = emptyList()) {
    // نصّ في وسط الصفحة، بلا بطاقة ولا إطار ولا خلفية: الطباعة وحدها هي
    // التصميم. صاحب الحساب رفض صراحةً أن تُحاط الجملة بمربّع زجاجي.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 44.dp)
            .clickable(onClick = onExploreClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = CupIcons.BookmarkBorder,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.26f),
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = stringResource(R.string.mylist_empty_title),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 32.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.mylist_empty_plain_body),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
    }
}

/**
 * بطاقة «أضف إلى قائمتي» التي كانت في صفحة قائمتي وانتقلت إلى صفحة حسابي:
 * نص على اليمين، وصورة على اليسار فوقها دائرة شفافة بزر +. الصورة هي نفس
 * خلفية صفحة الدخول على الموقع، بالرابط نفسه الذي يستخدمه الموقع.
 */
@Composable
fun MyListEmptyCollageCard(onExploreClick: () -> Unit) {

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(onClick = onExploreClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(132.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
            ) {
                // الصورة نفسها التي يستخدمها الموقع خلفاً لصفحة الدخول، محوّلة
                // إلى ملف داخل التطبيق فلا يعتمد على شهاب نت عند التشغيل
                Image(
                    painter = painterResource(R.drawable.mylist_card_backdrop),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // التدرّجان اللذان يضعهما الموقع فوقها، ليبقى النص مقروءاً
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF050505), Color.Transparent, Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF050505),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.6f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CupIcons.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.mylist_empty_card_line),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                lineHeight = 26.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 18.dp)
            )
        }
    }
}

@Composable
fun EmptyFilterState(filterType: String, searchQuery: String) {
    Box(modifier = Modifier.fillMaxSize().padding(top = 60.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(CupIcons.Search, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.White.copy(0.2f))
            Spacer(modifier = Modifier.height(16.dp))
            if (searchQuery.isNotEmpty()) {
                Text(stringResource(R.string.mylist_no_match, searchQuery), color = Color.White.copy(0.8f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(stringResource(R.string.mylist_no_match_body), color = Color.White.copy(0.4f), fontSize = 13.sp)
            } else {
                val pluralTypeName = when(filterType) {
                    "movie" -> stringResource(R.string.mylist_plural_movies)
                    "series" -> stringResource(R.string.mylist_plural_series)
                    "program" -> stringResource(R.string.mylist_plural_programs)
                    "play" -> stringResource(R.string.mylist_plural_plays)
                    "concert" -> stringResource(R.string.mylist_plural_concerts)
                    else -> stringResource(R.string.mylist_plural_other)
                }
                Text(stringResource(R.string.mylist_none_of_type, pluralTypeName), color = Color.White.copy(0.7f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(stringResource(R.string.mylist_switch_filter), color = Color.White.copy(0.4f), fontSize = 13.sp)
            }
        }
    }
}