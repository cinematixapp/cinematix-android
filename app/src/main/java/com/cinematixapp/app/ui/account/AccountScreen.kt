package com.cinematixapp.app.ui.account

import com.cinematixapp.app.util.categoryLabel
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.widget.Toast
import android.content.Intent
import android.net.Uri
import com.cinematixapp.app.ui.components.CinematixBottomNavigation
import com.cinematixapp.app.ui.components.BundledImage
import com.cinematixapp.app.ui.components.BundledImages
import com.cinematixapp.app.ui.components.shimmerBrush
import com.cinematixapp.app.ui.components.CinematixPrimaryButton
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.WatchlistSync
import com.cinematixapp.app.data.PlaybackProgress
import com.cinematixapp.app.data.YouTubeStreams
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import com.cinematixapp.app.ui.auth.AccountGateScreen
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
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

@Composable
fun AccountScreen(
    onNavigate: (String) -> Unit,
    onPlayClick: (String, String) -> Unit = { _, _ -> },
    onSetupToggle: (Boolean) -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val brandFirst = stringResource(R.string.brand_first)
    val brandSecond = stringResource(R.string.brand_second)
    val context = LocalContext.current
    val myList by viewModel.myList.collectAsState()
    val watchHistory by viewModel.watchHistory.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val userAvatarPrefs by viewModel.userAvatar.collectAsState()
    // حقول صفحة معلوماتي الشخصية: تُقرأ هنا لعرض تنبيه الإكمال في حسابي
    val userLastName by viewModel.userLastName.collectAsState()
    val userGender by viewModel.userGender.collectAsState()
    val userBirthYear by viewModel.userBirthYear.collectAsState()
    val userBirthMonth by viewModel.userBirthMonth.collectAsState()
    val userEmail by viewModel.userEmail.collectAsState()
    val isInitialLoading by viewModel.isInitialLoading.collectAsState()
    val setupCompleted by viewModel.setupCompleted.collectAsState()

    // الجلسة هي مصدر الحالة الحقيقية، لا ملف الضيف المحلي. تُقرأ من
    // AccountSession: جلسة Supabase إن وُجدت، وإلا Firebase لمن ما زال عليها.
    // لا قراءة مباشرة من Firebase هنا، فلا معنى للحساب يتغيّر بتغيّر الموضع
    val sessionIdentity by com.cinematixapp.app.data.AccountSession.identity.collectAsState()
    // null في الهوية يعني «لا جلسة» أو «لم تُقرأ بعد»، وبينهما فرق: بوابة
    // الدخول تُرسم فقط بعد أن يصبح الجواب معروفاً
    val sessionResolved by com.cinematixapp.app.data.AccountSession.resolved.collectAsState()
    val accountEmail = sessionIdentity?.email
    val emailVerified = sessionIdentity?.emailVerified == true

    // ما ينقص صفحة معلوماتي الشخصية، بأسماء الحقول كما تظهر هناك. تُعرض كتنبيه
    // في حسابي فقط لمن سجّل الدخول: لا ملف شخصي بلا حساب
    val missingPersonalInfo = buildList {
        if (userLastName.isNullOrBlank()) add(stringResource(R.string.am_last_name))
        if (userGender.isNullOrBlank()) add(stringResource(R.string.demographics_gender))
        if (userBirthYear.isNullOrBlank() || userBirthMonth.isNullOrBlank()) add(stringResource(R.string.am_section_birth))
        if (userEmail.isNullOrBlank()) add(stringResource(R.string.am_email))
    }
    val sessionScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    // الجلسة قد تُحمَّل بعد أول رسم، والدخول والخروج يغيّرانها من شاشة أخرى
    LaunchedEffect(Unit) { com.cinematixapp.app.data.AccountSession.resolve() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                sessionScope.launch { com.cinematixapp.app.data.AccountSession.resolve() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val authViewModel: com.cinematixapp.app.ui.auth.AuthViewModel = viewModel()

    // نتيجة زر إعادة الإرسال تظهر مرة واحدة ثم تُمسح، فلا تعود عند العودة
    val verificationMessage by authViewModel.verificationMessage.collectAsState()

    // نقطة الإشعار الجديد على الجرس: العدّاد من قاعدة الجهاز، ويُقرأ هنا لأن
    // الشاشة هي التي ترسم الجرس
    val unreadNotifications by produceState(0, context) {
        runCatching {
            com.cinematixapp.app.data.local.AppDatabase.getDatabase(context)
                .notificationDao().getUnreadCount().collect { value = it }
        }
    }

    // ورقة اختيار اللغة: العربية أو الإنجليزية، والعربية هي الافتراضي
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showProfilesSheet by remember { mutableStateOf(false) }
    // رمز الخروج من ملف أطفال: معرّف الملف المطلوب الانتقال إليه، ونص الخطأ
    var pendingExitId by remember { mutableStateOf<String?>(null) }
    var exitPinError by remember { mutableStateOf("") }
    if (showProfilesSheet) {
        val prefs = remember { com.cinematixapp.app.PreferencesManager.getInstance(context) }
        val profileRepo = com.cinematixapp.app.data.ProfileRepository.getInstance()
        ProfilesSheet(
            profiles = profileRepo.cachedProfiles(prefs),
            activeId = profileRepo.activeProfileId(prefs),
            deviceAvatar = userAvatarPrefs,
            onPick = { id ->
                // الخروج من ملف أطفال برمز: نفس البوابة التي في شاشة الإدارة.
                // بلا هذا كان المنتقي باباً خلفياً بلا رمز. الملف الحالي يُقرأ
                // من المخزن هنا، لأن activeProfile في هذه الشاشة يُعلَن بعدها
                val currentProfile = profileRepo.cachedProfiles(prefs)
                    .firstOrNull { it.id == profileRepo.activeProfileId(prefs) }
                val leavingKids = currentProfile?.isKids == true && id != currentProfile?.id
                val gated = prefs.hasParentalPin() ||
                    (currentProfile != null && prefs.hasProfileExitPin(currentProfile.id))
                if (leavingKids && gated) {
                    showProfilesSheet = false
                    pendingExitId = id
                } else {
                    prefs.setActiveProfile(id)
                    // هذا المسار يكتب المفتاح مباشرة ولا يمرّ بـswitchTo، فالراية
                    // تُقرأ هنا. recreate لا يعيد تشغيل Application، فبلاها بقي
                    // الملف الجديد على محتوى السابق
                    com.cinematixapp.app.data.ContentRepository.getInstance().refreshKidsMode()
                    showProfilesSheet = false
                    (context as? android.app.Activity)?.recreate()
                }
            },
            onAdd = {
                // المسار الوحيد للملفات هو صفحة الإدارة، وفيها زر الإضافة
                showProfilesSheet = false
                onNavigate("profiles")
            },
            onManage = {
                showProfilesSheet = false
                onNavigate("profiles")
            },
            onDismiss = { showProfilesSheet = false }
        )
    }
    // رمز الخروج من ملف أطفال، من المنتقي
    if (pendingExitId != null) {
        // مخزن الخروج: هذا المستوى خارج نطاق prefs الداخلي
        val exitPrefs = remember { com.cinematixapp.app.PreferencesManager.getInstance(context) }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { pendingExitId = null; exitPinError = "" },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(PremiumBackgroundGradient)) {
                PinEntryScreen(
                    title = stringResource(R.string.pp_pin_title),
                    subtitle = stringResource(
                        R.string.pp_pin_subtitle,
                        exitPrefs.getProfiles().firstOrNull {
                            it.id == exitPrefs.activeProfileId()
                        }?.name.orEmpty()
                    ),
                    onBack = { pendingExitId = null; exitPinError = "" },
                    onPinComplete = { pin ->
                        val current = exitPrefs.getProfiles()
                            .firstOrNull { it.id == exitPrefs.activeProfileId() }
                        val ok = exitPrefs.verifyParentalPin(pin) ||
                            (current != null && exitPrefs.verifyProfileExitPin(current.id, pin))
                        if (ok) {
                            val target = pendingExitId
                            pendingExitId = null
                            exitPinError = ""
                            if (target != null) {
                                exitPrefs.setActiveProfile(target)
                                com.cinematixapp.app.data.ContentRepository.getInstance().refreshKidsMode()
                                (context as? android.app.Activity)?.recreate()
                            }
                        } else {
                            exitPinError = context.getString(R.string.parental_pin_wrong)
                        }
                    },
                    error = exitPinError,
                    onDigitInput = { exitPinError = "" }
                )
            }
        }
    }

    if (showLanguageSheet) {
        LanguageSheet(
            onDismiss = { showLanguageSheet = false },
            onPick = { tag ->
                com.cinematixapp.app.util.AppLanguage.set(context, tag)
                showLanguageSheet = false
                // اللغة تُطبَّق بإعادة إنشاء النشاط، كما يفعل مفتاح الإعدادات.
                // السياق هنا قد يكون غلافاً لا النشاط نفسه، فيُفتح الغلاف أولاً
                var ctx: android.content.Context? = context
                while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) {
                    ctx = ctx.baseContext
                }
                (ctx as? android.app.Activity)?.recreate()
            }
        )
    }
    val signOutIncomplete by authViewModel.signOutIncomplete.collectAsState()

    // يُقرأ هنا لأن اللامبدا التي تعرضه ليست @Composable
    val cannotOpenLink = stringResource(R.string.account_cannot_open_link)

    // بوابة إلزامية لا تُغلق: من بقي جهازه يحمل جلسة لم تُغلق لا يمرّ إلى شاشة
    // تقرأ أو تكتب باسم الحساب السابق، ولا خيار له غير إعادة المحاولة. الجملة
    // تقول الشيء الحقيقي لا رمز خطأ.
    if (signOutIncomplete) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = androidx.compose.ui.graphics.Color(0xFF1E2432),
            title = {
                Text(
                    text = stringResource(R.string.account_signout_failed_title),
                    color = androidx.compose.ui.graphics.Color.White,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.account_signout_failed_body),
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                )
            },
            confirmButton = {
                TextButton(onClick = { authViewModel.logoutUser(context) }) {
                    Text(stringResource(R.string.account_try_again))
                }
            }
        )
    }
    LaunchedEffect(verificationMessage) {
        val messageRes = verificationMessage ?: return@LaunchedEffect
        Toast.makeText(context, context.getString(messageRes), Toast.LENGTH_SHORT).show()
        authViewModel.clearVerificationMessage()
    }

    val scope = rememberCoroutineScope()

    // الملف النشط هو مفتاح هذه الشاشة، لا اسم الجهاز: حساب مسجَّل بلا ملف
    // ليس زائراً، وزائر له ملف ليس حساباً. كلٌّ له شاشته.
    var profilesVersion by remember { mutableStateOf(0) }
    // تبديل الملف من «إدارة الملفات» لا يغيّر الهوية ولا نسخة الملفات، فكان
    // الاسم والصورة يبقيان على الملف السابق
    val profileSwitchVersion by
        ProfileRepository.getInstance().switchVersion.collectAsState()
    var activeProfile by remember {
        mutableStateOf(
            ProfileRepository.getInstance().activeProfile(PreferencesManager.getInstance(context))
        )
    }

    // The profile is re-read whenever the session changes, and it is dropped when there is no
    // session at all.
    //
    // It used to be read once, at first composition. After a sign-out the session flow said
    // "no account" while this value still held the profile from before, so the account page
    // kept rendering its content with the name «مستخدم», and the sign-in screen was only
    // reachable by leaving the tab and coming back. A value that outlives the thing it
    // describes is the same class of bug as a cached role: it is not stale data, it is a
    // different answer to the same question.
    LaunchedEffect(sessionIdentity, profilesVersion, profileSwitchVersion) {
        activeProfile = if (sessionIdentity == null) null
        else ProfileRepository.getInstance().activeProfile(PreferencesManager.getInstance(context))
    }
    // لا تُعرض شاشة «أنشئ ملفك الأول» قبل أن تُقرأ الملفات: كانت تظهر لحظة
    // بين عودة الدخول وانتهاء الجلب، فيُنشئ المستخدم ملفاً ثانياً بلا قصد
    var profilesLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(accountEmail, profilesVersion, profileSwitchVersion) {
        profilesLoaded = false
        // الهوية من نفس المصدر الذي يحكم الشاشة، لا من ذاكرة مؤقتة: جهاز خارج
        // الحساب يمرّر null بالبناء، فلا تُحدَّث ملفات الحساب السابق في
        // الأثناء بينما المسح يعمل، ولا يُنشأ ملف محلي بدل ذلك.
        ProfileRepository.getInstance().bootstrap(
            context,
            sessionIdentity?.uid
        )
        activeProfile = ProfileRepository.getInstance()
            .activeProfile(PreferencesManager.getInstance(context))
        profilesLoaded = true
    }

    // جسر بين مخزنين: الصورة قد تكون محفوظة في مفتاح الجهاز وحده (من بناء
    // سابق كتبه هناك)، فتظهر في الدائرة الكبيرة وتغيب في كل سطح يقرأ سجل
    // الملف. تُكتب مرة واحدة في السجل، فتصير الأسطح كلها على مصدر واحد.
    LaunchedEffect(activeProfile?.id, activeProfile?.avatarUrl, userAvatarPrefs) {
        val profile = activeProfile ?: return@LaunchedEffect
        val device = userAvatarPrefs
        if (profile.avatarUrl.isBlank() && !device.isNullOrBlank()) {
            viewModel.updateUserAvatar(context, device)
        }
    }

    // ثلاث تبويبات كما في اللقطة المرجعية: الملف، ثم الحساب، ثم التطبيق
    var accountTab by rememberSaveable { mutableIntStateOf(0) }
    var showAvatarSheet by remember { mutableStateOf(false) }

    var showMoreInfoSheet by remember { mutableStateOf(false) }
    var selectedContentForSheet by remember { mutableStateOf<Content?>(null) }
    var selectedSeasonForSheet by remember { mutableStateOf<com.cinematixapp.app.data.Season?>(null) }

    LaunchedEffect(Unit) {
        // الجواب يُطلب هنا صراحةً: العلامة لا تُرفع من تلقاء نفسها، وشاشة
        // الحساب قد تكون أول من يفتح بعد الإقلاع
        com.cinematixapp.app.data.AccountSession.resolve()
        viewModel.loadProfileData(context)
    }

    // سبينر التحميل يظهر مرة واحدة فقط، حين لا شيء محلي يُعرض.
    // كان يظهر مع كل تنقّل إلى «حسابي» لأن كل دخول يُنشئ ViewModel جديداً
    // يبدأ بحالة تحميل، فيُغطّى محتوى موجود أصلاً على الجهاز.
    val hasLocalProfile = remember {
        com.cinematixapp.app.PreferencesManager.getInstance(context).getProfiles().isNotEmpty()
    }
    if (!sessionResolved || (!hasLocalProfile && (isInitialLoading || !profilesLoaded))) {
        // صفحة الحساب لا تفتح على مؤشر في منتصف الشاشة: هيكل بشكل الصفحة
        // نفسها - ترويسة وصورة وصفوف - فيقرأ الفتح كتحميل لا كبطء
        AccountPageSkeleton()
    } else if (accountEmail == null) {
        // No account, no profile, and no way to make one: the gate is the whole screen, and it
        // is decided by the session rather than by whatever profile this device happens to
        // remember. The guest path that used to sit here («المتابعة بدون حساب» plus a local
        // profile with no account) is gone: a profile without an account is a list and a
        // history nobody can keep, and it is what made the sign-out state ambiguous.
        //
        // A visitor who closes the sign-up sheet lands back on this screen. Browsing does not
        // need an account - home, details and playback are the same for everyone - so what they
        // lose is the list, the history and the comments, which is what an account is for.
        AccountGateScreen(
            onSignUp = { onNavigate("signup") },
            onSignIn = { onNavigate("login") }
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
                    // المحتوى يمرّ تحت الشريط بدل أن ينتهي فوقه: الحشو السفلي
                    // على الحاوية كان يقصّ منطقة التمرير عند حدّ الشريط، فيظهر
                    // خلف الشريط لون الصفحة المسطّح (#141B29) ويُقرأ سطحاً.
                    // المساحة صارت آخر عنصر داخل التمرير نفسه، فآخر صف يبقى
                    // قابلاً للوصول والمحتوى يمرّ تحت الزجاج كما في بقية الشاشات
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Custom Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Logo (Right in RTL)
                    Text(
                        text = buildAnnotatedString {
                            withStyle(style = SpanStyle(color = Color.White)) {
                                append(brandFirst)
                            }
                            withStyle(
                                style = SpanStyle(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(CinematixCyan, CinematixGradientGreen)
                                    )
                                )
                            ) {
                                append(brandSecond)
                            }
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.weight(1f))
                    // الأيقونتان في مجموعة واحدة قريبة من الحافة، والجرس أقصى
                    // الخارج بعد أن كان الكوكب هو الخارجي: المسافة بينهما كانت
                    // توزّعها SpaceBetween على عرض الشاشة فتبدو شاسعة. التبادل
                    // يحدث وحده في العربية لأن الصف ينعكس مع اتجاه الواجهة.
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showLanguageSheet = true }) {
                            Icon(
                                imageVector = CupIcons.Language,
                                contentDescription = stringResource(R.string.account_language),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        // الجرس ونقطة الإشعار الجديد، أقصى الحافة
                        Box {
                            IconButton(onClick = { onNavigate("notifications") }) {
                                Icon(
                                    imageVector = CupIcons.NotificationsNone,
                                    contentDescription = "Notifications",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            if (unreadNotifications > 0) {
                                // النقطة خارج حدود الجرس كما في اللقطة، لا فوقه
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset(x = 6.dp, y = 6.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE53935))
                                )
                            }
                        }
                    }
                }

                // بطاقة «مسجَّل الدخول» و«تبديل الملف» و«البريد غير المؤكد»
                // انتقلت إلى تبويب «إعدادات الحساب»: هذه الشاشة للملف وما فيه،
                // لا لحالة الحساب. ويبقى هنا ما يخصّ الملف وحده
                AccountNoticeRow(
                    showCompleteSetup = !setupCompleted,
                    showVerify = false,
                    onCompleteSetup = { onNavigate("onboarding") },
                    onVerify = {}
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
                        // مصدر واحد للصورة: الملف النشط أولاً ثم مفتاح الجهاز.
                        // الدائرة الكبيرة كانت تقرأ مفتاح الجهاز وحده، فبقيت
                        // رمادية بينما الصورة موجودة على الملف
                        // مفتاح الجهاز أولاً: هو الذي يتغيّر لحظة الاختيار،
                        // والملف يُنسخ إليه عند كل تبديل ملف. العكس كان يجعل
                        // الصورة الجديدة تنتظر حتى يُغلق الحساب ويُفتح
                        val profileAvatar = activeProfile?.avatarUrl?.takeIf { it.isNotBlank() }
                        val shownAvatar = userAvatarPrefs?.takeIf { it.isNotBlank() } ?: profileAvatar
                        if (shownAvatar != null) {
                            BundledImage(
                                value = shownAvatar,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                CupIcons.Person,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(60.dp)
                            )
                        }
                    }
                    
                    // الشارة تعني «بريد مؤكَّد» لا «صورة قابلة للتعديل». كانت
                    // دائرة سماوية دائمة بينما سطر البريد يقول إنه غير مؤكَّد،
                    // فصار الشكلان يقولان الشيء نفسه: التأكيد من Firebase
                    val badgeVerified = accountEmail != null && emailVerified
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-5).dp, y = (-5).dp)
                            .zIndex(1f)
                            .size(32.dp)
                            .background(
                                if (badgeVerified) CinematixCyan else Color.White.copy(alpha = 0.18f),
                                CircleShape
                            )
                            .border(2.dp, Color(0xFF111827), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (badgeVerified) CupIcons.Check else CupIcons.Edit,
                            contentDescription = if (badgeVerified) stringResource(R.string.account_email_verified_cd) else stringResource(R.string.account_edit_picture_cd),
                            tint = if (badgeVerified) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // الاسم والشيفرون يفتحان ورقة «اختر من يشاهد الآن»، وصفحة
                // إدارة الملفات تُفتح من الزر داخلها فقط — كما في لقطة صاحب
                // الحساب. كان الشيفرون ينقل إلى صفحة الإدارة مباشرة
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showProfilesSheet = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = userName ?: stringResource(R.string.account_default_user_name),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        CupIcons.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.account_switch_profile),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                // شريط تبويبين تحت الاسم: الملف الشخصي، وإعدادات الحساب
                AccountTabRow(
                    selected = accountTab,
                    onSelect = { accountTab = it }
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (accountTab == 0) {
                    // الملف الشخصي: متابعة المشاهدة وقائمتي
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
                                    val seasonNumber = if (progress.seasonNumber > 0) progress.seasonNumber else FormatUtils.extractSeasonNumber(progress.episodeInfo)
                                    selectedSeasonForSheet = content.seasons.find { it.safeSeasonNumber == seasonNumber }
                                    showMoreInfoSheet = true
                                }
                            }
                        }
                    )
                } else {
                    // إعدادات الحساب: الصفوف الثلاثة، ثم إدارة الحساب، ثم
                    // المساعدة — كلها في تبويب واحد
                    AccountSettingsContent(
                        email = accountEmail,
                        emailVerified = emailVerified,
                        activeProfile = activeProfile,
                        onNavigate = onNavigate,
                        onSignIn = { onNavigate("login") },
                        onSignOut = { authViewModel.logoutUser(context) },
                        onVerify = { authViewModel.sendVerificationEmail() },
                        missingPersonalInfo = missingPersonalInfo
                    )
                }

                // مساحة الشريط العائم داخل التمرير: ارتفاعه 74 مع فقاعته
                // وحافة النظام تحته، فآخر صف يُسحب فوق الشريط ويُلمس
                Spacer(modifier = Modifier.height(160.dp))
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
                        // يوتيوب أيضاً يُشغَّل داخلياً: الاستخراج يجري في شاشة المشغل
                        val playsInternally = isDirectVideo || YouTubeStreams.isYouTube(trailerUrl)

                        if (playsInternally) {
                            onPlayClick(trailerUrl, "trailer")
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                android.widget.Toast.makeText(context, cannotOpenLink, android.widget.Toast.LENGTH_SHORT).show()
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
            selectedUrl = userAvatarPrefs?.takeIf { it.isNotBlank() }
                ?: activeProfile?.avatarUrl?.takeIf { it.isNotBlank() } ?: "",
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
                        imageVector = CupIcons.KeyboardArrowLeft, 
                        contentDescription = "Back", 
                        tint = Color.White
                    )
                }

                Text(
                    text = stringResource(R.string.account_setup_step, num(currentStep)),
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
                1 -> nameInput.trim().length >= com.cinematixapp.app.data.ProfileRepository.MIN_NAME
                2 -> gender != null && ageRange != null && hasChildren != null
                else -> true
            }

            CinematixPrimaryButton(
                text = if (currentStep == 3) stringResource(R.string.account_start_watching) else stringResource(R.string.profile_continue),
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
            text = stringResource(R.string.account_create_your_profile),
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.account_pick_name_and_picture),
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
                BundledImage(
                    value = avatarUrl,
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
                Icon(CupIcons.CameraAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = { showAvatarSheet = true }) {
            Text(stringResource(R.string.profile_change_avatar), color = CinematixCyan, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Name Input
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 15) viewModel.nameInput.value = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.account_name_hint), color = Color.Gray) },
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
            text = stringResource(R.string.demographics_title),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.account_demographics_subtitle),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(40.dp))

        // Gender
        DemographicSection(title = stringResource(R.string.demographics_gender)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // القيمة المحفوظة عربية، والتسمية من الموارد
                val genderChoices = listOf(
                    "ذكر" to stringResource(R.string.gender_male),
                    "أنثى" to stringResource(R.string.gender_female),
                    "أفضل عدم القول" to stringResource(R.string.gender_undisclosed)
                )
                genderChoices.forEach { (option, label) ->
                    ChoiceChip(
                        text = label,
                        isSelected = gender == option,
                        onClick = { viewModel.selectedGender.value = option }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Age
        DemographicSection(title = stringResource(R.string.demographics_age)) {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val ageChoices = listOf(
                    "أقل من 18" to stringResource(R.string.age_under_18),
                    "18-24" to stringResource(R.string.age_18_24),
                    "25-34" to stringResource(R.string.age_25_34),
                    "35-44" to stringResource(R.string.age_35_44),
                    "45+" to stringResource(R.string.age_45_plus)
                )
                ageChoices.forEach { (option, label) ->
                    ChoiceChip(
                        text = label,
                        isSelected = ageRange == option,
                        onClick = { viewModel.selectedAgeRange.value = option }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Kids
        DemographicSection(title = stringResource(R.string.account_children_q)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    text = stringResource(R.string.common_yes),
                    isSelected = hasChildren == true,
                    onClick = { viewModel.hasChildren.value = true }
                )
                ChoiceChip(
                    text = stringResource(R.string.common_no),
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
        "مسلسلات تركية" to BundledImages.token("genre_series_turkish"),
        "مسلسلات مصرية" to BundledImages.token("genre_series_egyptian"),
        "مسلسلات أجنبية" to BundledImages.token("genre_series_foreign"),
        "مسلسلات خليجية" to BundledImages.token("genre_series_gulf"),
        "أفلام عربية" to BundledImages.token("genre_films_arabic"),
        "أفلام أجنبية" to BundledImages.token("genre_films_foreign")
    )

    Column {
        Text(
            text = stringResource(R.string.account_pick_favourite_categories),
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.account_pick_up_to_5),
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
    // الصور من مصدر واحد، بصيغة png: avif لا يُفكّ في مكتبة العرض
    val maleAvatars = ProfileAvatars.male
    val femaleAvatars = ProfileAvatars.female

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
                stringResource(R.string.account_pick_avatar),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                stringResource(R.string.account_male_avatars),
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
                stringResource(R.string.account_female_avatars),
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
        BundledImage(
            value = url,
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
                        CupIcons.Add,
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
            BundledImage(
                value = imageUrl,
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
                        CupIcons.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            // الاسم المخزّن يبقى عربياً (هو ما يحفظه toggleCategory)، والمعروض بلغة التطبيق
            text = categoryLabel(name),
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
                Icon(CupIcons.CheckCircle, contentDescription = null, tint = CinematixCyan, modifier = Modifier.size(32.dp))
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
                Text(text = stringResource(R.string.account_my_list), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(CupIcons.KeyboardArrowLeft, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }

            Text(
                text = stringResource(R.string.action_see_all),
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onNavigate("my_list") }
            )
        }

        // المزامنة متوقفة: تُقال هنا فقط، حيث يظن أن قائمتك محفوظة في حسابه
        val syncAvailable by WatchlistSync.syncAvailable.collectAsState()
        if (!syncAvailable) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.account_list_local_only),
                    color = CinematixYellow,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.common_retry),
                    color = CinematixCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { WatchlistSync.authUid() }
                )
            }
        }

        if (myList.isEmpty()) {
            // البطاقة التي كانت في صفحة قائمتي: صورة خلفية صفحة الدخول على
            // اليسار، والنص وزر + عليها. صفحة قائمتي نفسها صارت نصاً بلا بطاقة
            com.cinematixapp.app.ui.mylist.MyListEmptyCollageCard(
                // «mylist» لم يكن مساراً في الرسم إطلاقاً (المسار اسمه my_list)،
                // فكانت اللمسة ترمي IllegalArgumentException. والبطاقة نفسها
                // دعوة لإضافة عمل، فوجهتها التصفح لا صفحة قائمة فارغة أخرى
                onExploreClick = { onNavigate("home") }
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
fun AccountSettingsContent(
    email: String?,
    emailVerified: Boolean,
    activeProfile: ViewingProfile?,
    onNavigate: (String) -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onVerify: () -> Unit,
    missingPersonalInfo: List<String> = emptyList()
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        val showVerify = email != null && !emailVerified

        // الصفوف الثلاثة داخل مجموعة زجاجية واحدة بدل أسطح مسطّحة منفصلة:
        // من المسجَّل الآن، وأي ملف نشط، وحالة تأكيد البريد. كل صف يفعل ما
        // كان يفعله بالضبط، وتغيّر مكانه وشكله فقط
        // تنبيه واحد فوق المجموعات، لا صف داخل قائمة الإعدادات: المستخدم يراه
        // قبل أن يمرّ على بقية الخيارات، ويختفي حين تكتمل البيانات
        if (email != null && missingPersonalInfo.isNotEmpty()) {
            PersonalInfoPrompt(
                missing = missingPersonalInfo,
                onClick = { onNavigate("account_management") }
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        SettingsGroup(title = stringResource(R.string.account_group_account)) {
            // الهوية أولاً: من المسجَّل الآن. الخروج ليس هنا بعد اليوم
            AccountSessionRow(
                email = email,
                onSignIn = onSignIn
            )
            activeProfile?.let { profile ->
                HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
                ProfileSwitchRow(
                    name = profile.name,
                    isKids = profile.isKids,
                    onClick = { onNavigate("profiles") }
                )
            }
            if (showVerify) {
                HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
                AccountEmailNoticeRow(onVerify = onVerify)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        // ما يغيّره المستخدم فعلاً، بعد الهوية
        SettingsGroup(title = stringResource(R.string.account_group_settings)) {
            SettingItemRow(icon = CupIcons.Person, title = stringResource(R.string.account_info)) { onNavigate("account_management") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Settings, title = stringResource(R.string.account_group_settings)) { onNavigate("settings") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Password, title = stringResource(R.string.account_parental)) { onNavigate("parental_control") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            // الأجهزة والجلسات: كانت الشاشة موجودة بلا مدخل إطلاقاً. مكانها
            // هنا، بين الوضع الآمن والتنزيلات، حيث يبحث صاحب الحساب عن أمنه
            SettingItemRow(icon = CupIcons.Shield, title = stringResource(R.string.account_sessions)) { onNavigate("sessions") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Download, title = stringResource(R.string.account_downloads)) { onNavigate("downloads") }
        }

        Spacer(modifier = Modifier.height(20.dp))

        SettingsGroup(title = stringResource(R.string.account_group_help)) {
            SettingItemRow(icon = CupIcons.SupportAgent, title = stringResource(R.string.account_help_center)) { onNavigate("help_center") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Description, title = stringResource(R.string.account_terms)) { onNavigate("terms_conditions") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.PrivacyTip, title = stringResource(R.string.account_privacy)) { onNavigate("privacy_policy") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Warning, title = stringResource(R.string.account_disclaimer)) { onNavigate("disclaimer") }
            HorizontalDivider(color = ShahidDividerColor, thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            SettingItemRow(icon = CupIcons.Info, title = stringResource(R.string.account_about)) { onNavigate("about_us") }
        }

        // الخروج آخر الصفحة ومنفصل عن كل ما فوقه: كان في أعلى الشاشة،
        // والمنطق في بقية التطبيق أن الخروج في الآخر
        if (email != null) {
            Spacer(modifier = Modifier.height(28.dp))
            SignOutRow(onSignOut = onSignOut)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

/**
 * شريط التبويبات الثلاثة كما في اللقطة المرجعية: المختار أبيض بنص داكن،
 * وغيره شفاف بإطار رقيق.
 */
@Composable
fun AccountTabRow(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(stringResource(R.string.account_tab_profile), stringResource(R.string.account_tab_settings))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) Color.White else Color.Transparent)
                    .border(
                        1.dp,
                        if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (isSelected) Color(0xFF2D3035) else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
            Icon(CupIcons.KeyboardArrowLeft, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * صف «من المسجَّل الآن» داخل مجموعة الحساب. الشكل صار شكل صفوف الإعدادات
 * نفسها (24dp أيقونة، 16dp فراغ، 15sp عنوان) بعد أن كان سطحاً مسطّحاً وحده.
 * الفعل لم يتغيّر: زر واحد يفتح الدخول أو يخرج.
 */
@Composable
private fun AccountSessionRow(
    email: String?,
    onSignIn: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = CupIcons.AccountCircle,
            contentDescription = null,
            tint = CinematixCyan,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (email == null) stringResource(R.string.account_signed_out) else stringResource(R.string.account_signed_in),
                color = Color.White.copy(alpha = 0.95f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = email ?: stringResource(R.string.account_sign_in_hint),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (email == null) {
            TextButton(onClick = onSignIn) {
                Text(
                    text = stringResource(R.string.account_sign_in),
                    color = CinematixCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileSwitchRow(name: String, isKids: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 14.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = CupIcons.SwitchAccount,
            contentDescription = null,
            tint = CinematixCyan,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White.copy(alpha = 0.95f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isKids) stringResource(R.string.profile_kids_badge) else stringResource(R.string.account_switch_profile),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = CupIcons.KeyboardArrowLeft,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * «تسجيل الخروج» في آخر صفحة الحساب، منفصلاً عن بقية الصفوف: هو آخر ما يفعله
 * المستخدم لا أول ما يراه. شكله زجاجي كبقية الصفحة، ولونه أحمر لأن فعله
 * لا رجعة فيه.
 */
@Composable
private fun SignOutRow(onSignOut: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFF6B6B).copy(alpha = 0.10f))
            .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable { onSignOut() }
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = CupIcons.ExitToApp,
            contentDescription = null,
            tint = Color(0xFFFF6B6B),
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.no_profile_sign_out),
            color = Color(0xFFFF6B6B),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * صف «بريدك غير مؤكَّد» داخل مجموعة الحساب: الحالة، ثم زر إعادة الإرسال
 * في سطر مستقل. العبارة كاملة لا تتّسع بجانب نصّين في صف واحد.
 */
@Composable
private fun AccountEmailNoticeRow(onVerify: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp, horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = CupIcons.Email,
                contentDescription = null,
                tint = CinematixYellow,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.account_email_unverified),
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(R.string.account_email_unverified_body),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
        }
        TextButton(onClick = onVerify, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = CupIcons.Send,
                contentDescription = null,
                tint = CinematixCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.account_resend_link),
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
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
            imageVector = CupIcons.Info,
            contentDescription = null,
            tint = CinematixYellow,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (showCompleteSetup) stringResource(R.string.account_complete_setup) else stringResource(R.string.account_email_unverified),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (showCompleteSetup) stringResource(R.string.account_complete_setup_body)
                else stringResource(R.string.account_email_unverified_body),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
        TextButton(onClick = if (showCompleteSetup) onCompleteSetup else onVerify) {
            Text(
                text = if (showCompleteSetup) stringResource(R.string.account_complete) else stringResource(R.string.account_send),
                color = CinematixCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * ورقة اختيار اللغة، كما في لقطة صاحب الحساب: عنوان في الوسط، وصفّ لكل لغة
 * باسمها على اليمين ودائرة اختيار على اليسار، وخط فاصل رفيع بينهما، وزر «حفظ»
 * أبيض في الأسفل. اللغتان المطلوبتان: العربية (الافتراضي) والإنجليزية.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSheet(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val context = LocalContext.current
    var selected by remember {
        mutableStateOf(com.cinematixapp.app.util.AppLanguage.effective(context))
    }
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
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.account_language_title),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(18.dp))

            listOf(
                com.cinematixapp.app.util.AppLanguage.ARABIC to stringResource(R.string.profile_language_arabic),
                com.cinematixapp.app.util.AppLanguage.ENGLISH to "English (En)"
            ).forEach { (tag, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = tag }
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    // دائرة الاختيار: مفرغة، والمختارة بحلقة بيضاء مملوءة من الداخل
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .border(
                                width = 2.dp,
                                color = Color.White,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected == tag) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            }

            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = { onPick(selected) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = stringResource(R.string.account_language_save),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * ورقة «اختر من يشاهد الآن»، كما في لقطة صاحب الحساب: عنوان، ثم صفّ من الدوائر -
 * «أضف ملف» وملف الأطفال والملفات القائمة - ثم زر عريض «إدارة الملفات» الذي
 * وحده ينقل إلى صفحة الإدارة.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilesSheet(
    profiles: List<com.cinematixapp.app.data.ViewingProfile>,
    activeId: String,
    /** صورة مفتاح الجهاز: احتياطي الملف النشط حتى تُكتب في سجله. */
    deviceAvatar: String? = null,
    onPick: (String) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B2027),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = Color.White.copy(alpha = 0.2f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.account_who_is_watching),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.Top
            ) {
                // أضف ملف
                ProfileCircle(label = stringResource(R.string.profile_add_title), onClick = onAdd) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            CupIcons.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                profiles.take(3).forEach { profile ->
                    ProfileCircle(
                        label = profile.name,
                        selected = profile.id == activeId,
                        onClick = { onPick(profile.id) }
                    ) {
                        if (profile.isKids) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF00C6FF), Color(0xFF7B2FF7), Color(0xFFF107A3))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "kids",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            // نفس المصدر الذي تقرأه الدائرة الكبيرة: سجل الملف،
                            // ثم مفتاح الجهاز للملف النشط، ثم الصورة الافتراضية.
                            // كان يقرأ السجل وحده فيرسم دائرة فارغة
                            val shown = profile.avatarUrl.takeIf { it.isNotBlank() }
                                ?: deviceAvatar?.takeIf { it.isNotBlank() && profile.id == activeId }
                                ?: ProfileAvatars.default
                            // BundledImage لا AsyncImage: الصورة المحفوظة معرّف
                            // نصي (res:avatar_male_4) يحلّه BundledImages إلى
                            // ملف محزوم. تمريره إلى AsyncImage كان يعني طلباً
                            // لصورة اسمها res:... لا وجود لها، فدائرة فارغة -
                            // وهو ما رآه في «اختر من يشاهد الآن» مرتين
                            BundledImage(
                                value = shown,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onManage,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_manage_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProfileCircle(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) Color.White else Color.Transparent,
                    shape = CircleShape
                )
                .clickable(onClick = onClick)
        ) { content() }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * تنبيه إكمال معلوماتي الشخصية داخل صفحة حسابي. يسمّي الحقول الناقصة بدل
 * صيغة عامة، ويختفي من نفسه حين لا ينقص شيء.
 */
@Composable
private fun PersonalInfoPrompt(missing: List<String>, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.055f))
            .border(1.dp, CinematixCyan.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // شكل إشعار: أيقونة في دائرة ملوّنة، ونقطة زرقاء كما في قائمة الإشعارات
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(CinematixCyan.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CupIcons.Person,
                contentDescription = null,
                tint = CinematixCyan,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(CinematixCyan)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.account_info_prompt_title),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.account_info_prompt_body, missing.joinToString("، ")),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(CinematixCyan.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = stringResource(R.string.account_info_prompt_cta),
                color = CinematixCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * هيكل صفحة الحساب أثناء حلّ الجلسة أو الملف: نفس شكل الصفحة، بلا مؤشر
 * يدور في المنتصف. يُبنى من نفس فرشاة اللمعان المستخدمة في بقية الشاشات.
 */
@Composable
private fun AccountPageSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PremiumBackgroundGradient)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .width(120.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(shimmerBrush())
        )
        Spacer(modifier = Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(shimmerBrush())
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Box(
                    modifier = Modifier
                        .width(140.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush())
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(90.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush())
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        repeat(5) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(shimmerBrush())
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
