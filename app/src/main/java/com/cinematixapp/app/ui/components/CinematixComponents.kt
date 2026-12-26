@file:Suppress("SpellCheckingInspection")

package com.cinematixapp.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.ui.theme.*
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import com.cinematixapp.app.utils.ultraGlassMorphism
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds

data class CinematixDrawerItemData(
    val label: String,
    val route: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val trailingEmojiUrl: String? = null
)

fun getBadgeDynamicColor(text: String): Color {
    return when {
        text.contains("الأخيرة") -> CinematixYellow
        text.contains("مدبلج مصري") -> CinematixBadgeAmber
        text.contains("مدبلج") -> CinematixBadgePurple
        text.contains("مترجم") -> CinematixBadgeEmerald
        text.contains("متاح الآن") || text.contains("حصري") -> CinematixBadgeEmerald
        text.contains("قريباً") -> CinematixBadgeAmber
        text.all { it.isDigit() } -> Color.Black
        else -> CinematixBadgeRoyalBlue
    }
}

@Composable
fun CinematixBadge(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    backgroundColor: Color? = null,
    contentColor: Color = Color.White,
    borderColor: Color? = null,
    shape: Shape = CircleShape,
    fontSize: TextUnit = 10.sp, // تم التعديل إلى 10 بناءً على اختيارك
    fontWeight: FontWeight = FontWeight.Bold,
    horizontalPadding: Dp = 6.dp,
    verticalPadding: Dp = 2.dp,
    iconSize: Dp = 10.dp, // تم التعديل إلى 10 للتناسق البصري
    iconSpacing: Dp = 3.dp
) {
    val dynamicColor = remember(text) { getBadgeDynamicColor(text) }
    val finalBgColor = backgroundColor ?: dynamicColor.copy(alpha = 0.75f)
    val finalContentColor = if (dynamicColor == CinematixYellow) Color.Black else contentColor
    val finalBorderColor = borderColor ?: dynamicColor.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(finalBgColor)
            .border(0.5.dp, finalBorderColor, shape)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = finalContentColor,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.width(iconSpacing))
            }
            Text(
                text = text,
                color = finalContentColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                letterSpacing = 0.2.sp
            )
        }
    }
}

