package com.cinematixapp.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cinematixapp.app.network.CinematixAnalytics
import com.cinematixapp.app.ui.onboarding.OnboardingScreen
import com.cinematixapp.app.ui.account.AccountManagementScreen
import com.cinematixapp.app.ui.account.AccountScreen
import com.cinematixapp.app.ui.account.ProfilePickerScreen
import com.cinematixapp.app.ui.account.ProfileCreationFlow
import com.cinematixapp.app.ui.account.ProfileFlowMode
import com.cinematixapp.app.ui.account.ParentalControlScreen
import com.cinematixapp.app.ui.auth.LoginScreen
import com.cinematixapp.app.ui.auth.SignupScreen
import com.cinematixapp.app.ui.coming_soon.ComingSoonScreen
import com.cinematixapp.app.ui.components.CinematixBottomNavigation
import com.cinematixapp.app.ui.components.CinematixNavigationRail
import com.cinematixapp.app.ui.components.NavigationRailWidth
import com.cinematixapp.app.ui.components.DiagnosticsOverlay
import com.cinematixapp.app.ui.components.ErrorSurfaceHost
import com.cinematixapp.app.ui.navigation.Routes
import com.cinematixapp.app.ui.navigation.navigateTab
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.cinematixapp.app.ui.components.CinematixSideMenu
import com.cinematixapp.app.ui.components.NoInternetScreen
import com.cinematixapp.app.ui.details.DetailsScreen
import com.cinematixapp.app.ui.downloads.DownloadsScreen
import com.cinematixapp.app.ui.details.DetailsViewModel
import com.cinematixapp.app.ui.details.DetailsViewModelFactory
import com.cinematixapp.app.ui.exploremore.ExploreMoreScreen
import com.cinematixapp.app.ui.home.HomeScreen
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.home.SpecialFeaturesScreen
import com.cinematixapp.app.ui.kids.KidsScreen
import com.cinematixapp.app.ui.movies.MoviesScreen
import com.cinematixapp.app.ui.mylist.MyListScreen
import com.cinematixapp.app.ui.notifications.NotificationDetailScreen
import com.cinematixapp.app.ui.notifications.NotificationsScreen
import com.cinematixapp.app.ui.notifications.NotificationsViewModel
import com.cinematixapp.app.ui.player.PlayerScreen
import com.cinematixapp.app.ui.ramadan.RamadanScreen
import com.cinematixapp.app.ui.search.SearchScreen
import com.cinematixapp.app.ui.search.SearchViewModel
import com.cinematixapp.app.ui.series.SeriesScreen
import com.cinematixapp.app.ui.settings_and_info.AboutScreen
import com.cinematixapp.app.ui.settings_and_info.ContactUsScreen
import com.cinematixapp.app.ui.settings_and_info.DisclaimerScreen
import com.cinematixapp.app.ui.settings_and_info.HelpCenterScreen
import com.cinematixapp.app.ui.settings_and_info.PrivacyPolicyScreen
import com.cinematixapp.app.ui.settings_and_info.TermsScreen
import com.cinematixapp.app.ui.settings_and_info.SettingsScreen
import com.cinematixapp.app.ui.support.RequestContentScreen
import com.cinematixapp.app.ui.system.MaintenanceScreen
import com.cinematixapp.app.ui.system.UpdateScreen
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixTheme
import com.cinematixapp.app.ui.viewall.ViewAllScreen
import com.cinematixapp.app.utils.ConnectivityObserver
import com.cinematixapp.app.utils.GlobalPriorityManager
import com.cinematixapp.app.utils.NetworkConnectivityObserver
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import com.cinematixapp.app.util.appLayoutDirection

/**
 * مقطع مسار لا يكون فارغاً أبداً.
 *
 * `view_all/عنوان//?…` مقطعان فارغان يصنعان `//` فلا يطابق المسار أي وجهة،
 * والصفوف المدمجة مثل «أحدث الإضافات» بلا نوع ولا تصنيف أصلاً. البديل حرف
 * واحد يُقرأ في الوجهة كـ«بلا نوع» بدل أن يفشل التنقّل بصمت.
 */
private fun routeSegment(value: String?): String =
    Uri.encode(value?.takeIf { it.isNotBlank() } ?: "_")

class MainActivity : ComponentActivity() {

