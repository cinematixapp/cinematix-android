package com.cinematixapp.app.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.cinematixapp.app.ui.components.CinematixHeader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Intent
import android.net.Uri
import com.cinematixapp.app.ui.components.CinematixBottomNavigation
import com.cinematixapp.app.ui.components.CinematixPrimaryButton
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import kotlinx.coroutines.launch
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.ui.theme.CinematixYellow
import com.cinematixapp.app.utils.FormatUtils
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.ShahidDividerColor
import com.cinematixapp.app.utils.glassMorphism
import com.cinematixapp.app.utils.ultraGlassMorphism
import com.cinematixapp.app.ui.home.components.ContinueWatchingCarousel
import com.cinematixapp.app.ui.details.components.MoreInfoBottomSheet

@Composable
fun AccountScreen(
    onNavigate: (String) -> Unit,
    onPlayClick: (String, String) -> Unit = { _, _ -> },
    onSetupToggle: (Boolean) -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val context = LocalContext.current
    val myList by viewModel.myList.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val userAvatar by viewModel.userAvatar.collectAsState()
    val isInitialLoading by viewModel.isInitialLoading.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val setupCompleted by viewModel.setupCompleted.collectAsState()

    // حساب Firebase هو مصدر الحالة الحقيقية، لا ملف الضيف المحلي.
    // نستمع لا نقرأ مرة: الدخول والخروج يغيّرانها من شاشة أخرى
    val auth = remember { com.google.firebase.auth.FirebaseAuth.getInstance() }
    var accountEmail by remember {
        mutableStateOf(auth.currentUser?.let { it.email ?: it.displayName })
    }
    DisposableEffect(Unit) {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { firebaseAuth ->
            accountEmail = firebaseAuth.currentUser?.let { it.email ?: it.displayName }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    val authViewModel: com.cinematixapp.app.ui.auth.AuthViewModel = viewModel()

    val scope = rememberCoroutineScope()

    // الملف النشط هو مفتاح هذه الشاشة، لا اسم الجهاز: حساب مسجَّل بلا ملف
    // ليس زائراً، وزائر له ملف ليس حساباً. كلٌّ له شاشته.
    var profilesVersion by remember { mutableStateOf(0) }
    var activeProfile by remember {
        mutableStateOf(
            ProfileRepository.getInstance().activeProfile(PreferencesManager.getInstance(context))
        )
    }
    LaunchedEffect(accountEmail, profilesVersion) {
        activeProfile = ProfileRepository.getInstance()
            .activeProfile(PreferencesManager.getInstance(context))
    }

    val emailVerified = remember(accountEmail) {
        auth.currentUser?.isEmailVerified ?: true
    }

    var showEditMenu by remember { mutableStateOf(false) }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var showVisitorSetup by remember { mutableStateOf(false) }

    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var selectedContentForSheet by remember { mutableStateOf<Content?>(null) }
    var selectedSeasonForSheet by remember { mutableStateOf<com.cinematixapp.app.data.Season?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadProfileData(context)
    }

    if (isInitialLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        )
    } else if (accountEmail == null && activeProfile == null && !showVisitorSetup) {
        // Visitor Page
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .background(PremiumBackgroundGradient),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = CinematixCyan.copy(alpha = 0.5f),
                    modifier = Modifier.size(120.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(style = SpanStyle(color = Color.White)) {
                            append("مرحباً بك في سينما")
                        }
                        withStyle(
                            style = SpanStyle(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(CinematixCyan, CinematixGradientGreen)
                                )
                            )
                        ) {
                            append("تيكس")
                        }
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "أنشئ ملفك الشخصي لتجربة مشاهدة مخصصة",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(40.dp))
                CinematixPrimaryButton(
                    text = "إنشاء ملف شخصي",
                    onClick = { 
                        showVisitorSetup = true 
                        onSetupToggle(true)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Spacer(modifier = Modifier.height(4.dp))

                // المدخل الوحيد إلى شاشة الدخول: كان التطبيق يصل إليها من شاشة
                // إنشاء الحساب فقط، فلا يجدها من يملك حساباً بالفعل
                TextButton(onClick = { onNavigate("login") }) {
                    Text(
                        text = "لدي حساب — تسجيل الدخول",
                        color = CinematixCyan,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                TextButton(onClick = { onNavigate("home") }) {
                    Text(
                        text = "إلغاء",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    } else if (accountEmail == null && activeProfile == null && showVisitorSetup) {
        ProfileSetupFlow(
            onComplete = { 
                showVisitorSetup = false
                onSetupToggle(false)
                viewModel.loadProfileData(context)
                scope.launch {
                    ProfileRepository.getInstance().bootstrap(context, null)
                    profilesVersion += 1
                }
            },
            onBack = {
                showVisitorSetup = false
                onSetupToggle(false)
            }
        )
    } else if (activeProfile == null) {
        NoProfileSignedInScreen(
            email = accountEmail,
            onOpenProfiles = { onNavigate("profiles") },
            onSignOut = { authViewModel.logoutUser(context) }
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Custom Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Logo (Right in RTL)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(style = SpanStyle(color = Color.White)) {
                                append("سينما")
                            }
                            withStyle(
                                style = SpanStyle(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(CinematixCyan, CinematixGradientGreen)
                                    )
                                )
                            ) {
                                append("تيكس")
                            }
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Notification Icon (Left in RTL)
                    IconButton(onClick = { onNavigate("notifications") }) {
                        Icon(
                            imageVector = Icons.Default.NotificationsNone,
                            contentDescription = "Notifications",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                AccountSessionCard(
                    email = accountEmail,
                    onSignIn = { onNavigate("login") },
                    onSignOut = { authViewModel.logoutUser(context) }
                )

                // المدخل إلى منتقي الملفات: بلا هذا يبقى النموذج كله غير مرئي
                activeProfile?.let { profile ->
                    ProfileSwitchRow(
                        name = profile.name,
                        isKids = profile.isKids,
                        onClick = { onNavigate("profiles") }
                    )
                }

                // التوجيه قابل للاستئناف من هنا لمن خرج قبل أن يتمّه،
                // والبريد غير المؤكد لا يحجب شيئاً لكن يُذكّر مرة
                AccountNoticeRow(
                    showCompleteSetup = !setupCompleted,
                    showVerify = accountEmail != null && !emailVerified,
                    onCompleteSetup = { onNavigate("onboarding") },
                    onVerify = { authViewModel.sendVerificationEmail() }
                )

                // Profile Image (Glass Profile)
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clickable { showAvatarSheet = true },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .glassMorphism(CircleShape, baseAlpha = 0.2f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userAvatar != null) {
                            AsyncImage(
                                model = userAvatar,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(60.dp)
                            )
                        }
                    }
                    
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-5).dp, y = (-5).dp)
                            .zIndex(1f)
                            .size(32.dp)
                            .background(CinematixCyan, CircleShape)
                            .border(2.dp, Color(0xFF111827), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Name
                var isEditingName by remember { mutableStateOf(false) }
                var nameInput by remember { mutableStateOf(userName ?: "") }

                if (isEditingName) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.padding(horizontal = 32.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CinematixCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            focusedTextColor = Color.White
                        ),
                        trailingIcon = {
                            IconButton(onClick = {
                                viewModel.updateUserName(context, nameInput)
                                isEditingName = false
                            }) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = CinematixCyan)
                            }
                        }
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { showEditMenu = true }
                    ) {
                        Text(
                            text = userName ?: "مستخدم",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Box {
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            
                            DropdownMenu(
                                expanded = showEditMenu,
                                onDismissRequest = { showEditMenu = false },
                                modifier = Modifier.background(Color(0xFF1F2937))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("تعديل الاسم", color = Color.White) },
                                    onClick = {
                                        showEditMenu = false
                                        isEditingName = true
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White)
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Tabs Container
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(52.dp)
                        .glassMorphism(RoundedCornerShape(16.dp), baseAlpha = 0.1f)
                        .padding(4.dp)
                ) {
                    TabItem(
                        title = "الملف الشخصي",
                        isSelected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.setSelectedTab(0) }
                    )
                    TabItem(
                        title = "إعدادات الحساب",
                        isSelected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.setSelectedTab(1) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Content
                if (selectedTab == 1) {
                    AccountSettingsContent(onNavigate = onNavigate)
                } else {
                    ProfileTabContent(
                        onNavigate = onNavigate,
                        myList = myList,
                        watchHistory = watchHistory,
                        onPlayClick = onPlayClick,
                        onMoreInfoClick = { progress ->
                            val targetId = if (progress.type == "episode" || progress.seriesId != null) progress.seriesId ?: progress.contentId else progress.contentId
                            viewModel.fetchContentById(context, targetId) { content ->
                                if (content != null) {
                                    selectedContentForSheet = content
                                    val seasonNumber = FormatUtils.extractSeasonNumber(progress.episodeInfo)
                                    selectedSeasonForSheet = content.seasons.find { it.safeSeasonNumber == seasonNumber }
                                    showMoreInfoSheet = true
                                }
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(114.dp))
            }

            val sheetContent = selectedContentForSheet
            if (showMoreInfoSheet && sheetContent != null) {
                MoreInfoBottomSheet(
                    content = sheetContent,
                    selectedSeason = selectedSeasonForSheet,
                    isInMyList = viewModel.isInMyList(context, sheetContent.safeId),
                    onDismiss = { showMoreInfoSheet = false },
                    onDetailsClick = {
                        showMoreInfoSheet = false
                        val encodedType = android.net.Uri.encode(sheetContent.type)
                        onNavigate("details_screen/${sheetContent.safeId}?contentType=$encodedType")
                    },
                    onTrailerClick = { trailerUrl ->
                        showMoreInfoSheet = false
                        val directVideoExtensions = listOf(".mp4", ".m3u8", ".mkv")
                        val isDirectVideo = directVideoExtensions.any { trailerUrl.lowercase().contains(it) }

                        if (isDirectVideo) {
                            onPlayClick(trailerUrl, "trailer")
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, "لا يمكن فتح الرابط حالياً", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onMyListClick = {
                        viewModel.toggleMyList(context, sheetContent)
                    }
                )
            }
        }
    }

    if (showAvatarSheet) {
        AvatarSelectionSheet(
            selectedUrl = userAvatar ?: "",
            onAvatarSelect = { url ->
                viewModel.updateUserAvatar(context, url)
                showAvatarSheet = false
            },
            onDismiss = { showAvatarSheet = false }
        )
    }
}

@Composable
fun ProfileSetupFlow(
    viewModel: ProfileSetupViewModel = viewModel(),
    onComplete: () -> Unit,
    onBack: () -> Unit = {}
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val context = LocalContext.current

    // Handle System Back Gesture (Swipe to back)
    BackHandler(enabled = true) {
        if (currentStep > 1) {
            viewModel.previousStep()
        } else {
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PremiumBackgroundGradient)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Modified: If step 1, onClick calls onBack to exit setup
                IconButton(onClick = { 
                    if (currentStep > 1) {
                        viewModel.previousStep()
                    } else {
                        onBack()
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft, 
                        contentDescription = "Back", 
                        tint = Color.White
                    )
                }

                Text(
                    text = "إعداد الحساب (${currentStep}/3)",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                // Placeholder to balance the row
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Step Content
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            slideInHorizontally { it } + fadeIn() togetherWith slideOutHorizontally { -it } + fadeOut()
                        } else {
                            slideInHorizontally { -it } + fadeIn() togetherWith slideOutHorizontally { it } + fadeOut()
                        }.using(SizeTransform(clip = false))
                    },
                    label = "step_transition"
                ) { step ->
                    when (step) {
                        1 -> Step1Profile(viewModel)
                        2 -> Step2Demographics(viewModel)
                        3 -> Step3Categories(viewModel)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Footer Button
            val nameInput by viewModel.nameInput.collectAsState()
            val gender by viewModel.selectedGender.collectAsState()
            val ageRange by viewModel.selectedAgeRange.collectAsState()
            val hasChildren by viewModel.hasChildren.collectAsState()

            val isButtonEnabled = when (currentStep) {
                1 -> nameInput.isNotBlank()
                2 -> gender != null && ageRange != null && hasChildren != null
                else -> true
            }

            CinematixPrimaryButton(
                text = if (currentStep == 3) "ابدأ المشاهدة" else "متابعة",
                onClick = {
                    if (isButtonEnabled) {
                        if (currentStep == 3) {
                            viewModel.finishSetup(context, onComplete)
                        } else {
                            viewModel.nextStep()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (isButtonEnabled) CinematixCyan else Color.White.copy(alpha = 0.1f),
                contentColor = if (isButtonEnabled) Color.Black else Color.White.copy(alpha = 0.3f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Step1Profile(viewModel: ProfileSetupViewModel) {
    val name by viewModel.nameInput.collectAsState()
    val avatarUrl by viewModel.selectedAvatarUrl.collectAsState()
    var showAvatarSheet by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "أنشئ ملفك الشخصي",
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "اختر اسماً وصورة تعبر عنك",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(40.dp))

        // Avatar
        Box(
            modifier = Modifier
                .size(140.dp)
                .clickable { showAvatarSheet = true },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .glassMorphism(CircleShape, baseAlpha = 0.15f),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-5).dp, y = (-5).dp)
                    .zIndex(1f)
                    .size(40.dp)
                    .background(CinematixCyan, CircleShape)
                    .border(2.dp, Color(0xFF111827), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = { showAvatarSheet = true }) {
            Text("تغيير صورة الملف الشخصي", color = CinematixCyan, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Name Input
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 15) viewModel.nameInput.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("أدخل اسمك هنا...", color = Color.Gray) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CinematixCyan,
                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                cursorColor = CinematixCyan,
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.05f)
            ),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            textStyle = LocalTextStyle.current.copy(
                fontFamily = CairoFontFamily,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        )
    }

    if (showAvatarSheet) {
        AvatarSelectionSheet(
            selectedUrl = avatarUrl,
            onAvatarSelect = {
                viewModel.selectedAvatarUrl.value = it
                showAvatarSheet = false
            },
            onDismiss = { showAvatarSheet = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Step2Demographics(viewModel: ProfileSetupViewModel) {
    val gender by viewModel.selectedGender.collectAsState()
    val ageRange by viewModel.selectedAgeRange.collectAsState()
    val hasChildren by viewModel.hasChildren.collectAsState()

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
            text = "متحمسون للتعرف عليك أكثر",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "ساعدنا في تحسين تجربتك واقتراح محتوى مناسب",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(40.dp))

        // Gender
        DemographicSection(title = "الجنس") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ذكر", "أنثى", "أفضل عدم القول").forEach { option ->
                    ChoiceChip(
                        text = option,
                        isSelected = gender == option,
                        onClick = { viewModel.selectedGender.value = option }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Age
        DemographicSection(title = "الفئة العمرية") {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("أقل من 18", "18-24", "25-34", "35-44", "45+").forEach { option ->
                    ChoiceChip(
                        text = option,
                        isSelected = ageRange == option,
                        onClick = { viewModel.selectedAgeRange.value = option }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Kids
        DemographicSection(title = "هل لديك أطفال؟") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    text = "نعم",
                    isSelected = hasChildren == true,
                    onClick = { viewModel.hasChildren.value = true }
                )
                ChoiceChip(
                    text = "لا",
                    isSelected = hasChildren == false,
                    onClick = { viewModel.hasChildren.value = false }
                )
            }
        }
    }
}

@Composable
fun Step3Categories(viewModel: ProfileSetupViewModel) {
    val selected by viewModel.selectedCategories.collectAsState()

    val categories = listOf(
        "مسلسلات تركية" to "https://shahid.mbc.net/mediaObject/982a0f09-8e13-4334-b2c7-10c470667964?height=120&width=120&version=1&type=avif&q=80",
        "مسلسلات مصرية" to "https://shahid.mbc.net/mediaObject/7e4265bf-dc72-4d5c-a68c-368bafc388a7?height=120&width=120&version=1&type=avif&q=80",
        "مسلسلات أجنبية" to "https://shahid.mbc.net/mediaObject/5c412598-1555-4dec-ab9a-aa6737d3c575?height=120&width=120&version=1&type=avif&q=80",
        "مسلسلات خليجية" to "https://shahid.mbc.net/mediaObject/d37f35d3-ac91-473e-a621-55f8ff8b6b67?height=120&width=120&version=1&type=avif&q=80",
        "أفلام عربية" to "https://shahid.mbc.net/mediaObject/1b602d47-8d03-4891-903d-af20aa5c0fc0?height=120&width=120&version=1&type=avif&q=80",
        "أفلام أجنبية" to "https://shahid.mbc.net/mediaObject/07058ba8-5a90-4421-9cca-181ba9a83edf?height=120&width=120&version=1&type=avif&q=80"
    )

    Column {
        Text(
            text = "اختر فئاتك المفضلة",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "اختر حتى 5 فئات تفضلها",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(32.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(categories) { (name, url) ->
                CategoryGridItem(
                    name = name,
                    imageUrl = url,
                    isSelected = selected.contains(name),
                    onClick = { viewModel.toggleCategory(name) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarSelectionSheet(
    selectedUrl: String,
    onAvatarSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val maleAvatars = listOf(
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-4/original/Male-4.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-3/original/Male-3.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-2/original/Male-2.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-6/original/Male-6.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-5/original/Male-5.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-11/original/Male-11.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-16/original/Male-16.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Male/Male-17/original/Male-17.png?height=550&width=550&croppingPoint=&version=1&type=avif"
    )

    val femaleAvatars = listOf(
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-7a/original/Female-7a.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-5/original/Female-5.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-9/original/Female-9.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-8/original/Female-8.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-19/original/Female-19.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-21/original/Female-21.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-15/original/Female-15.png?height=550&width=550&croppingPoint=&version=1&type=avif",
        "https://shahid.mbc.net/mediaObject/avatar-v3/Female/Female-2/original/Female-2.png?height=550&width=550&croppingPoint=&version=1&type=avif"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1F2937),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.2f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "اختر صورتك الرمزية",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                "ذكور",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(maleAvatars) { url ->
                    AvatarItem(url = url, isSelected = selectedUrl == url, onClick = { onAvatarSelect(url) })
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                "إناث",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(femaleAvatars) { url ->
                    AvatarItem(url = url, isSelected = selectedUrl == url, onClick = { onAvatarSelect(url) })
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun AvatarItem(url: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .background(if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.05f))
            .clickable { onClick() }
            .padding(if (isSelected) 3.dp else 0.dp)
            .clip(CircleShape)
            .background(Color(0xFF1F2937)),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(CinematixCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DemographicSection(title: String, content: @Composable () -> Unit) {
    Column {
        Text(text = title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
fun ChoiceChip(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.Black else Color.White,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun CategoryGridItem(name: String, imageUrl: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.05f))
                .border(
                    width = 2.dp,
                    color = if (isSelected) CinematixCyan else Color.Transparent,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CinematixCyan.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = name,
            color = if (isSelected) CinematixCyan else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ContentGridItem(item: Content, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                width = 2.dp,
                color = if (isSelected) CinematixCyan else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = item.poster,
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        if (isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinematixCyan.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CinematixCyan, modifier = Modifier.size(32.dp))
            }
        }
    }
}

// -----------------------------------------------------------
// Reused Components from previous implementation
// -----------------------------------------------------------

@Composable
fun ProfileTabContent(
    onNavigate: (String) -> Unit, 
    myList: List<Content>,
    watchHistory: List<PlaybackProgress>,
    onPlayClick: (String, String) -> Unit,
    onMoreInfoClick: (PlaybackProgress) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (watchHistory.isNotEmpty()) {
            ContinueWatchingCarousel(
                items = watchHistory,
                isProfileMode = true,
                onItemClick = onPlayClick,
                onMoreInfoClick = onMoreInfoClick
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigate("my_list") }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "قائمتي", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }

            Text(
                text = "عرض الكل",
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onNavigate("my_list") }
            )
        }

        if (myList.isEmpty()) {
            EmptyGlassState(
                icon = Icons.Default.BookmarkBorder,
                message = "قائمتك فارغة. أضف مسلسلاتك وأفلامك المفضلة للرجوع إليها لاحقاً.",
                modifier = Modifier.padding(horizontal = 16.dp),
                height = 190.dp
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(myList) { item ->
                    MyListCard(item, onClick = { 
                        val encodedType = android.net.Uri.encode(item.type)
                        onNavigate("details_screen/${item.safeId}?contentType=$encodedType") 
                    })
                }
            }
        }
    }
}

@Composable
fun EmptyGlassState(icon: ImageVector, message: String, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 140.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .ultraGlassMorphism(RoundedCornerShape(16.dp), baseAlpha = 0.12f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = message, color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, lineHeight = 22.sp)
        }
    }
}

@Composable
fun MyListCard(item: Content, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .width(130.dp)
            .height(190.dp)
            .ultraGlassMorphism(RoundedCornerShape(16.dp), baseAlpha = 0.15f)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.poster).crossfade(true).build(),
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun AccountSettingsContent(onNavigate: (String) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        SettingsGroup(title = "إدارة الحساب") {
            SettingItemRow(icon = Icons.Default.Person, title = "معلومات الحساب") { onNavigate("account_management") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Settings, title = "الإعدادات") { onNavigate("settings") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Password, title = "الوضع الآمن للأطفال") { onNavigate("parental_control") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Download, title = "التنزيلات") { onNavigate("downloads") }
        }

        Spacer(modifier = Modifier.height(24.dp))

        SettingsGroup(title = "المساعدة والدعم") {
            SettingItemRow(icon = Icons.Default.SupportAgent, title = "مركز خدمة العملاء") { onNavigate("help_center") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Description, title = "الشروط والأحكام") { onNavigate("terms_conditions") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.PrivacyTip, title = "سياسة الخصوصية") { onNavigate("privacy_policy") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Warning, title = "إخلاء المسؤولية") { onNavigate("disclaimer") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = Icons.Default.Info, title = "عن التطبيق") { onNavigate("about_us") }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun TabItem(title: String, isSelected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(if (isSelected) Modifier.glassMorphism(RoundedCornerShape(12.dp), baseAlpha = 0.3f) else Modifier.clip(RoundedCornerShape(12.dp)))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = title, color = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f), fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = title, color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 12.dp, start = 4.dp))
        Column(modifier = Modifier.fillMaxWidth().glassMorphism(RoundedCornerShape(20.dp), baseAlpha = 0.15f)) { content() }
    }
}

@Composable
fun SettingItemRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp, horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = title, color = Color.White.copy(alpha = 0.95f), fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * سطر الحساب في أعلى الملف الشخصي: من هو المسجَّل الآن، أو مدخل إلى الدخول.
 * التطبيق كان يعرض ملف الضيف فقط ولا يذكر حساب Firebase إطلاقاً.
 */
@Composable
private fun AccountSessionCard(
    email: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.AccountCircle,
            contentDescription = null,
            tint = CinematixCyan,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (email == null) "لم تسجّل الدخول" else "مسجَّل الدخول",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = email ?: "سجّل الدخول لتصلك قائمتك على كل أجهزتك",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(onClick = if (email == null) onSignIn else onSignOut) {
            Text(
                text = if (email == null) "تسجيل الدخول" else "خروج",
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ProfileSwitchRow(name: String, isKids: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.SwitchAccount,
            contentDescription = null,
            tint = CinematixCyan,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isKids) "ملف أطفال" else "تبديل الملف",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AccountNoticeRow(
    showCompleteSetup: Boolean,
    showVerify: Boolean,
    onCompleteSetup: () -> Unit,
    onVerify: () -> Unit
) {
    if (!showCompleteSetup && !showVerify) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = CinematixYellow,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (showCompleteSetup) "أكمل إعداد ملفك" else "بريدك غير مؤكَّد",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (showCompleteSetup) "الاسم والصورة، أو تخطَّ الآن"
                else "أرسلنا رابطاً عند التسجيل، ويمكن إرساله مرة أخرى",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
        TextButton(onClick = if (showCompleteSetup) onCompleteSetup else onVerify) {
            Text(
                text = if (showCompleteSetup) "أكمل" else "أرسل",
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
