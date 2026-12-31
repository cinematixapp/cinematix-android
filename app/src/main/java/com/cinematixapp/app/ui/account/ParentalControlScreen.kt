package com.cinematixapp.app.ui.account

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cinematixapp.app.data.ProfileRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.*
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.ui.theme.*
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import com.cinematixapp.app.ui.kids.KidsViewModel
import com.cinematixapp.app.ui.components.*
import kotlinx.coroutines.delay
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.R

enum class ParentalState {
    Intro,
    CreatePin,
    ConfirmPin,
    KidsHome,
    UnlockVerify,
    ForgotPinWarning
}

@Composable
fun ParentalControlScreen(
    onBack: () -> Unit,
    onContentClick: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    var currentState by remember {
        mutableStateOf(if (prefs.isKidsModeActive()) ParentalState.KidsHome else ParentalState.Intro)
    }
    var tempPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    // Clear error message when switching states
    LaunchedEffect(currentState) {
        errorMessage = ""
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            // داخل لامبدات: النصوص تُقرأ هنا
            val pinMismatchMsg = stringResource(R.string.parental_pin_mismatch)
            val pinWrongMsg = stringResource(R.string.parental_pin_wrong)

            Crossfade(targetState = currentState, label = "StateTransition") { state ->
                when (state) {
                    ParentalState.Intro -> ParentalIntro(
                        onBack = onBack,
                        onProceed = { currentState = ParentalState.CreatePin }
                    )
                    ParentalState.CreatePin -> PinEntryScreen(
                        title = stringResource(R.string.parental_create_pin_title),
                        subtitle = stringResource(R.string.parental_create_pin_subtitle),
                        onBack = { currentState = ParentalState.Intro },
                        onPinComplete = {
                            tempPin = it
                            currentState = ParentalState.ConfirmPin
                        }
                    )
                    ParentalState.ConfirmPin -> PinEntryScreen(
                        title = stringResource(R.string.parental_confirm_pin_title),
                        subtitle = stringResource(R.string.parental_confirm_pin_subtitle),
                        onBack = { currentState = ParentalState.CreatePin },
                        onPinComplete = {
                            if (it.trim() == tempPin.trim()) {
                                prefs.saveParentalPin(it.trim())
                                prefs.setKidsModeActive(true)
                                // الفلترة تسري الآن لا بعد إعادة التشغيل
                                com.cinematixapp.app.data.ContentRepository.getInstance()
                                    .refreshKidsMode()
                                currentState = ParentalState.KidsHome
                            } else {
                                errorMessage = pinMismatchMsg
                            }
                        },
                        error = errorMessage,
                        onDigitInput = { errorMessage = "" }
                    )
                    ParentalState.KidsHome -> KidsHomeLayout(
                        onContentClick = onContentClick,
                        onExitRequested = { currentState = ParentalState.UnlockVerify }
                    )
                    ParentalState.UnlockVerify -> PinEntryScreen(
                        title = stringResource(R.string.parental_verify_pin_title),
                        subtitle = stringResource(R.string.parental_verify_pin_subtitle),
                        onBack = { currentState = ParentalState.KidsHome },
                        onPinComplete = {
                            if (prefs.verifyParentalPin(it.trim())) {
                                prefs.setKidsModeActive(false)
                                com.cinematixapp.app.data.ContentRepository.getInstance()
                                    .refreshKidsMode()
                                onBack()
                            } else {
                                errorMessage = pinWrongMsg
                            }
                        },
                        error = errorMessage,
                        showForgotPin = true,
                        onForgotPin = { currentState = ParentalState.ForgotPinWarning },
                        onDigitInput = { errorMessage = "" }
                    )
                    ParentalState.ForgotPinWarning -> ForgotPinScreen(
                        onBack = { currentState = ParentalState.UnlockVerify },
                        onDeleteProfile = {
                            // الاستعادة بحذف ملف الأطفال من الحساب: أرخص من
                            // مسح بيانات التطبيق، ولا يمسّ بقية ملفات البيت
                            val active = ProfileRepository.getInstance().activeProfile(prefs)
                            val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
                            if (active != null) {
                                scope.launch {
                                    ProfileRepository.getInstance().delete(context, uid, active.id)
                                    onBack()
                                }
                            }
                        },
                        onOpenSettings = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentalIntro(onBack: () -> Unit, onProceed: () -> Unit) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.account_parental), color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.glassMorphism(CircleShape)) {
                        Icon(CupIcons.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .glassMorphism(RoundedCornerShape(28.dp), baseAlpha = 0.2f)
                    .border(1.dp, CinematixCyan.copy(alpha = 0.25f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(CupIcons.ChildCare, contentDescription = null, tint = CinematixCyan, modifier = Modifier.size(46.dp))
            }
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                stringResource(R.string.parental_hero_title),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                stringResource(R.string.parental_hero_body),
                color = Color.White.copy(0.7f),
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(40.dp))

            // Critical Warning Card
            // التحذير كان فقرة إنجليزية مكتوبة داخل الكود في تطبيق عربي، ومربوطاً
            // في الوسط بلا صف. صار صفّاً بنص من الموارد وإطار خفيف بلون التحذير
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassMorphism(RoundedCornerShape(18.dp), baseAlpha = 0.1f)
                    .border(1.dp, Color(0xFFFF4B4B).copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    CupIcons.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        stringResource(R.string.parental_forgot_warning),
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.parental_forgot_warning_body),
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
                    .background(
                        Brush.horizontalGradient(listOf(CinematixCyan, CinematixGradientGreen))
                    )
                    .clickable { onProceed() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.parental_setup_cta),
                    color = Color(0xFF06121A),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinEntryScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onPinComplete: (String) -> Unit,
    error: String = "",
    showForgotPin: Boolean = false,
    onForgotPin: () -> Unit = {},
    onDigitInput: () -> Unit = {}
) {
    var enteredDigits by remember { mutableStateOf("") }

    LaunchedEffect(enteredDigits) {
        if (enteredDigits.length == 4) {
            delay(200)
            onPinComplete(enteredDigits)
            enteredDigits = ""
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title, color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.glassMorphism(CircleShape)) {
                        Icon(CupIcons.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .glassMorphism(RoundedCornerShape(18.dp), baseAlpha = 0.16f),
                contentAlignment = Alignment.Center
            ) {
                Icon(CupIcons.Password, contentDescription = null, tint = CinematixCyan, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                stringResource(R.string.parental_pin_hint),
                color = Color.White.copy(alpha = 0.4f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(28.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { index ->
                        val isFilled = index < enteredDigits.length
                        // نقطة ممتلئة بلون التطبيق وإطار واضح للفارغة: ٢٠dp رمادية
                        // كانت تُقرأ كأنها معطّلة
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(
                                    if (isFilled) CinematixCyan else Color.Transparent,
                                    CircleShape
                                )
                                .border(
                                    1.5.dp,
                                    if (isFilled) CinematixCyan else Color.White.copy(alpha = 0.25f),
                                    CircleShape
                                )
                        )
                    }
                }

                Box(modifier = Modifier.height(32.dp), contentAlignment = Alignment.Center) {
                    if (error.isNotEmpty()) {
                        Text(error, color = Color(0xFFFF4B4B), fontSize = 14.sp)
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                val numbers = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "DEL")
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.width(300.dp)
                ) {
                    items(numbers) { num ->
                        if (num.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .glassMorphism(CircleShape, baseAlpha = 0.15f)
                                    .clickable {
                                        onDigitInput()
                                        if (num == "DEL") {
                                            if (enteredDigits.isNotEmpty()) enteredDigits = enteredDigits.dropLast(1)
                                        } else if (enteredDigits.length < 4) {
                                            enteredDigits += num
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (num == "DEL") {
                                    Icon(CupIcons.Backspace, contentDescription = null, tint = Color.White)
                                } else {
                                    Text(num, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.aspectRatio(1f))
                        }
                    }
                }
            }

            if (showForgotPin) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.parental_forgot_pin),
                    color = CinematixCyan,
                    modifier = Modifier
                        .clickable { onForgotPin() }
                        .padding(bottom = 16.dp),
                    fontWeight = FontWeight.Medium
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun KidsHomeLayout(
    onExitRequested: () -> Unit,
    /**
     * فتح تفاصيل عمل من داخل الوضع الآمن.
     *
     * كانت كل معالجات النقر في هذه الشاشة لامبدات فارغة: الضغط على ملصق
     * لا يفعل شيئاً إطلاقاً — لا صفحة ولا رسالة. تُمرَّر الآن من الشاشة
     * التي تملك التنقل، فلم يبقَ هنا ما يُبتلع.
     */
    onContentClick: (String, String) -> Unit = { _, _ -> }
) {
    var currentTab by remember { mutableIntStateOf(0) }
    val viewModel: KidsViewModel = viewModel()
    val context = LocalContext.current

    val heroState by viewModel.heroState.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    val latest by viewModel.latestKids.collectAsState()
    val movies by viewModel.kidsMovies.collectAsState()
    val series by viewModel.kidsSeries.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.observeKids()
    }

    // داخل لامبدا: النص يُقرأ هنا
    val exitPinNeeded = stringResource(R.string.parental_exit_pin_needed)
    BackHandler(enabled = true) {
        Toast.makeText(context, exitPinNeeded, Toast.LENGTH_SHORT).show()
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            bottomBar = {
                // شريط التطبيق نفسه، بوجهاته الآمنة: كان هنا NavigationBar من
                // Material بشكل ومقاس مختلفين عن شريط التطبيق، وطلبه أن يكون
                // نسخة طبق الأصل في الشكل لا في المحتويات
                val kidsHaze = remember { dev.chrisbanes.haze.HazeState() }
                CinematixBottomNavigation(
                    currentRoute = if (currentTab == 0) "kids_home" else "kids_search",
                    onNavigate = { route ->
                        when (route) {
                            "kids_home" -> currentTab = 0
                            "kids_search" -> currentTab = 1
                            "kids_exit" -> onExitRequested()
                        }
                    },
                    hazeState = kidsHaze,
                    // وجهات الشريط هنا تبويبات داخل هذه الشاشة، لا مسارات
                    routeBacked = false,
                    navItems = listOf(
                        Triple(R.string.parental_nav_home, "kids_home", CinematixIcons.NavHouseFill to CinematixIcons.NavHouse),
                        Triple(R.string.parental_nav_search, "kids_search", CinematixIcons.NavMagnifier to CinematixIcons.NavMagnifier),
                        Triple(R.string.parental_nav_exit, "kids_exit", CupIcons.ExitToApp to CupIcons.ExitToApp)
                    )
                )
            },
            containerColor = Color.Transparent
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (currentTab == 0) {
                    KidsDashboardContent(
                        heroState = heroState,
                        uiState = uiState,
                        latest = latest,
                        movies = movies,
                        series = series,
                        viewModel = viewModel,
                        onContentClick = onContentClick
                    )
                } else {
                    KidsSearchView()
                }
            }
        }
    }
}

@Composable
fun KidsDashboardContent(
    heroState: UiState,
    uiState: UiState,
    latest: List<com.cinematixapp.app.data.Content>,
    movies: List<com.cinematixapp.app.data.Content>,
    series: List<com.cinematixapp.app.data.Content>,
    viewModel: KidsViewModel,
    onContentClick: (String, String) -> Unit = { _, _ -> }
) {
    val isLoading = uiState is UiState.Loading || heroState is UiState.Loading

    if (isLoading) {
        CinematixStandardLoadingScreen()
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    when (val state = heroState) {
                        is UiState.Loading -> {
                            val brush = shimmerBrush()
                            Box(Modifier.fillMaxWidth().height(400.dp).background(brush))
                        }
                        is UiState.Success -> {
                            FeaturedHeroPager(
                                featuredContent = state.data,
                                onDetailsClick = { id, type -> onContentClick(id, type) },
                                onMoreInfoClick = { }
                            )
                        }
                        is UiState.Empty -> Box(Modifier.height(200.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.parental_no_featured), color = Color.White)
                        }
                        is UiState.Error -> Box(Modifier.height(200.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.parental_featured_error), color = Color.White)
                        }
                    }
                }

                item {
                    if (latest.isNotEmpty()) {
                        StandardVerticalCarousel(
                            title = stringResource(R.string.parental_row_latest),
                            items = latest,
                            showEpisodeBadge = true,
                            onItemClick = onContentClick,
                            onViewAllClick = { }
                        )
                    }
                }

                item {
                    if (movies.isNotEmpty()) {
                        StandardVerticalCarousel(
                            title = stringResource(R.string.parental_row_movies),
                            items = movies,
                            onItemClick = onContentClick,
                            onViewAllClick = { }
                        )
                    }
                }

                item {
                    if (series.isNotEmpty()) {
                        StandardVerticalCarousel(
                            title = stringResource(R.string.parental_row_series),
                            items = series,
                            onItemClick = onContentClick,
                            onViewAllClick = { }
                        )
                    }
                }

                item {
                    if (uiState is UiState.Error) {
                        val state = uiState as UiState.Error
                        ErrorState(
                            message = state.message.ifBlank {
                                state.messageRes?.let { stringResource(it) } ?: ""
                            }
                        ) {
                            viewModel.observeKids()
                        }
                    }
                }
            }

            // Floating Header (Fixed at top)
            CinematixHeader(
                onMenuClick = { /* No menu in kids mode usually, or handle as needed */ },
                onSearchClick = { /* Handled by tab switch in KidsHomeLayout */ }
            )
        }
    }
}

@Composable
fun KidsSearchView() {
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .glassMorphism(RoundedCornerShape(12.dp), baseAlpha = 0.1f),
            placeholder = { Text(stringResource(R.string.parental_search_hint), color = Color.Gray) },
            leadingIcon = { Icon(CupIcons.Search, contentDescription = null, tint = Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = CinematixCyan,
                focusedBorderColor = CinematixCyan,
                unfocusedBorderColor = Color.Transparent
            ),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        val kidsGenres = listOf("أطفال", "أفلام أنميشن", "مسلسلات أنميشن")

        Text(
            text = stringResource(R.string.parental_search_results, searchQuery),
            color = Color.White.copy(0.7f),
            fontSize = 14.sp
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.parental_filter_note, kidsGenres.joinToString(stringResource(R.string.player_list_separator))),
                color = Color.White.copy(0.3f),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPinScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onDeleteProfile: (() -> Unit)? = null
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.parental_restore_title), color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.glassMorphism(CircleShape)) {
                        Icon(CupIcons.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (onDeleteProfile != null) CupIcons.LockOpen else CupIcons.Settings,
                contentDescription = null,
                tint = Color.Gray,
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = if (onDeleteProfile != null) stringResource(R.string.parental_cant_remember)
                else stringResource(R.string.parental_clear_data_note),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (onDeleteProfile != null)
                    stringResource(R.string.parental_delete_kids_note)
                else "To restore Cinematix to normal mode, you must clear storage data.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(40.dp))

            if (onDeleteProfile != null) {
                Button(
                    onClick = onDeleteProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .glassMorphism(RoundedCornerShape(28.dp), baseAlpha = 0.3f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                ) {
                    Text(stringResource(R.string.parental_delete_kids_cta), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .glassMorphism(RoundedCornerShape(28.dp), baseAlpha = 0.3f),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
            ) {
                Text(
                    text = if (onDeleteProfile != null) stringResource(R.string.parental_clear_data_cta)
                    else stringResource(R.string.parental_go_settings),
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