    /**
     * اللغة تُقرأ قبل أن يُنشأ أي مورد: اختيار المستخدم أولاً، ثم لغة الجهاز،
     * ثم العربية. بلا هذا يظهر التطبيق بلغة الجهاز أولاً ثم يقفز.
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.cinematixapp.app.util.AppLanguage.wrap(newBase))
        // إعادة الإنشاء بعد تبديل اللغة تمرّ من هنا: اللغة تُثبَّت للعملية أيضاً
        com.cinematixapp.app.util.AppLanguage.applyDefaultLocale(newBase)
    }

    // متغير لتتبع ما إذا كان المشغل قيد العرض حالياً
    var isPlayerScreenActive = false

    private var isVideoReady by mutableStateOf(false)
    private var isInitialDataLoaded by mutableStateOf(false)
    var isVideoPlaying by mutableStateOf(false)
    private var splashPlayer: ExoPlayer? = null

    // نية الفتح (إشعار/تذكير) كحالة: onNewIntent يحدّثها فتُقرأ حتى لو كان النشاط مفتوحاً
    private val deepLinkIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()

        if (savedInstanceState == null) {
            prepareSplashPlayer()
        }

        super.onCreate(savedInstanceState)

        val homeViewModel: HomeViewModel by viewModels()

        // مسار الفتح لا ينتظر الشبكة: الكتالوج مقروء من القرص في ContentRepository،
        // والتحديث يبدأ بعد أول رسم للشاشة.
        lifecycleScope.launch(Dispatchers.IO) {
            // بلا معالج استثناءات في هذا النطاق، أي خطأ هنا يقتل العملية.
            // كل نداء معزول، وفشله لا يمنع البقية
            try {
                homeViewModel.setPreferencesManager(PreferencesManager.getInstance(applicationContext))
            } catch (e: Exception) {
                Log.e("MainActivity", "setPreferencesManager failed: ${e.message}")
            }
            try {
                homeViewModel.checkConnectivity(applicationContext)
            } catch (e: Exception) {
                Log.e("MainActivity", "checkConnectivity failed: ${e.message}")
            }
            isInitialDataLoaded = true
            Log.d("MainActivity", "Start path ready (local data only)")
            try {
                homeViewModel.prefetchAll(applicationContext)
            } catch (e: Exception) {
                Log.e("MainActivity", "prefetchAll failed: ${e.message}")
            }
        }

        if (savedInstanceState == null) {
            splashScreen.setKeepOnScreenCondition { !isVideoReady }
            splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
                splashScreenViewProvider.remove()
                splashPlayer?.let { player ->
                    player.seekTo(0)
                    player.volume = 0.4f
                    player.playWhenReady = true
                }
            }
        } else {
            isVideoReady = true
        }

        enableEdgeToEdge()

        if (savedInstanceState == null) deepLinkIntent.value = intent

        setContent {
            CinematixTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = CinematixBackground
                ) {
                    CinematixApp(
                        onVideoReady = { isVideoReady = true },
                        isInitialDataLoaded = isInitialDataLoaded,
                        splashPlayer = splashPlayer,
                        deepLinkIntent = deepLinkIntent.value,
                        onDeepLinkConsumed = { deepLinkIntent.value = null },
                        onSplashFinished = {
                            lifecycleScope.launch {
                                delay(850.milliseconds)
                                splashPlayer?.stop()
                                splashPlayer?.release()
                                splashPlayer = null
                            }
                        }
                    )
                }
            }
        }
    }


    override fun onResume() {
        super.onResume()
        splashPlayer?.play()
        // الإعدادات والأقسام تُقرأ من سوبابيز عند العودة للواجهة لا بعد ثلاث دقائق
        com.cinematixapp.app.data.AppForeground.noteResume()
    }

    override fun onPause() {
        super.onPause()
        splashPlayer?.pause()
    }

    @OptIn(UnstableApi::class)
    private fun prepareSplashPlayer() {
        val player = ExoPlayer.Builder(this).build().apply {
            // بالمعرّف لا بالاسم النصي: المرجع النصي لا يراه مُقلّم الموارد،
            // فحُذف الفيديو من حزمة الإصدار وظهرت شاشة سوداء بلا سبب ظاهر
            val videoUri = "android.resource://$packageName/${R.raw.splash_video}".toUri()
            val mediaItem = MediaItem.fromUri(videoUri)
            setMediaItem(mediaItem)
            repeatMode = Player.REPEAT_MODE_OFF
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING

            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    isVideoReady = true
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e("MainActivity", "Splash video error: ${error.message}")
                    isVideoReady = true
                    isInitialDataLoaded = true
                }
            })

            prepare()
            volume = 0f
            playWhenReady = false
        }
        splashPlayer = player
    }

    override fun onDestroy() {
        super.onDestroy()
        splashPlayer?.release()
        splashPlayer = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkIntent.value = intent
    }
}

@Composable
fun CinematixApp(
    onVideoReady: () -> Unit,
    isInitialDataLoaded: Boolean,
    splashPlayer: ExoPlayer?,
    onSplashFinished: () -> Unit,
    deepLinkIntent: Intent? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    var showSplash by remember { mutableStateOf(splashPlayer != null) }
    val preferencesManager = remember { PreferencesManager.getInstance(context) }
    var showOnboarding by remember { mutableStateOf(false) }
    var isFirstLaunch by remember { mutableStateOf(preferencesManager.isFirstLaunch()) }
    val isOverlayVisible = showSplash || showOnboarding
    var hasVideoStarted by remember { mutableStateOf(false) }

    val connectivityObserver = remember { NetworkConnectivityObserver(context) }
    // observe() تبني تدفقاً جديداً في كل تركيب، وكل تدفق يسجّل مراقب شبكة
    // جديداً عند جمعه: يُثبَّت مرة واحدة
    val networkStatusFlow = remember(connectivityObserver) { connectivityObserver.observe() }
    val networkStatus by networkStatusFlow.collectAsState(
        initial = ConnectivityObserver.Status.Available
    )

    var lastDisconnectTime by remember { mutableLongStateOf(0L) }
    var showNoInternetScreen by remember { mutableStateOf(false) }
    var staleDismissed by remember { mutableStateOf(false) }

    var isProfileSetupActive by remember { mutableStateOf(false) }

    val homeViewModel: HomeViewModel = viewModel(viewModelStoreOwner = LocalActivity.current as ComponentActivity)
    // البحث بنفس النمط تماماً: مالك المتجر هو النشاط، فتبديل التاب لا يفقد
    // ما كتبه. كان `by viewModels()` في onCreate فلا يُرى داخل setContent
    val searchViewModel: SearchViewModel =
        viewModel(viewModelStoreOwner = LocalActivity.current as ComponentActivity)

    val maintenanceConfig by homeViewModel.maintenanceConfig.collectAsState()
    val catalogStale by homeViewModel.catalogStale.collectAsState()

    // تحديث الشبكة بعد أول إطار، فيتحدث المحتوى في مكانه دون شاشة انتظار
    LaunchedEffect(Unit) {
        withFrameNanos { }
        homeViewModel.fetchFreshHomeData()
    }

    LaunchedEffect(hasVideoStarted) {
        if (!hasVideoStarted) {
            delay(10.seconds) // زيادة المهلة لتجنب الإغلاق المبكر في الأجهزة الضعيفة
            if (showSplash && !hasVideoStarted) {
                Log.w("CinematixApp", "Splash safety timeout reached, finishing splash قسرياً")
                // شرط إبقاء شاشة النظام هو !isVideoReady، ولم يكن يُضبط هنا
                // إطلاقاً: المهلة كانت تُخفي شاشة التطبيق ويبقى النظام ممسكاً
                onVideoReady()
                showSplash = false
                if (isFirstLaunch) {
                    showOnboarding = true
                } else {
                    onSplashFinished()
                }
            }
        }
    }

    LaunchedEffect(maintenanceConfig) {
        if (maintenanceConfig?.isMaintenance == true) {
            showSplash = false
            onSplashFinished()
        }
    }

    LaunchedEffect(networkStatus) {
        if (networkStatus == ConnectivityObserver.Status.Lost ||
            networkStatus == ConnectivityObserver.Status.Unavailable) {
            if (lastDisconnectTime == 0L) {
                lastDisconnectTime = System.currentTimeMillis()
            }
            delay(5.seconds)
            showNoInternetScreen = true
        } else {
            lastDisconnectTime = 0L
            showNoInternetScreen = false
        }
    }

    val activity = context as? ComponentActivity

    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, arguments ->
            val route = destination.route ?: "home"
            val screenKey = when {
                route.startsWith("details_screen") -> {
                    val contentId = arguments?.getString("contentId") ?: ""
                    "details_$contentId"
                }
                else -> route
            }
            GlobalPriorityManager.setActiveScreen(screenKey)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    LaunchedEffect(deepLinkIntent) {
        deepLinkIntent?.let { intent ->
            // إشعار التنزيل يفتح التنزيلات لا الرئيسية: الإشعار يخصّ عملاً على
            // الجهاز، وفتحه على الرئيسية يجعل المستخدم يبحث عن مكان آخر
            if (intent.getBooleanExtra("open_downloads", false)) {
                navController.navigate("downloads") { launchSingleTop = true }
                onDeepLinkConsumed()
                return@let
            }
            // مفتاحان: إشعاراتنا المحلية تكتب CONTENT_ID، وإشعار النظام (خلفية أو
            // تطبيق مغلق) يسلّم بيانات FCM بأسمائها كما أُرسلت: contentId. بلا
            // هذا الاحتياط كان الضغط على إشعار النظام يفتح التطبيق ولا يفتح العمل
            val contentId = intent.getStringExtra("CONTENT_ID")
                ?: intent.getStringExtra("contentId")
            // التسجيل قبل التفريع: إشعار بلا عمل مرتبط لا يتنقّل، لكنه يجب أن
            // يظهر في قائمة الإشعارات، وكان داخل فرع المعرّف فلا يُسجَّل أبداً
            recordOpenedNotification(context, intent, contentId.orEmpty())
            if (!contentId.isNullOrEmpty()) {
                val openComments = intent.getBooleanExtra("OPEN_COMMENTS", false) ||
                    intent.getStringExtra("openComments") == "true"
                val parentCommentId = intent.getStringExtra("PARENT_COMMENT_ID")
                    ?: intent.getStringExtra("parentCommentId")

                // لا تأخير قبل الملاحة: الـLaunchedEffect يعمل بعد أول تركيب
                // للشاشة، فـNavController جاهز، والتأخير كان يترك اللمسة بلا أثر
                val encodedId = Uri.encode(contentId)
                // حلقة بعينها في الإشعار: الموسم يُمرَّر مع المسار
                val seasonNumber = intent.getIntExtra("SEASON_NUMBER", -1).takeIf { it > 0 }
                    ?: intent.getStringExtra("seasonNumber")?.toIntOrNull()?.takeIf { it > 0 }
                val episodeNumber = intent.getIntExtra("EPISODE_NUMBER", -1).takeIf { it > 0 }
                    ?: intent.getStringExtra("episodeNumber")?.toIntOrNull()?.takeIf { it > 0 }

                var route = "details_screen/$encodedId"
                val params = ArrayList<String>()
                if (openComments) {
                    params.add("openComments=true")
                    if (!parentCommentId.isNullOrEmpty()) {
                        // بلا ترميز، معرّف فيه & أو = يقطع المسار ويُفقد التعليق
                        params.add("parentCommentId=${Uri.encode(parentCommentId)}")
                    }
                }
                seasonNumber?.let { params.add("season=$it") }
                episodeNumber?.let { params.add("episode=$it") }
                if (params.isNotEmpty()) route += "?" + params.joinToString("&")

                // إشعار يفتح التطبيق بارداً كان ينادي navigate قبل أن يمتلك
                // الـNavController رسمه، فيرمي استثناءً ويُفقد الفتح
                withTimeoutOrNull(8_000) {
                    while (navController.currentDestination == null) delay(50)
                }
                if (navController.currentDestination == null) {
                    Log.w("MainActivity", "Deep link dropped: navigation graph not ready")
                    onDeepLinkConsumed()
                    return@LaunchedEffect
                }
                navController.navigate(route) {
                    popUpTo("home") { saveState = true }
                    launchSingleTop = true
                    // استعادة حالة قديمة لوجهة تفاصيل كانت تُظهر شاشة سابقة
                    // بدل المحتوى المطلوب
                    restoreState = false
                }
                onDeepLinkConsumed()
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        var hasNotificationPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            )
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { isGranted ->
                hasNotificationPermission = isGranted
                if (isGranted) {
                    FirebaseMessaging.getInstance().subscribeToTopic("all_users")
                }
            }
        )

        LaunchedEffect(Unit) {
            if (!hasNotificationPermission) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                FirebaseMessaging.getInstance().subscribeToTopic("all_users")
            }
        }
    } else {
        LaunchedEffect(Unit) {
            FirebaseMessaging.getInstance().subscribeToTopic("all_users")
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        // `?: "home"` كان يجعل أي null لحظي — ومكدس بلا entry أثناء الفكّ
        // يعطي destination هو الـgraph وroute = null — يعني «الرئيسية»،
        // فتُصدَّق الفقاعة وتتحرك إليها والمحتوى لم يتغيّر بعد. نحتفظ بآخر
        // route حقيقي بدل افتراض الرئيسية
        var lastRealRoute by remember { mutableStateOf("home") }
        val routeNow = navBackStackEntry?.destination?.route
        SideEffect {
            if (routeNow != null && routeNow != lastRealRoute) lastRealRoute = routeNow
        }
        val currentRoute = routeNow ?: lastRealRoute
        // سطح الخطأ يحتاج أن يعرف أين وقع: تُنشر الشاشة والمكدس هنا
        SideEffect { ErrorReporter.route = currentRoute }
        // currentRoute داخل LaunchedEffect(navController) كان يُقرأ من تركيب
        // الإطلاق: المفتاح لا يتغيّر، فتبقى أول قيمة هي المسجَّلة أبداً.
        // الغلاف يُقرأ عند كل تحديث للمكدس، فيُسجَّل المسار الحقيقي
        val currentRouteLatest = rememberUpdatedState(currentRoute)
        LaunchedEffect(navController) {
            navController.currentBackStack.collect { entries ->
                val stack = entries.joinToString(" > ") { it.destination.route ?: "?" }
                ErrorReporter.backStack = stack
                ErrorReporter.noteNavigation(currentRouteLatest.value, stack)
            }
        }
        // خطأ الجلسة السابقة (قبل قيام الواجهة) يظهر مرة واحدة
        LaunchedEffect(Unit) { ErrorReporter.consumePending(context) }

        // راية الأطفال تُقرأ للعرض فقط (شاشة التفاصيل)، ولا تُستعمل للحجز على
        // الملاحة: الطفل يستخدم التطبيق كله — الحساب والإعدادات والتنزيلات
        // تُفتح طبيعياً، والمحتوى وحده هو ما يُفلتر. الحجز كان يجعل الرئيسية
        // شاشة نهائية لا خروج منها
        val kidsOnly by com.cinematixapp.app.data.ContentRepository.getInstance()
            .kidsOnlyFlow.collectAsStateWithLifecycle()
        // الوضع الآمن (PIN) وحده يحجز الملاحة. ملف الطفل ليس وضعاً: يبقى في
        // التطبيق العادي ويصل حسابه ويبدّل الملفات، والمحتوى هو ما يُفلتر
        val kidsLocked by com.cinematixapp.app.data.ContentRepository.getInstance()
            .kidsLockedFlow.collectAsStateWithLifecycle()
        LaunchedEffect(kidsLocked, currentRoute) {
            if (!kidsLocked) return@LaunchedEffect
            val allowed = currentRoute.startsWith("kids") ||
                currentRoute.startsWith("details_screen") ||
                currentRoute.startsWith("player") ||
                currentRoute == "maintenance" ||
                currentRoute == "login" ||
                currentRoute == "signup" ||
                currentRoute == "onboarding"
            if (!allowed) {
                navController.navigate("kids") {
                    // في الوضع الآمن وحده: الرئيسية تُزال من المكدس، فالرجوع
                    // من شاشة الطفل لا يعود إلى الكتالوج الكامل
                    popUpTo("home") { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        // الاستطلاع الدوري يعمل في المقدمة فقط: لا يحمل حالة تُبنى من جديد،
        // فإيقافه في الخلفية توفير صافٍ بلا كلفة إعادة ربط
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        com.cinematixapp.app.data.DataSource.get().setForeground(true)
                        // نبضة الجلسة عند كل عودة إلى المقدمة: جهاز مفتوح
                        // بلا نبضة لا يلاحظ أنه أُنهي من جهاز آخر
                        kotlinx.coroutines.MainScope().launch(Dispatchers.IO) {
                            com.cinematixapp.app.data.SessionRegistry.heartbeat(context)
                        }
                    }
                    Lifecycle.Event.ON_STOP ->
                        com.cinematixapp.app.data.DataSource.get().setForeground(false)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

        val notificationsViewModel: NotificationsViewModel = viewModel()

        val userId by homeViewModel.userId.collectAsState()
        val fcmToken by homeViewModel.fcmToken.collectAsState()
        val userName by homeViewModel.userNameFlow.collectAsState(initial = stringResource(R.string.guest_user))

        LaunchedEffect(maintenanceConfig) {
            maintenanceConfig?.let { config ->
                if (config.isMaintenance) {
                    if (currentRoute != "maintenance") {
                        navController.navigate("maintenance") {
                            // popUpTo(0) كان يزيل الرئيسية أيضاً، فيبقى المكدس
                            // بلا نقطة بداية ولا يعمل بعدها أي تنقّل
                            popUpTo("maintenance") { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                } else {
                    if (currentRoute == "maintenance") {
                        navController.navigateTab(Routes.HOME)
                    }
                }
            }
        }

        // نبضة واحدة فقط، تعمل أثناء ظهور التطبيق وتتوقف في الخلفية.
        val heartbeatOwner = LocalLifecycleOwner.current
        // يُحلّ هنا: اللامدا أدناه ليست composable
        val guestLabel = stringResource(R.string.guest_user)
        LaunchedEffect(userId, userName, heartbeatOwner) {
            heartbeatOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    CinematixAnalytics.sendHeartbeat(
                        context = context,
                        userId = userId ?: "guest",
                        userName = userName ?: guestLabel,
                        currentScreenName = GlobalPriorityManager.activeScreen.value ?: "home"
                    )
                    delay(30.seconds)
                }
            }
        }

        LaunchedEffect(userId, fcmToken) {
            if (!userId.isNullOrEmpty() && !fcmToken.isNullOrEmpty()) {
                homeViewModel.syncFcmToken(userId.orEmpty(), fcmToken.orEmpty())
            }
        }

        // رمز FCM لم يكن يُقرأ في أي مكان: كان يُخزَّن فقط إذا أرسله فايربيس من
        // نفسه (onNewToken)، فجهاز سجّل قبل جاهزية الخدمة، أو خرج ثم دخل بعد
        // deleteToken، يبقى بلا رمز أو برمز ميت، ولا يجد الإرسال إلى جهاز بعينه
        // صفّاً. هنا يُقرأ عند الإقلاع وبعد كل دخول. جهاز بلا خدمات Play أو
        // رفض الإشعارات: ثلاث محاولات متباعدة ثم توقف، لا حلقة ولا حجب للواجهة.
        val prefsForToken = remember { PreferencesManager.getInstance(context) }
        LaunchedEffect(userId) {
            if (userId.isNullOrEmpty()) return@LaunchedEffect
            val waitsMs = longArrayOf(0L, 5_000L, 20_000L)
            for ((attempt, waitMs) in waitsMs.withIndex()) {
                if (waitMs > 0L) delay(waitMs)
                val token = withContext(Dispatchers.IO) {
                    runCatching {
                        com.google.android.gms.tasks.Tasks.await(
                            FirebaseMessaging.getInstance().token,
                            15L,
                            java.util.concurrent.TimeUnit.SECONDS
                        )
                    }.getOrNull()
                }
                if (!token.isNullOrEmpty()) {
                    prefsForToken.saveFcmToken(token)
                    Log.d("MainActivity", "FCM token read and stored (attempt ${attempt + 1})")
                    return@LaunchedEffect
                }
                Log.w("MainActivity", "FCM token not available (attempt ${attempt + 1}/${waitsMs.size})")
            }
            Log.w("MainActivity", "FCM token never arrived; device-targeted push stays off until next launch")
        }

        val onNavigateToDestination: (String) -> Unit = remember(navController) {
            { route ->
                when {
                    // كل تاب بنفس السطر، والرئيسية ليست استثناءً. الحالة
                    // التي يجب أن تبقى تعيش في الـViewModel لا في الـentry
                    route in Routes.tabs -> navController.navigateTab(route)
                    else -> navController.navigate(route)
                }
            }
        }

        val onNavigateFromSearch: (String) -> Unit = remember(navController, onNavigateToDestination) {
            { route ->
                val subPagesFromSearch = listOf("explore_more", "view_all", "kids", "ramadan", "coming_soon")
                val topLevelRoutes = listOf("home", "movies", "series", "account")

                if (subPagesFromSearch.any { route.startsWith(it) }) {
                    navController.navigate(route)
                } else if (topLevelRoutes.contains(route)) {
                    onNavigateToDestination(route)
                } else {
                    navController.navigate(route)
                }
            }
        }

        var canShowUpdate by remember { mutableStateOf(false) }
        LaunchedEffect(currentRoute, isOverlayVisible) {
            if (!isOverlayVisible && currentRoute == "home") {
                delay(1.seconds)
                canShowUpdate = true
            }
        }

        // الفحص عند الإقلاع وعند كل عودة إلى الواجهة، لا مرة واحدة لكل عملية:
        // صفّ نُشر والتطبيق مفتوح لم يكن يُرى إلا بإغلاقه وإعادة فتحه
        val lifecycleOwnerForUpdate = androidx.lifecycle.compose.LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwnerForUpdate) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    try {
                        val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                        homeViewModel.checkForAppUpdate(context, packageInfo.versionName ?: "")
                    } catch (e: Exception) {
                        Log.e("CinematixApp", "Error checking for update: ${e.message}")
                    }
                }
            }
            lifecycleOwnerForUpdate.lifecycle.addObserver(observer)
            onDispose { lifecycleOwnerForUpdate.lifecycle.removeObserver(observer) }
        }

        val topLevelRoutes = listOf("home", "movies", "series", "search", "account")
        val isProfileOrSubPage = currentRoute.contains("profile", ignoreCase = true) ||
                currentRoute.contains("create", ignoreCase = true) ||
                currentRoute.contains("edit", ignoreCase = true) ||
                currentRoute.contains("manage", ignoreCase = true) ||
                currentRoute.contains("step", ignoreCase = true)

        // مصدر الزجاج: محتوى الصفحات يُسجَّل في طبقة خاصة، والشريط يقرأ منها.
        // الشريط نفسه خارج المصدر، فلا يمكن أن يرسم نفسه مرتين
        val hazeState = remember { HazeState() }
        // طبقة تُسجَّل عند الطلب فقط، وتُقرأ لقطةً مجمَّدة عند النزول لعدسة
        // التكبير (مقابل RepaintBoundary في glass_nav.dart:139-160).
        // الشاشة كاملة: تصوير منطقة صغيرة بـ`record(size)` أعاد طبقة
        // فاضية على الجهاز فصارت الفقاعة سوداء، فرجعنا للطريقة التي
        // كانت تعمل — السرعة بعد الحاجة الشغّالة
        val shotLayer = rememberGraphicsLayer()
        // التسجيل يعمل فقط حين يطلبه الشريط عند اللمس، لا طوال الوقت
        val shotActive = remember { mutableStateOf(false) }

        val showBottomBar = !isOverlayVisible &&
                currentRoute in topLevelRoutes &&
                !isProfileOrSubPage &&
                !isProfileSetupActive

        // الشاشات العريضة تأخذ شريطاً جانبياً بدل شريط الأسفل، والمحتوى يُزاح
        // بعرضه فلا يغطي أول بطاقة. العتبة ٨٤٠dp: تابلت بالوضع الأفقي أو
        // عمودي، وفولدابل مفتوح. الهاتف لا يمرّ من هنا أبداً
        val windowWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
        val wideLayout = windowWidthDp >= 840
        val showRail = showBottomBar && wideLayout
        val railSpace = if (showRail) NavigationRailWidth else 0.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (shotActive.value) {
                        shotLayer.record { this@drawWithContent.drawContent() }
                    }
                    drawContent()
                }
        ) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isOverlayVisible && currentRoute in listOf("home", "movies", "series", "kids", "ramadan"),
                scrimColor = Color.Transparent,
                drawerContent = {
                    CinematixSideMenu(
                        currentRoute = currentRoute,
                        onNavigate = { route ->
                            scope.launch { drawerState.close() }
                            onNavigateToDestination(route)
                        },
                        onClose = { scope.launch { drawerState.close() } }
                    )
                }
            ) {
                Scaffold(
                    containerColor = CinematixBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    // شريط الكتالوج القديم في topBar: يأخذ مساحته ويضغط المحتوى
                    // عبر innerPadding، فلا يغطي بطاقة ولا آخر صف
                    topBar = {
                        if (catalogStale && currentRoute in topLevelRoutes && !staleDismissed) {
                            StaleCatalogBanner(
                                onRetry = {
                                    staleDismissed = false
                                    homeViewModel.retryCatalog()
                                },
                                onDismiss = { staleDismissed = true }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        val topTabs = listOf("home", "movies", "series", "search", "account")
                        NavHost(
                            navController = navController,
                            startDestination = "home",
                            // تشخيص: بلا hazeSource على الـNavHost وحده. الشريط
                            // لا يزال يستخدم hazeState كما هو. عكسيّ بسطر واحد
                            modifier = Modifier.fillMaxSize().padding(start = railSpace),
                            // بلا انتقالات مخصّصة: وجهة واحدة مركَّبة في أي
                            // لحظة. الشفافية هنا مقصودة
                            enterTransition = { EnterTransition.None },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { ExitTransition.None }
                        ) {
                            composable("home") { entry ->
                                // أول سطر في جسم الوجهة: التركيب نفسه، لا أثر
                                // مؤجَّل ولا تسمية يدوية — الـroute الحقيقي
                                val destRoute = entry.destination.route ?: "home"
                                ErrorReporter.noteScreenShown(destRoute)
                                ErrorReporter.enterDestination(destRoute)
                                DisposableEffect(entry) {
                                    onDispose { ErrorReporter.exitDestination(destRoute) }
                                }
                                HomeScreen(
                                    // نفس الـViewModel على مستوى النشاط: entry
                                    // جديد لكل ضغطة، لكن البيانات لا تُجلب
                                    // مرتين ولا يظهر هيكل عظمي في وجهه
                                    viewModel = homeViewModel,
                                    onNavigate = onNavigateToDestination,
                                    onItemClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            requestPlayerLandscape(context)
                                            navController.navigate("player/$encodedId/$type?resume=true") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("movies") { entry ->
                                // أول سطر في جسم الوجهة: التركيب نفسه، لا أثر
                                // مؤجَّل ولا تسمية يدوية — الـroute الحقيقي
                                val destRoute = entry.destination.route ?: "movies"
                                ErrorReporter.noteScreenShown(destRoute)
                                ErrorReporter.enterDestination(destRoute)
                                DisposableEffect(entry) {
                                    onDispose { ErrorReporter.exitDestination(destRoute) }
                                }
                                MoviesScreen(
                                    onItemClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            requestPlayerLandscape(context)
                                            navController.navigate("player/$encodedId/$type?resume=true") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigate = onNavigateToDestination,
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("series") { entry ->
                                // أول سطر في جسم الوجهة: التركيب نفسه، لا أثر
                                // مؤجَّل ولا تسمية يدوية — الـroute الحقيقي
                                val destRoute = entry.destination.route ?: "series"
                                ErrorReporter.noteScreenShown(destRoute)
                                ErrorReporter.enterDestination(destRoute)
                                DisposableEffect(entry) {
                                    onDispose { ErrorReporter.exitDestination(destRoute) }
                                }
                                SeriesScreen(
                                    onItemClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            requestPlayerLandscape(context)
                                            navController.navigate("player/$encodedId/$type?resume=true") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onNavigate = onNavigateToDestination,
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("search") { entry ->
                                // أول سطر في جسم الوجهة: التركيب نفسه، لا أثر
                                // مؤجَّل ولا تسمية يدوية — الـroute الحقيقي
                                val destRoute = entry.destination.route ?: "search"
                                ErrorReporter.noteScreenShown(destRoute)
                                ErrorReporter.enterDestination(destRoute)
                                DisposableEffect(entry) {
                                    onDispose { ErrorReporter.exitDestination(destRoute) }
                                }
                                SearchScreen(
                                    viewModel = searchViewModel,
                                    onItemClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onBack = { navController.popBackStack() },
                                    onNavigate = onNavigateFromSearch
                                )
                            }
                            composable(
                                route = "search?fromSpecialPage={fromSpecialPage}",
                                arguments = listOf(
                                    navArgument("fromSpecialPage") { type = NavType.BoolType; defaultValue = false }
                                )
                            ) { backStackEntry ->
                                val fromSpecialPage = backStackEntry.arguments?.getBoolean("fromSpecialPage") ?: false
                                SearchScreen(
                                    viewModel = searchViewModel,
                                    hideBottomBar = fromSpecialPage,
                                    onItemClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            val encodedType = routeSegment(type)
                                            navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onBack = { navController.popBackStack() },
                                    onNavigate = onNavigateFromSearch
                                )
                            }
                            composable(
                                route = "explore_more/{title}/{type}/{category}?kids={kids}&ramadan={ramadan}",
                                arguments = listOf(
                                    navArgument("title") { type = NavType.StringType },
                                    navArgument("type") { type = NavType.StringType },
                                    navArgument("category") { type = NavType.StringType },
                                    navArgument("kids") { type = NavType.BoolType; defaultValue = false },
                                    navArgument("ramadan") { type = NavType.BoolType; defaultValue = false }
                                )
                            ) { backStackEntry ->
                                val title = backStackEntry.arguments?.getString("title") ?: ""
                                val type = backStackEntry.arguments?.getString("type")
                                val category = backStackEntry.arguments?.getString("category")
                                val kids = backStackEntry.arguments?.getBoolean("kids") ?: false
                                val ramadan = backStackEntry.arguments?.getBoolean("ramadan") ?: false

                                ExploreMoreScreen(
                                    title = title,
                                    type = type,
                                    category = category,
                                    kidsMode = kids,
                                    ramadanMode = ramadan,
                                    onBackClick = { navController.popBackStack() },
                                    onItemClick = { id, typeParam ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = Uri.encode(typeParam)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable("coming_soon") {
                                ComingSoonScreen(
                                    onNavigate = { route ->
                                        when (route) {
                                            "search" -> navController.navigate("search?fromSpecialPage=true") {
                                                launchSingleTop = true
                                            }
                                            "back" -> navController.popBackStack()
                                            else -> onNavigateToDestination(route)
                                        }
                                    },
                                    onItemClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        requestPlayerLandscape(context)
                                        navController.navigate("player/$encodedId/$type") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("account") { entry ->
                                // أول سطر في جسم الوجهة: التركيب نفسه، لا أثر
                                // مؤجَّل ولا تسمية يدوية — الـroute الحقيقي
                                val destRoute = entry.destination.route ?: "account"
                                ErrorReporter.noteScreenShown(destRoute)
                                ErrorReporter.enterDestination(destRoute)
                                DisposableEffect(entry) {
                                    onDispose { ErrorReporter.exitDestination(destRoute) }
                                }
                                AccountScreen(
                                    onNavigate = onNavigateToDestination,
                                    onPlayClick = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            requestPlayerLandscape(context)
                                            navController.navigate("player/$encodedId/$type?resume=true") {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onSetupToggle = { isActive -> isProfileSetupActive = isActive }
                                )
                            }
                            composable("request_content") {
                                RequestContentScreen(
                                    onBack = { navController.popBackStack() },
                                    onNavigateToProfile = {
                                        navController.navigate("account") {
                                            popUpTo("home") { saveState = true }
                                        }
                                    }
                                )
                            }
                            composable("ramadan") {
                                RamadanScreen(
                                    onNavigate = { route ->
                                        when (route) {
                                            "search" -> navController.navigate("search?fromSpecialPage=true") {
                                                launchSingleTop = true
                                            }
                                            "back" -> navController.popBackStack()
                                            else -> onNavigateToDestination(route)
                                        }
                                    },
                                    onItemClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        requestPlayerLandscape(context)
                                        navController.navigate("player/$encodedId/$type") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("kids") {
                                KidsScreen(
                                    onNavigate = { route ->
                                        when (route) {
                                            "search" -> navController.navigate("search?fromSpecialPage=true") {
                                                launchSingleTop = true
                                            }
                                            "back" -> navController.popBackStack()
                                            else -> onNavigateToDestination(route)
                                        }
                                    },
                                    onItemClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onPlayClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        requestPlayerLandscape(context)
                                        navController.navigate("player/$encodedId/$type") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onDetailsClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onViewAllClick = { title, type, category, kids, ramadan, showBadge, items, sourceType, contentType, selectedContentIds ->
                                        homeViewModel.setSelectedSectionItems(items)
                                        val encodedTitle = Uri.encode(title)
                                        val encodedType = routeSegment(type)
                                        val encodedCategory = routeSegment(category)
                                        val encodedSourceType = Uri.encode(sourceType ?: "latest")
                                        val encodedContentType = Uri.encode(contentType ?: "automatic")
                                        val encodedIds = Uri.encode(if (!selectedContentIds.isNullOrEmpty()) selectedContentIds.joinToString(",") else "none")
                                        navController.navigate("view_all/$encodedTitle/$encodedType/$encodedCategory?kids=$kids&ramadan=$ramadan&showBadge=$showBadge&sourceType=$encodedSourceType&contentType=$encodedContentType&selectedContentIds=$encodedIds") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                            composable("my_list") {
                                MyListScreen(
                                    onBack = { navController.popBackStack() },
                                    onItemClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onExploreClick = {
                                        navController.navigateTab(Routes.HOME)
                                    }
                                )
                            }
                            composable("downloads") {
                                DownloadsScreen(
                                    onBack = { navController.popBackStack() },
                                    onPlay = { id, type ->
                                        if (id.isNotEmpty()) {
                                            val encodedId = Uri.encode(id)
                                            // الرابط المسجَّل للتنزيل يُمرَّر كما تفعل
                                            // صفحة العمل: بلا رابط كان المشغّل يحلّ
                                            // العمل من الكتالوج فيُرفض، والملف على الجهاز
                                            val recordedUrl =
                                                com.cinematixapp.app.data.DownloadsRepository
                                                    .sourceUrlFor(id, type)
                                            val route = if (!recordedUrl.isNullOrBlank()) {
                                                "player/$encodedId/$type?url=${Uri.encode(recordedUrl)}&resume=true"
                                            } else {
                                                "player/$encodedId/$type?resume=true"
                                            }
                                            requestPlayerLandscape(context)
                                            navController.navigate(route) {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onBrowse = {
                                        navController.navigate("search") { launchSingleTop = true }
                                    }
                                )
                            }
                            composable("notifications") {
                                NotificationsScreen(
                                    viewModel = notificationsViewModel,
                                    onBack = { navController.popBackStack() },
                                    onNotificationClick = { id ->
                                        navController.navigate("notification_detail/$id")
                                    },
                                    // إشعار يحمل عملاً يفتح العمل مباشرة، لا صفحة وسيطة
                                    onOpenContent = { contentId ->
                                        navController.navigate("details_screen/${Uri.encode(contentId)}")
                                    }
                                )
                            }
                            composable(
                                route = "notification_detail/{notificationId}",
                                arguments = listOf(navArgument("notificationId") { type = NavType.IntType })
                            ) { backStackEntry ->
                                val id = backStackEntry.arguments?.getInt("notificationId") ?: 0
                                NotificationDetailScreen(
                                    notificationId = id,
                                    viewModel = notificationsViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenContent = { contentId ->
                                        navController.navigate("details_screen/${Uri.encode(contentId)}")
                                    }
                                )
                            }
                            composable("account_management") {
                                AccountManagementScreen(onBackClick = { navController.popBackStack() })
                            }
                            composable("settings") {
                                SettingsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("device_management") {
                                com.cinematixapp.app.ui.settings_and_info.SessionsScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            // الأجهزة والجلسات: الشاشة كانت موجودة بلا مدخل
                            composable("sessions") {
                                com.cinematixapp.app.ui.settings_and_info.SessionsScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("parental_control") {
                                ParentalControlScreen(
                                    onBack = { navController.popBackStack() },
                                    // من الوضع الآمن إلى تفاصيل العمل: كانت الشاشة
                                    // تستقبل النقرات بلامبدات فارغة فلا يفتح شيء
                                    onContentClick = { contentId, contentType ->
                                        val encodedId = Uri.encode(contentId)
                                        val encodedType = routeSegment(contentType)
                                        // مسار خاص بالوضع الآمن: التفاصيل تبقى داخله
                                        navController.navigate("kids_details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable("special_features") {
                                SpecialFeaturesScreen(onBack = { navController.popBackStack() })
                            }
                            composable("contact_us") {
                                ContactUsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("help_center") {
                                HelpCenterScreen(onBack = { navController.popBackStack() })
                            }
                            composable("privacy_policy") {
                                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                            }
                            composable("terms_conditions") {
                                TermsScreen(onBack = { navController.popBackStack() })
                            }
                            composable("about_us") {
                                AboutScreen(onBack = { navController.popBackStack() })
                            }
                            composable("disclaimer") {
                                DisclaimerScreen(onBack = { navController.popBackStack() })
                            }
                            composable("maintenance") {
                                MaintenanceScreen(
                                    onRefresh = { homeViewModel.refreshContent() },
                                    onBack = { /* Disabled in maintenance */ }
                                )
                            }
                            composable("login") {
                                LoginScreen(
                                    onNavigateToSignup = { navController.navigate("signup") },
                                    // الدخول يمرّ على «من يشاهد؟» كما في الموقع
                                    onLoginSuccess = { navController.navigate("profiles") { popUpTo("login") { inclusive = true } } },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("signup") {
                                SignupScreen(
                                    onNavigateToLogin = { navController.navigate("login") },
                                    // التسجيل يمرّ على التوجيه ثم الرئيسية
                                    onSignupSuccess = { navController.navigate("onboarding") { popUpTo("signup") { inclusive = true } } },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("onboarding") {
                                // بعد التسجيل: الملف موجود بالاسم الأول، وهذه
                                // خطوات التفضيل التي تظهر مرة واحدة فقط
                                ProfileCreationFlow(
                                    mode = ProfileFlowMode.FirstRun,
                                    onDone = {
                                        navController.navigateTab(Routes.HOME)
                                    },
                                    onCancel = {
                                        navController.navigateTab(Routes.HOME)
                                    }
                                )
                            }
                            // منتقي «من يشاهد؟». لا يفترض وجود ملف، ووصوله من شاشة
                            // الحساب يُربط في الدفعة التالية مع بوابتها
                            composable("profiles") {
                                ProfilePickerScreen(
                                    onBack = { navController.popBackStack() },
                                    onSelected = {
                                        navController.navigateTab(Routes.HOME)
                                    }
                                )
                            }
                            composable(
                                route = "view_all/{title}/{type}/{category}?kids={kids}&ramadan={ramadan}&showBadge={showBadge}&sourceType={sourceType}&contentType={contentType}&selectedContentIds={selectedContentIds}",
                                arguments = listOf(
                                    navArgument("title") { type = NavType.StringType },
                                    navArgument("type") { type = NavType.StringType },
                                    navArgument("category") { type = NavType.StringType },
                                    navArgument("kids") { type = NavType.BoolType; defaultValue = false },
                                    navArgument("ramadan") { type = NavType.BoolType; defaultValue = false },
                                    navArgument("showBadge") { type = NavType.BoolType; defaultValue = false },
                                    navArgument("sourceType") { type = NavType.StringType; defaultValue = "latest" },
                                    navArgument("contentType") { type = NavType.StringType; defaultValue = "automatic" },
                                    navArgument("selectedContentIds") { type = NavType.StringType; defaultValue = "none" }
                                )
                            ) { backStackEntry ->
                                val title = backStackEntry.arguments?.getString("title") ?: ""
                                val type = backStackEntry.arguments?.getString("type")
                                val category = backStackEntry.arguments?.getString("category")
                                val kids = backStackEntry.arguments?.getBoolean("kids") ?: false
                                val ramadan = backStackEntry.arguments?.getBoolean("ramadan") ?: false
                                val showBadge = backStackEntry.arguments?.getBoolean("showBadge") ?: false
                                val sourceType = backStackEntry.arguments?.getString("sourceType") ?: "latest"
                                val contentType = backStackEntry.arguments?.getString("contentType") ?: "automatic"
                                val selectedContentIds = backStackEntry.arguments?.getString("selectedContentIds")
                                val initialContent by homeViewModel.selectedSectionItems.collectAsState()

                                ViewAllScreen(
                                    title = title,
                                    type = type,
                                    category = category,
                                    kidsMode = kids,
                                    ramadanMode = ramadan,
                                    showEpisodeBadge = showBadge,
                                    sourceType = sourceType,
                                    initialContent = initialContent,
                                    contentType = contentType,
                                    selectedContentIdsCsv = selectedContentIds,
                                    onBackClick = { navController.popBackStack() },
                                    onItemClick = { id, typeParam ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = Uri.encode(typeParam)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType")
                                    }
                                )
                            }
                            composable(
                                route = "details_screen/{contentId}?openComments={openComments}&parentCommentId={parentCommentId}&contentType={contentType}&season={season}&episode={episode}",
                                arguments = listOf(
                                    navArgument("contentId") { type = NavType.StringType },
                                    navArgument("openComments") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                    navArgument("parentCommentId") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    },
                                    navArgument("contentType") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    },
                                    navArgument("season") {
                                        type = NavType.IntType
                                        defaultValue = -1
                                    },
                                    navArgument("episode") {
                                        type = NavType.IntType
                                        defaultValue = -1
                                    }
                                )
                            ) { backStackEntry ->
                                val contentId = backStackEntry.arguments?.getString("contentId") ?: ""
                                val contentType = backStackEntry.arguments?.getString("contentType")
                                val seasonArg = backStackEntry.arguments?.getInt("season") ?: -1
                                val episodeArg = backStackEntry.arguments?.getInt("episode") ?: -1
                                val detailsViewModel: DetailsViewModel = viewModel(
                                    factory = DetailsViewModelFactory(context, contentId)
                                )
                                DetailsScreen(
                                    contentId = contentId,
                                    viewModel = detailsViewModel,
                                    contentType = contentType,
                                    // جلسة الطفل لا مسار الشاشة: رابط عميق أو
                                    // إشعار إلى عمل غير مسموح لا يحمل الوسيط
                                    sessionKids = kidsOnly,
                                    initialSeasonNumber = seasonArg.takeIf { it > 0 },
                                    initialEpisodeNumber = episodeArg.takeIf { it > 0 },
                                    onBackClick = { navController.popBackStack() },
                                    onContentClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("details_screen/$encodedId?contentType=$encodedType")
                                    },
                                    onPlayClick = { id, type, url, isResume, _ ->
                                        val route = com.cinematixapp.app.data.PlayerRoute.build(
                                            id = id,
                                            type = type,
                                            url = url,
                                            isResume = isResume,
                                            contentId = contentId
                                        )
                                        requestPlayerLandscape(context)
                                        navController.navigate(route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onContinueWatchingClick = { id, type, seriesId ->
                                        if (id.isNotEmpty()) {
                                            // سجلّ الحلقة يحمل معرّفها ومعرّف عملها:
                                            // كان يُمرَّر معرّف الحلقة مكان العمل،
                                            // فيُقرأ صفّ بمعرّف حلقة ولا يوجد
                                            val route = com.cinematixapp.app.data.PlayerRoute.build(
                                                id = id,
                                                type = type,
                                                isResume = true,
                                                contentId = seriesId
                                            )
                                            requestPlayerLandscape(context)
                                            navController.navigate(route) {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    onNavigateToAccount = {
                                        navController.navigate("account") {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                            // تفاصيل من داخل الوضع الآمن: نفس الشاشة بلا حساب
                            // وبلا تعليقات، وكل تنقّل منها يبقى في مسار الأطفال
                            composable(
                                route = "kids_details_screen/{contentId}?contentType={contentType}",
                                arguments = listOf(
                                    navArgument("contentId") { type = NavType.StringType },
                                    navArgument("contentType") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                )
                            ) { backStackEntry ->
                                val contentId = backStackEntry.arguments?.getString("contentId") ?: ""
                                val contentType = backStackEntry.arguments?.getString("contentType")
                                val detailsViewModel: DetailsViewModel = viewModel(
                                    factory = DetailsViewModelFactory(context, contentId)
                                )
                                DetailsScreen(
                                    contentId = contentId,
                                    viewModel = detailsViewModel,
                                    contentType = contentType,
                                    // جلسة الطفل لا مسار الشاشة: رابط عميق أو
                                    // إشعار إلى عمل غير مسموح لا يحمل الوسيط
                                    sessionKids = kidsOnly,
                                    onBackClick = { navController.popBackStack() },
                                    onContentClick = { id, type ->
                                        val encodedId = Uri.encode(id)
                                        val encodedType = routeSegment(type)
                                        navController.navigate("kids_details_screen/$encodedId?contentType=$encodedType") {
                                            launchSingleTop = true
                                        }
                                    },
                                    onPlayClick = { id, type, url, isResume, _ ->
                                        // نفس مدخلات كل مسار تشغيل: العمل والحلقة
                                        val route = com.cinematixapp.app.data.PlayerRoute.build(
                                            id = id,
                                            type = type,
                                            url = url,
                                            isResume = isResume,
                                            contentId = contentId
                                        )
                                        requestPlayerLandscape(context)
                                        navController.navigate(route) { launchSingleTop = true }
                                    },
                                    onContinueWatchingClick = { id, type, seriesId ->
                                        if (id.isNotEmpty()) {
                                            val route = com.cinematixapp.app.data.PlayerRoute.build(
                                                id = id,
                                                type = type,
                                                isResume = true,
                                                contentId = seriesId
                                            )
                                            requestPlayerLandscape(context)
                                            navController.navigate(route) {
                                                launchSingleTop = true
                                            }
                                        }
                                    },
                                    // لا يصل إلى الحساب من هنا: الباب يبقى مغلقاً
                                    onNavigateToAccount = { },
                                    kidsMode = true
                                )
                            }
                            composable(
                                route = "player/{id}/{type}?url={url}&resume={resume}&content={content}",
                                arguments = listOf(
                                    navArgument("id") { type = NavType.StringType },
                                    navArgument("type") { type = NavType.StringType },
                                    navArgument("url") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    },
                                    navArgument("resume") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    },
                                    // معرّف العمل يُمرَّر مع الحلقة: المشغّل لا
                                    // يخمّنه من كائن مشترك ولا من آخر اختيار
                                    navArgument("content") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                )
                            ) { backStackEntry ->
                                val id = backStackEntry.arguments?.getString("id") ?: ""
                                val type = backStackEntry.arguments?.getString("type") ?: ""
                                val url = backStackEntry.arguments?.getString("url")
                                val resume = backStackEntry.arguments?.getBoolean("resume") ?: false
                                val contentArg = backStackEntry.arguments?.getString("content")

                                PlayerScreen(
                                    id = id,
                                    type = type,
                                    videoUrl = url,
                                    isResume = resume,
                                    contentId = contentArg,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }

                        // تلاشٍ أسفل الشاشة: المحتوى يذوب تحت الشريط العائم بدل
                        // أن يُقطع بحدّه. الشريط يبقى زجاجاً، والنصف الظاهر من
                        // بوستر خلفه يتلاشى في لون الصفحة فلا يُقرأ عطلاً
                        // التلاشي لمن يمرّر محتواه تحت الشريط فقط. حسابي
                        // (وغيره) يحجز مساحة سفلية للشريط، فالتلاشي عنده لا
                        // يذيب محتوى بل يرسم شريطاً بلون الصفحة فوق تدرّجها
                        // — وهو «الخلفية العالية» التي رآها. الرئيسية تحتاجه
                        // لأن صفوفها تصل إلى الحافة
                        val fadeBehindNav = showBottomBar && !wideLayout &&
                            currentRoute in setOf("home", "movies", "series", "search")
                        AnimatedVisibility(
                            visible = fadeBehindNav,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            // ارتفاع التلاشي بقدر الشريط لا أكثر: 196dp كانت
                            // تغطي نصف شاشة حسابي بلون الصفحة، فتُقرأ خلفيةً
                            // عاليةً تغطي المحتوى. الشريط 74dp، والتلاشي فوقه
                            // 30dp، فينتهي حيث ينتهي الشريط
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            0.55f to CinematixBackground.copy(alpha = 0.6f),
                                            1f to CinematixBackground
                                        )
                                    )
                            )
                        }

                        // الشريط الجانبي: نفس الوجهات، على حافة البداية، ومكان
                        // شريط الأسفل يبقى فارغاً في هذا العرض
                        AnimatedVisibility(
                            visible = showRail,
                            modifier = Modifier.align(Alignment.CenterStart),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            CinematixNavigationRail(
                                currentRoute = currentRoute,
                                onNavigate = onNavigateToDestination
                            )
                        }

                        AnimatedVisibility(
                            visible = showBottomBar && !wideLayout,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            // بلا انزلاق: الشريط كان يهبط من خارج الشاشة عند كل
                            // ظهور، وهو ما قُرئ «البقعة بتيجي من بره الشاشة».
                            // ظهور بتلاشٍ فقط، والفقاعة تُرسم في مكانها
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            CinematixBottomNavigation(
                                currentRoute = currentRoute,
                                onNavigate = onNavigateToDestination,
                                hazeState = hazeState,
                                shotLayer = shotLayer,
                                shotActive = shotActive
                            )
                        }
                    }
                }
            }

            // بلا رابط https صالح لا شاشة إطلاقاً: زر لا يفعل شيئاً يحجب
            // التطبيق كله، وهذا أسوأ من ألا يُعرض التحديث
            if (homeViewModel.showUpdateUI && canShowUpdate &&
                !homeViewModel.updateDismissed &&
                homeViewModel.updateUrl.isNotBlank()
            ) {
                UpdateScreen(
                    onUpdateClick = { homeViewModel.startApkDownload(context, homeViewModel.updateUrl) },
                    isDownloading = homeViewModel.isDownloading,
                    isComplete = homeViewModel.isDownloadComplete,
                    progress = homeViewModel.downloadProgress,
                    sizeInfo = homeViewModel.downloadSizeInfo,
                    errorMessage = homeViewModel.updateErrorRes?.let { stringResource(it) },
                    versionName = homeViewModel.updateVersionName,
                    isForced = homeViewModel.isForceUpdate,
                    onDismiss = { homeViewModel.dismissUpdate() }
                )
            }

            val isPlayerRoute = currentRoute.startsWith("player")
            if (showNoInternetScreen && !isPlayerRoute) {
                // ما على الجهاز يُشاهد بلا شبكة: الزر يظهر بعدد التنزيلات
                // الجاهزة، ولا يظهر أصلاً إن لم يكن هناك شيء
                val offlineReadyCount by com.cinematixapp.app.data.DownloadsRepository
                    .downloads
                    .collectAsState()
                NoInternetScreen(
                    downloadedCount = offlineReadyCount.count { it.isReady },
                    onOpenDownloads = {
                        showNoInternetScreen = false
                        runCatching {
                            navController.navigate("downloads") { launchSingleTop = true }
                        }
                    },
                    onRetry = {
                        if (connectivityObserver.isCurrentlyConnected()) {
                            val disconnectionDurationSeconds = (System.currentTimeMillis() - lastDisconnectTime) / 1000
                            // بعد خمس دقائق كان الزر يجلب البيانات ولا يغلق
                            // الشاشة، فيبدو كأنه لا يفعل شيئاً
                            if (disconnectionDurationSeconds > 300) {
                                homeViewModel.prefetchAll(context)
                            }
                            showNoInternetScreen = false
                            lastDisconnectTime = 0L
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = showSplash,
                enter = fadeIn(),
                exit = fadeOut(
                    animationSpec = tween(
                        durationMillis = 800,
                        easing = FastOutSlowInEasing
                    )
                ) + scaleOut(
                    targetScale = 1.15f,
                    animationSpec = tween(
                        durationMillis = 800,
                        easing = FastOutSlowInEasing
                    )
                )
            ) {
                SplashScreen(
                    viewModel = homeViewModel,
                    splashPlayer = splashPlayer,
                    isInitialDataLoaded = isInitialDataLoaded,
                    isFirstLaunch = isFirstLaunch,
                    onVideoReady = {
                        hasVideoStarted = true
                        onVideoReady()
                    },
                    onAnimationFinished = {
                        showSplash = false
                        if (isFirstLaunch) {
                            showOnboarding = true
                        } else {
                            onSplashFinished()
                        }
                    }
                )
            }

            AnimatedVisibility(
                visible = showOnboarding,
                enter = fadeIn(animationSpec = tween(500)),
                exit = fadeOut(animationSpec = tween(500))
            ) {
                OnboardingScreen(
                    onOnboardingFinished = {
                        preferencesManager.setFirstLaunchCompleted(true)
                        isFirstLaunch = false
                        showOnboarding = false
                        onSplashFinished()
                    }
                )
            }

            // لوحة التشخيص: بلا زر ظاهر. تُفتح عند فشل الكتالوج بلا شيء
            // يُعرض، أو بضغطة مطوّلة على عنوان الرئيسية
            DiagnosticsOverlay(modifier = Modifier.align(Alignment.TopStart))

            // آخر عنصر في الجذر: يعلو كل شيء، ولا يحجب اللمس إلا على نفسه
            ErrorSurfaceHost(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun SplashScreen(
    onAnimationFinished: () -> Unit,
    onVideoReady: () -> Unit,
    isInitialDataLoaded: Boolean,
    isFirstLaunch: Boolean = false,
    viewModel: HomeViewModel = viewModel(),
    splashPlayer: ExoPlayer? = null
) {
    val isOffline by viewModel.isOffline.collectAsState()
    val context = LocalContext.current
    var videoFinished by remember { mutableStateOf(false) }
    var showOfflineUI by remember { mutableStateOf(false) }

    LaunchedEffect(videoFinished, isInitialDataLoaded, isFirstLaunch) {
        if (videoFinished) {
            if (isFirstLaunch || isInitialDataLoaded) {
                Log.d("CinematixApp", "Intro video complete (isFirstLaunch=$isFirstLaunch, isInitialDataLoaded=$isInitialDataLoaded), moving to next screen")
                onAnimationFinished()
            }
        }
    }

    LaunchedEffect(isOffline) {
        showOfflineUI = isOffline
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinematixBackground),
        contentAlignment = Alignment.Center
    ) {
        SplashVideoPlayer(
            onVideoReady = onVideoReady,
            onVideoEnd = { videoFinished = true },
            splashPlayer = splashPlayer
        )

        if (showOfflineUI) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .padding(bottom = 114.dp)
                        .padding(horizontal = 32.dp)
                ) {
                    Text(
                        text = stringResource(R.string.offline_message),
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, lineHeight = 24.sp
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { viewModel.retryConnection(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier.height(54.dp).widthIn(min = 220.dp)
                    ) {
                        Text(text = stringResource(R.string.common_retry), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun SplashVideoPlayer(
    onVideoReady: () -> Unit,
    onVideoEnd: () -> Unit,
    splashPlayer: ExoPlayer?
) {
    val context = LocalContext.current

    val exoPlayer = remember {
        splashPlayer ?: ExoPlayer.Builder(context).build().apply {
            val videoUri = "android.resource://${context.packageName}/${R.raw.splash_video}".toUri()
            val mediaItem = MediaItem.fromUri(videoUri)
            setMediaItem(mediaItem)
            repeatMode = Player.REPEAT_MODE_OFF
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                Log.d("CinematixApp", "Splash video first frame rendered")
                onVideoReady()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onVideoEnd()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.e("CinematixApp", "Splash player error: ${error.message}")
                // خطأ بعد أول إطار لا يبلغ STATE_ENDED أبداً، فتبقى شاشة
                // البداية معلّقة: الخطأ يُعامل كنه��ية الفيديو
                onVideoReady()
                onVideoEnd()
            }
        }

        exoPlayer.addListener(listener)

        if (exoPlayer.playbackState == Player.STATE_ENDED) onVideoEnd()

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                useController = false
                controllerAutoShow = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = {
            if (it.player != exoPlayer) {
                it.player = exoPlayer
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * شريط «الكتالوج لا يتحدث». يعيش في topBar داخل Scaffold، فيأخذ مساحته
 * ويضغط المحتوى عبر innerPadding بدل أن يغطي بطاقة أو آخر صف.
 */
@Composable
private fun StaleCatalogBanner(onRetry: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // الحافة إلى الحافة مع Scaffold بلا insets: بلا هذا السطر يقف
            // الشريط تحت شريط الحالة وخلف الساعة
            .statusBarsPadding()
            .background(Color(0xFF1C1C1E))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.stale_content),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.common_retry),
            color = CinematixCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable { onRetry() }
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.error_surface_hide),
            color = CinematixCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable { onDismiss() }
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp)
        )
    }
}

/**
 * يسجّل الإشعار الذي فُتح من قائمة الإشعارات المحلية.
 *
 * onMessageReceived لا يعمل حين يعرض النظام الإشعار بنفسه (التطبيق في الخلفية
 * أو مغلق)، فكانت شاشة الإشعارات تبقى فارغة بينما الدرج ممتلئ. هنا يُسجَّل ما
 * ضغط عليه المستخدم فعلاً. التسجيل الكامل يحتاج قراراً: إما الإرسال بلا كتلة
 * notification ليصل كل شيء إلى onMessageReceived، أو قائمة تُقرأ من الخادم.
 */
/**
 * الوضع الأفقي يُطلب قبل الانتقال إلى المشغل، لا بعده.
 *
 * الطلب من داخل شاشة المشغل يصل بعد أن تُركَّب أول لقطة، فتُرى لقطة عمودية ثم
 * يدور الجهاز. هنا يبدأ الدوران مع الانتقال نفسه، فلا يوجد إطار عمودي يُرى.
 */
private fun requestPlayerLandscape(context: android.content.Context) {
    (context as? android.app.Activity)?.requestedOrientation =
        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}

fun recordOpenedNotification(context: android.content.Context, intent: Intent, contentId: String) {
    val title = intent.getStringExtra("title") ?: intent.getStringExtra("TITLE") ?: return
    val message = intent.getStringExtra("message") ?: intent.getStringExtra("body") ?: ""
    val image = intent.getStringExtra("image") ?: intent.getStringExtra("picture")
    val dao = com.cinematixapp.app.data.local.AppDatabase
        .getDatabase(context.applicationContext).notificationDao()
    CoroutineScope(Dispatchers.IO).launch {
        runCatching {
            dao.insertNotification(
                com.cinematixapp.app.data.local.NotificationEntity(
                    title = title,
                    message = message,
                    imageUrl = image,
                    timestamp = System.currentTimeMillis(),
                    isRead = true,
                    contentId = contentId
                )
            )
        }.onFailure { Log.w("MainActivity", "notification record failed: ${it.message}") }
    }
}