@Composable
fun CinematixSideMenu(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onClose: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = Color.Transparent,
        drawerContentColor = Color.White,
        modifier = Modifier.width(300.dp),
        windowInsets = WindowInsets(0)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .ultraGlassMorphism(androidx.compose.ui.graphics.RectangleShape, baseAlpha = 0.15f)
                .background(Color(0xFF0F141F).copy(alpha = 0.85f))
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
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
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(0.05f))
                    ) {
                        Icon(CupIcons.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(Modifier.height(8.dp))

                val menuItems = listOf(
                    CinematixDrawerItemData("الرئيسية", "home", CinematixIcons.NavHouse, selectedIcon = CinematixIcons.NavHouseFill),
                    CinematixDrawerItemData("تصفح", "search", CinematixIcons.NavMagnifier, selectedIcon = CinematixIcons.NavMagnifier),
                    CinematixDrawerItemData("أفلام", "movies", CinematixIcons.NavFilm, selectedIcon = CinematixIcons.NavFilmFill),
                    CinematixDrawerItemData("مسلسلات", "series", CinematixIcons.NavTv, selectedIcon = CinematixIcons.NavTvFill),
                    // رمضان: هلال بنجوم من الخط نفسه (moon_stars_fill) بدل الشكل المرسوم يدوياً
                    CinematixDrawerItemData("رمضان", "ramadan", CupIcons.MoonStars),
                    CinematixDrawerItemData("الأطفال", "kids", CupIcons.AutoAwesome, trailingEmojiUrl = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f423/512.webp"),
                    CinematixDrawerItemData("قريباً", "coming_soon", CupIcons.CalendarMonth),
                    CinematixDrawerItemData("حسابي", "account", CinematixIcons.NavPerson, selectedIcon = CinematixIcons.NavPersonFill),
                    CinematixDrawerItemData("طلب محتوى", "request_content", CupIcons.PlusCircle),
                    CinematixDrawerItemData("الإشعارات", "notifications", CupIcons.NotificationsNone),
                    CinematixDrawerItemData("قائمتي", "my_list", CupIcons.BookmarkBorder)
                )

                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    menuItems.forEach { item ->
                        DrawerItemRow(
                            label = item.label,
                            icon = item.icon,
                            selectedIcon = item.selectedIcon,
                            trailingEmojiUrl = item.trailingEmojiUrl,
                            isSelected = currentRoute == item.route,
                            key = item.route,
                            onClick = {
                                onClose()
                                if (currentRoute != item.route) {
                                    onNavigate(item.route)
                                }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    "الإصدار 1.0.0",
                    modifier = Modifier.padding(24.dp).alpha(0.3f),
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun DrawerItemRow(
    label: String,
    icon: ImageVector,
    selectedIcon: ImageVector = icon,
    trailingEmojiUrl: String? = null,
    isSelected: Boolean,
    key: Any? = null,
    onClick: () -> Unit
) {
    key(key ?: label) {
        Surface(
            onClick = onClick,
            color = if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSelected) selectedIcon else icon,
                    contentDescription = null,
                    tint = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = label,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
                if (trailingEmojiUrl != null) {
                    Spacer(Modifier.width(8.dp))
                    AsyncImage(
                        model = trailingEmojiUrl,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun shimmerBrush(
    showShimmer: Boolean = true,
    targetValue: Float = 1000f,
    transition: InfiniteTransition? = null
): Brush {
    return if (showShimmer) {
        val shimmerColors = listOf(
            Color.LightGray.copy(alpha = 0.1f),
            Color.LightGray.copy(alpha = 0.3f),
            Color.LightGray.copy(alpha = 0.1f),
        )

        val actualTransition = transition ?: rememberInfiniteTransition(label = "shimmer")
        val translateAnimation = actualTransition.animateFloat(
            initialValue = 0f,
            targetValue = targetValue,
            animationSpec = infiniteRepeatable(
                animation = tween(600), repeatMode = RepeatMode.Restart
            ), label = "shimmer_translate"
        )

        remember(translateAnimation.value) {
            Brush.linearGradient(
                colors = shimmerColors,
                start = Offset.Zero,
                end = Offset(x = translateAnimation.value, y = translateAnimation.value)
            )
        }
    } else {
        remember {
            Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.Transparent),
                start = Offset.Zero,
                end = Offset.Zero
            )
        }
    }
}

@Suppress("unused")
@Composable
fun BouncingDotsIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF2196F3)
) {
    val dots = listOf(
        remember { Animatable(0f) },
        remember { Animatable(0f) },
        remember { Animatable(0f) }
    )

    dots.forEachIndexed { index, animatable ->
        LaunchedEffect(animatable) {
            delay((index * 150).milliseconds)
            animatable.animateTo(
                targetValue = -20f,
                animationSpec = infiniteRepeatable(
                    animation = tween(400, easing = LinearOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dots.forEach { animatable ->
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, animatable.value.dp.roundToPx()) }
                    .size(12.dp)
                    .background(color, CircleShape)
            )
        }
    }
}

@Composable
fun calculateMediaCardWidth(): Dp {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val screenWidth = with(density) { windowInfo.containerSize.width.toDp() }
    val horizontalPadding = 16.dp
    val gap = 8.dp
    return (screenWidth - (horizontalPadding * 2) - (gap * 1.6f)) / 2.6f
}

@Composable
fun calculateCarouselHeight(itemWidth: Dp): Dp {
    val cardHeight = itemWidth * 1.5f
    return cardHeight + 48.dp
}

@Composable
fun ShimmerMovieCard(itemWidth: Dp? = null) {
    val modifier = if (itemWidth != null) {
        Modifier.width(itemWidth).height(itemWidth * 1.5f)
    } else {
        Modifier.fillMaxWidth().aspectRatio(2f / 3f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(shimmerBrush())
    )
}

@Composable
fun CinematixHeader(
    onMenuClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    scrollState: LazyListState? = null,
    backgroundColor: Color = CinematixBackground,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {}
) {
    val alpha by remember(scrollState) {
        derivedStateOf {
            if (scrollState == null) 0f
            else {
                val scrollOffset = scrollState.firstVisibleItemScrollOffset.toFloat()
                val firstVisibleIndex = scrollState.firstVisibleItemIndex

                if (firstVisibleIndex > 0) {
                    0.85f
                } else {
                    val threshold = 300f
                    (scrollOffset / threshold).coerceAtMost(1f) * 0.85f
                }
            }
        }
    }

    Surface(
        color = backgroundColor.copy(alpha = alpha),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(48.dp)
            ) {
                Icon(
                    CupIcons.Search,
                    contentDescription = "Search",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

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
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )

            IconButton(
                onClick = if (showBackButton) onBackClick else onMenuClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .then(
                        if (showBackButton) {
                            Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(0.4f))
                        } else Modifier
                    )
            ) {
                Icon(
                    imageVector = if (showBackButton) CupIcons.ArrowBack else CupIcons.Menu,
                    contentDescription = if (showBackButton) "Back" else "Menu",
                    tint = Color.White,
                    modifier = Modifier.size(if (showBackButton) 24.dp else 32.dp)
                )
            }
        }
    }
}

@Composable
fun CinematixPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = Color.White,
    contentColor: Color = Color.Black,
    border: BorderStroke? = null,
    fontSize: TextUnit = 18.sp
) {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    Button(
        onClick = {
            val currentTime = android.os.SystemClock.elapsedRealtime()
            if (currentTime - lastClickTime >= 500L) {
                lastClickTime = currentTime
                onClick()
            }
        },
        modifier = modifier
            .height(54.dp)
            .widthIn(min = 220.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        shape = RoundedCornerShape(50.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        border = border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text = text, color = contentColor, fontWeight = FontWeight.ExtraBold, fontSize = fontSize)
        }
    }
}

@Composable
fun CinematixIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    containerColor: Color = Color.White.copy(alpha = 0.1f),
    contentColor: Color = Color.White,
    size: Dp = 44.dp,
    iconSize: Dp = 28.dp
) {
    var lastClickTime by remember { mutableLongStateOf(0L) }
    IconButton(
        onClick = {
            val currentTime = android.os.SystemClock.elapsedRealtime()
            if (currentTime - lastClickTime >= 500L) {
                lastClickTime = currentTime
                onClick()
            }
        },
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape)
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "عذراً، حدث خطأ",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = message, color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan)
        ) {
            Text(text = "إعادة المحاولة", color = Color.Black)
        }
    }
}

@Composable
fun CinematixBottomNavigation(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    hazeState: HazeState
) {
    val items = listOf(
        // أشكال Cupertino من ملف الخط نفسه: المفرّغ لغير المختار والمصمت
        // للمختار، والتبديل حاد عند منتصف السحب كما في الكروان
        Triple("الرئيسية", "home", CinematixIcons.NavHouseFill to CinematixIcons.NavHouse),
        Triple("أفلام", "movies", CinematixIcons.NavFilmFill to CinematixIcons.NavFilm),
        Triple("مسلسلات", "series", CinematixIcons.NavTvFill to CinematixIcons.NavTv),
        Triple("تصفح", "search", CinematixIcons.NavMagnifier to CinematixIcons.NavMagnifier),
        Triple("حسابي", "account", CinematixIcons.NavPersonFill to CinematixIcons.NavPerson)
    )

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current

    // تشخيص الزجاج على الجهاز نفسه بلا بناء جديد:
    //   adb shell setprop log.tag.CinematixNav DEBUG
    // فيطبع haze قراراته (المصادر والمساحات والتحديد) في logcat
    androidx.compose.runtime.SideEffect {
        if (android.util.Log.isLoggable("CinematixNav", android.util.Log.DEBUG)) {
            dev.chrisbanes.haze.HazeLogger.enabled = true
        }
    }

    // أرقام nav.dart حرفياً:
    //   h = 74، _pad = 6، ضغط = h × 1.40 = 103.6، راحة = h - 2×_pad = 62
    //   الهامش الجانبي 10، والأسفل 10 + ٦٠٪ من هامش شريط النظام (١٦ إن لم يوجد)
    val capsuleHeight = 74.dp
    val pad = 6.dp
    val pressedDiameter = capsuleHeight * 1.4f
    val restHeight = capsuleHeight - pad * 2
    val gestureInset = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val bottomInset = 10.dp + (if (gestureInset > 0.dp) gestureInset else 16.dp) * 0.6f

    // BackdropFilter سيغما 28 على المحورين في الكروان؛ haze يرسم الطبقة المسجَّلة
    // من محتوى الصفحات بنفس نصف القطر
    val blurStyle = remember {
        HazeBlurStyle {
            // صريحاً لا اعتماداً على الافتراضي: هو يُشتق من إصدار النظام،
            // فجهازٌ يُرجع false يُطفئ البلور بلا أي أثر في الكود
            blurEnabled(true)
            blurRadius(28.dp)
            noiseFactor(0f)
            backgroundColor(Color.Transparent)
        }
    }

    // مسار غير موجود في الشريط يبقى -1: لا يُسقط على الفتحة الأولى بصمت
    val matchedIndex = items.indexOfFirst { it.second == currentRoute }
    val currentMatched by rememberUpdatedState(matchedIndex)

    // ------------------------------------------------------------------
    // نابضان يُكامَلان يدوياً كل إطار، كما في الكروان: لا AnimationController
    // ولا منحنى. dt محدود بـ[0.001، 1/30] حتى لا يفجّر إطارٌ بطيء المُكامل.
    // الموضع: k=620 c=40 أثناء السحب، وk=330 c=24 في الاستقرار.
    // الضغط: k=420 c=17 نمواً، وk=300 c=21 انكماشاً.
    // ------------------------------------------------------------------
    var pos by remember {
        mutableFloatStateOf(if (matchedIndex >= 0) matchedIndex.toFloat() else 0f)
    }
    var posVel by remember { mutableFloatStateOf(0f) }
    var targetPos by remember { mutableFloatStateOf(pos) }
    var press by remember { mutableFloatStateOf(0f) }
    var pressVel by remember { mutableFloatStateOf(0f) }
    var pressTarget by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    // آخر تبويب هبط عليه سحبٌ في هذا الشريط: تغيّر المسار بسببه لا يُعاد لقطه
    var dragLanded by remember { mutableStateOf<Int?>(null) }

    // النابضان يعملان حين توجد حركة فعلاً: الشرط مشتق من الحالة نفسها
    // (busy) لا من راية ترفعها الإيماءة وتُنزلها. في النسخة السابقة كانت
    // الراية تبقى true بينما الحلقة ماتت (إلغاء الإيماءة عند التنقّل)، فلا
    // يعود شيء يوقظها: يتجمد الموضع والضغط عند آخر قيمة، وهو ما رُئي على
    // الهاتف، فقاعة بحجم الضغط في غير فتحتها.
    LaunchedEffect(Unit) {
        snapshotFlow {
            dragging || targetPos != pos || pressTarget != press ||
                kotlin.math.abs(posVel) > 0.01f || kotlin.math.abs(pressVel) > 0.01f
        }.collectLatest { busy ->
            if (!busy) {
                pos = targetPos
                press = pressTarget
                posVel = 0f
                pressVel = 0f
                return@collectLatest
            }
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                if (last == 0L) {
                    last = now
                    continue
                }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0.001f, 1f / 30f)
                last = now

                val k = if (dragging) 620f else 330f
                val c = if (dragging) 40f else 24f
                posVel += (-k * (pos - targetPos) - c * posVel) * dt
                pos += posVel * dt

                val pk = if (pressTarget > 0.5f) 420f else 300f
                val pc = if (pressTarget > 0.5f) 17f else 21f
                pressVel += (-pk * (press - pressTarget) - pc * pressVel) * dt
                press += pressVel * dt

                // الاستقرار: |target-pos| < 0.0008 و|vel| < 0.01 و|target-press| < 0.001
                val settled = !dragging &&
                    kotlin.math.abs(targetPos - pos) < 0.0008f &&
                    kotlin.math.abs(posVel) < 0.01f &&
                    kotlin.math.abs(pressTarget - press) < 0.001f &&
                    kotlin.math.abs(pressVel) < 0.01f
                if (settled) {
                    pos = targetPos
                    posVel = 0f
                    press = pressTarget
                    pressVel = 0f
                    return@collectLatest
                }
            }
        }
    }

    // المسار هو المصدر الوحيد: تغيّرٌ لم يأتِ من سحب في الشريط يحرّك الهدف
    // بنابض الاستقرار (k=330 c=24)، وإن كان الموضع بعيداً يلحقه النابض
    LaunchedEffect(matchedIndex) {
        if (matchedIndex < 0) return@LaunchedEffect
        if (dragLanded == matchedIndex) {
            dragLanded = null
            return@LaunchedEffect
        }
        targetPos = matchedIndex.toFloat()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            // لمسة تبدأ على الكبسولة لا تُسرق بسحب الحافة أو زر الرئيسية
            .systemGestureExclusion()
            .padding(start = 10.dp, end = 10.dp, bottom = bottomInset)
            .height(pressedDiameter),
        // المحاذاة من أعلى اليسار عمداً: الفقاعة تُوضع بإحداثي مطلق
        contentAlignment = Alignment.TopStart
    ) {
        val slotW = (maxWidth - pad * 2) / items.size
        val p = press.coerceIn(0f, 1.2f)
        // تمطيط سائل: st = (|vel| × 0.05).clamp(0, 0.28) × press
        val st = (kotlin.math.abs(posVel) * 0.05f).coerceIn(0f, 0.28f) * press
        // العرض يذهب إلى 103.6 والعرض في الراحة slotW + 8، والارتفاع إلى 103.6
        // والارتفاع في الراحة 62، مع التمطيط
        val lensW = ((slotW + 8.dp) + (pressedDiameter - (slotW + 8.dp)) * p) * (1f + st)
        val lensH = (restHeight + (pressedDiameter - restHeight) * p) / (1f + st * 0.7f)
        val lensRadius = lensH / 2
        // left = _pad + pos × slotW + (slotW - lensW)/2، وفي العربية الفتحة
        // صفر على اليمين فيُعكس الحساب
        val slotLeft = if (isRtl) {
            maxWidth - pad - slotW * (pos + 1f)
        } else {
            pad + slotW * pos
        }
        // عند الراحة (p < 0.05) تُقيَّد الفقاعة داخل الكبسولة: clamp(2, w-2-lensW)
        val lensLeft = if (p < 0.05f) {
            (slotLeft + (slotW - lensW) / 2).coerceIn(2.dp, maxWidth - 2.dp - lensW)
        } else {
            slotLeft + (slotW - lensW) / 2
        }
        // الكبسولة ملتصقة بأسفل الصندوق كما في nav.dart (SizedBox ارتفاعه
        // ٧٤ ثم Stack بلا قصّ)، والفقاعة تتمركز على الكبسولة لا على صندوق
        // الضغط، فتخرج فوقها وتحتها عند الضغط بدل أن تنزاح الكبسولة
        val lensTop = (pressedDiameter - capsuleHeight) + (capsuleHeight - lensH) / 2

        // سطر واحد لكل رسم يُثبت ما هو مرسوم فعلاً لا ما نظنّه: يُقرأ في
        // logcat بوسم CinematixNav، وفيه أرقام الراحة والضغط
        android.util.Log.d(
            "CinematixNav",
            "route=" + currentRoute +
                " matched=" + matchedIndex +
                " pos=" + "%.3f".format(java.util.Locale.US, pos) +
                " target=" + "%.3f".format(java.util.Locale.US, targetPos) +
                " press=" + "%.3f".format(java.util.Locale.US, press) +
                " p=" + "%.3f".format(java.util.Locale.US, p) +
                " lensW=" + "%.1f".format(java.util.Locale.US, lensW.value) + "dp" +
                " lensH=" + "%.1f".format(java.util.Locale.US, lensH.value) + "dp" +
                " left=" + "%.1f".format(java.util.Locale.US, lensLeft.value) + "dp" +
                " top=" + "%.1f".format(java.util.Locale.US, lensTop.value) + "dp" +
                " capsule=" + capsuleHeight.value + "dp"
        )

        // الظل خارج القصّ: أسود ٣٥٪، ضباب ٢٨، إزاحة (0,10). Compose لا يعبّر
        // عن spread، فيُرسم على صندوق مُزاح بدل صبغ الكبسولة
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(capsuleHeight)
                .absoluteOffset(y = 10.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(capsuleHeight / 2),
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
        )

        // الكبسولة: بلور حقيقي من محتوى الصفحات، ثم الصبغة الرمادية المتدرّجة
        // #B9BCC6 ٢٦٪ ← #7C7F8A ٣٠٪، ثم الحدّ
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(capsuleHeight)
                .clip(RoundedCornerShape(capsuleHeight / 2))
                .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFFB9BCC6).copy(alpha = 0.26f),
                            Color(0xFF7C7F8A).copy(alpha = 0.30f)
                        )
                    )
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.55f),
                            0.5f to Color.White.copy(alpha = 0.10f),
                            1.0f to Color.White.copy(alpha = 0.30f)
                        )
                    ),
                    shape = RoundedCornerShape(capsuleHeight / 2)
                )
        )

        // ظل الفقاعة: أسود ١٠٪+١٢٪×p، ضباب ١٠+١٠×p، إزاحة (0، 2+4×p)
        Box(
            modifier = Modifier
                .absoluteOffset(x = lensLeft, y = lensTop + (2.dp + 4.dp * p))
                .size(width = lensW, height = lensH)
                .shadow(
                    elevation = 10.dp + 10.dp * p,
                    shape = RoundedCornerShape(lensRadius),
                    ambientColor = Color.Black.copy(alpha = 0.10f + 0.12f * p),
                    spotColor = Color.Black.copy(alpha = 0.10f + 0.12f * p)
                )
        )

        // الفقاعة تحت الأيقونات: بلا عدسة يجب أن تبقى تحتها وإلا حجبت المحدد
        Box(
            modifier = Modifier
                // absoluteOffset لا offset: الثاني يُعكس في RTL، والموضع
                // هنا محسوب من اليسار في الحالتين
                .absoluteOffset(x = lensLeft, y = lensTop)
                .size(width = lensW, height = lensH)
                .clip(RoundedCornerShape(lensRadius))
                // في الراحة: أبيض ٢٠٪ ← ٩٪ وإطار أبيض ٣٠٪ — أرقام nav.dart
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.20f - p * 0.08f),
                            Color.White.copy(alpha = 0.09f - p * 0.03f)
                        )
                    )
                )
                .border(
                    width = 1.dp + 0.4.dp * p,
                    color = Color.White.copy(alpha = 0.30f + 0.35f * p),
                    shape = RoundedCornerShape(lensRadius)
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(capsuleHeight)
                .padding(horizontal = pad)
                .pointerInput(items.size, slotW) {
                    // _slotAt: ((dx - pad) / slotW - 0.5).clamp(0, n-1)، ومعكوسة
                    // في العربية لأن الفتحة صفر على اليمين
                    fun slotAt(x: Float): Float {
                        val w = slotW.toPx()
                        if (w <= 0f) return pos
                        val raw = if (isRtl) {
                            (size.width - pad.toPx() - x) / w - 0.5f
                        } else {
                            (x - pad.toPx()) / w - 0.5f
                        }
                        return raw.coerceIn(0f, (items.size - 1).toFloat())
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // النزول: الهدف يقفز إلى الفتحة تحت الإصبع، والضغط إلى ١
                        targetPos = Math.round(slotAt(down.position.x)).toFloat()
                        pressTarget = 1f
                        dragging = false
                        down.consume()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        var lastSlot = Math.round(targetPos)
                        var travelled = 0f
                        var lastX = down.position.x
                        // إلغاء اللمسة حالة مستقلة: لا تُثبّت تبويباً
                        var cancelled = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) {
                                    cancelled = true
                                    break
                                }
                                if (!change.pressed) {
                                    lastX = change.position.x
                                    change.consume()
                                    break
                                }
                                travelled += kotlin.math.abs(change.position.x - lastX)
                                lastX = change.position.x
                                // السحب يبدأ بعد ٦ نقاط سفر، لا من أول حركة
                                if (!dragging && travelled > 6.dp.toPx()) dragging = true
                                if (dragging) {
                                    targetPos = slotAt(change.position.x)
                                    val nearest = Math.round(targetPos)
                                    if (nearest != lastSlot) {
                                        lastSlot = nearest
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                change.consume()
                            }
                        } finally {
                            pressTarget = 0f
                            dragging = false
                        }
                        if (cancelled) {
                            // يعود إلى التبويب المفتوح، ولا تنقّل — وهو الفرق
                            // الوحيد المقصود عن الكروان، حيث كان الإلغاء يفتح
                            // التبويب الذي بدأ منه السحب
                            targetPos = if (currentMatched >= 0) currentMatched.toFloat() else pos
                        } else {
                            // الرفع: الهدف إلى أقرب فتحة، ثم التنقّل
                            val landed = Math.round(slotAt(lastX)).coerceIn(0, items.size - 1)
                            targetPos = landed.toFloat()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (landed != currentMatched) {
                                dragLanded = landed
                                onNavigate(items[landed].second)
                            }
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                // prox = (1 - |slot - pos|).clamp(0,1)
                val prox = (1f - kotlin.math.abs(index - pos)).coerceIn(0f, 1f)
                // التبديل حاد عند النصف، واللون متصل
                val on = matchedIndex >= 0 && prox > 0.5f
                val tint = androidx.compose.ui.graphics.lerp(
                    Color.White.copy(alpha = 0.70f),
                    Color.White,
                    prox
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (on) item.third.first else item.third.second,
                            contentDescription = item.first,
                            modifier = Modifier
                                .size(25.dp)
                                .scale(1f + 0.10f * prox * press.coerceIn(0f, 1f)),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.first,
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.W800 else FontWeight.W500,
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}