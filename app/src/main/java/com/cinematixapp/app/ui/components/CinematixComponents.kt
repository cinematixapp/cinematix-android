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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(Modifier.height(8.dp))

                val menuItems = listOf(
                    CinematixDrawerItemData("الرئيسية", "home", CinematixIcons.House, selectedIcon = CinematixIcons.HouseFill),
                    CinematixDrawerItemData("تصفح", "search", CinematixIcons.MagnifyingGlass, selectedIcon = CinematixIcons.MagnifyingGlassBold),
                    CinematixDrawerItemData("أفلام", "movies", CinematixIcons.Film, selectedIcon = CinematixIcons.FilmFill),
                    CinematixDrawerItemData("مسلسلات", "series", CinematixIcons.Tv, selectedIcon = CinematixIcons.TvFill),
                    CinematixDrawerItemData("رمضان", "ramadan", CinematixIcons.MoonStars),
                    CinematixDrawerItemData("الأطفال", "kids", CinematixIcons.Sparkles, trailingEmojiUrl = "https://fonts.gstatic.com/s/e/notoemoji/latest/1f423/512.webp"),
                    CinematixDrawerItemData("قريباً", "coming_soon", CinematixIcons.Calendar),
                    CinematixDrawerItemData("حسابي", "account", CinematixIcons.PersonCropCircle, selectedIcon = CinematixIcons.PersonCropCircleFill),
                    CinematixDrawerItemData("طلب محتوى", "request_content", CinematixIcons.PlusCircle),
                    CinematixDrawerItemData("الإشعارات", "notifications", CinematixIcons.Bell),
                    CinematixDrawerItemData("قائمتي", "my_list", CinematixIcons.Bookmark)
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
                    Icons.Default.Search,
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
                    imageVector = if (showBackButton) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Menu,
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
        Triple("تصفح", "search", CinematixIcons.NavSearchFill to CinematixIcons.NavSearch),
        Triple("حسابي", "account", CinematixIcons.NavPersonFill to CinematixIcons.NavPerson)
    )

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current

    // أرقام الكروان: 74 للكبسولة، 10 لكل جانب، وأسفلها 10 + ٦٠٪ من هامش
    // شريط النظام (١٦ إن لم يوجد)، والمحدد ٦٢ في الراحة و١٠٣.٦ عند الضغط
    val capsuleHeight = 74.dp
    val innerPad = 6.dp
    // الفقاعة في الراحة بارتفاع الكبسولة نفسها وتبارز قليلاً، كما في اللقطة:
    // كانت 62 داخل 74 فلا تُرى حوافها
    val restHeight = capsuleHeight + 2.dp
    val pressedDiameter = capsuleHeight * 1.4f
    val gestureInset = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val bottomInset = 10.dp + (if (gestureInset > 0.dp) gestureInset else 16.dp) * 0.6f

    // الكروان: BackdropFilter سيغما 28 على المحورين. RenderEffect يأخذ نصف
    // قطر بالبكسل وتستخدمه Skia سيغما، فالتحويل 1:1: 28dp. والبلور متاح من
    // أندرويد ١٢؛ تحته ترسم المكتبة تعبئة شفافة بديلة
    val blurStyle = remember {
        HazeBlurStyle {
            blurRadius(28.dp)
            noiseFactor(0f)
            backgroundColor(Color.Transparent)
        }
    }

    // مسار غير موجود في الشريط يبقى -1: لا يُسقط على الفتحة الأولى بصمت،
    // فلا تظهر الرئيسية مختارة على شاشة ليست الرئيسية
    val matchedIndex = items.indexOfFirst { it.second == currentRoute }

    // المحدد: أثناء وجود الإصبع يُقاد الموضع من المؤشر مباشرة بلا نابض،
    // والنابض للاستقرار بعد الرفع ولنمو الضغط وحده. الكروان كان يضع نابضاً
    // 620/40 بين الإصبع والفقاعة، وتأخره 0.77 فتحة في السحب العادي — وهو ما
    // قُرئ «الفقاعة مش بتتبع صباعي». الضغط: 420/17 نمواً و300/21 انكماشاً،
    // ونسبة التخميد ζ = c / (2√k)
    var pressed by remember { mutableStateOf(false) }
    // تمطيط سائل: سرعة المؤشر نفسها، لا مُكامل نابض
    var stretch by remember { mutableFloatStateOf(0f) }
    // الموضع قيمة عادية لا Animatable: داخل awaitEachGesture لا يجوز استدعاء
    // دالة معلّقة على مستقبل آخر (النطاق مقيَّد)، وكتابة قيمة عادية تعطي
    // «الموضع من المؤشر مباشرة» بلا نابض ولا إطار تأخير. النابض للاستقرار
    // بعد الرفع وحده، ويُشغَّل من LaunchedEffect خارج الإيماءة
    var pos by remember {
        mutableFloatStateOf(if (matchedIndex >= 0) matchedIndex.toFloat() else 0f)
    }
    var settleTo by remember { mutableStateOf<Float?>(null) }
    // آخر تبويب هبط عليه سحبٌ في هذا الشريط: تغيّر المسار بسببه لا يُعاد لقطه،
    // لأن نابض الاستقرار يعمل أصلاً
    var dragLanded by remember { mutableStateOf<Int?>(null) }
    // نسخة محدَّثة من الفتحة المطابقة يقرأها جسم الإيماءة: pointerInput لا
    // يُعاد تشغيله عند تغيّر المسار، فالقراءة المباشرة تعني قيمة قديمة
    val currentMatched by rememberUpdatedState(matchedIndex)
    val press = remember { Animatable(0f) }

    LaunchedEffect(settleTo) {
        val target = settleTo ?: return@LaunchedEffect
        animate(
            initialValue = pos,
            targetValue = target,
            animationSpec = spring(stiffness = 330f, dampingRatio = 0.660f)
        ) { value, _ -> pos = value }
        settleTo = null
    }

    // المسار هو المصدر الوحيد: تغيّرٌ لم يأتِ من سحب في الشريط يلقط الموضع
    // فوراً بلا نابض. بلا هذا يبقى الموضع على تبويب سابق فتُملأ أيقونته
    // بينما التبويب المفتوح غيره
    LaunchedEffect(matchedIndex) {
        if (matchedIndex < 0) return@LaunchedEffect
        if (dragLanded == matchedIndex) {
            dragLanded = null
            return@LaunchedEffect
        }
        settleTo = null
        pos = matchedIndex.toFloat()
    }

    // سطر واحد لكل رسم يُثبت أن الموضع يطابق التبويب المفتوح: يُقرأ في
    // logcat بوسم CinematixNav
    android.util.Log.d(
        "CinematixNav",
        "route=$currentRoute matched=$matchedIndex pos=$pos pressed=$pressed"
    )
    LaunchedEffect(pressed) {
        press.animateTo(
            if (pressed) 1f else 0f,
            spring(
                stiffness = if (pressed) 420f else 300f,
                dampingRatio = if (pressed) 0.415f else 0.606f
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            // لمسة تبدأ على الكبسولة لا تُسرق بسحب الحافة أو زر الرئيسية:
            // الكبسولة تبعد 10dp عن الحافة، فهي داخل شريطي إيماءة النظام
            .systemGestureExclusion()
            .padding(start = 10.dp, end = 10.dp, bottom = bottomInset)
            .height(pressedDiameter),
        // المحاذاة من أعلى اليسار عمداً: الفقاعة تُوضع بإحداثي مطلق، ولو
        // كان الأب يوسّط أبناءه لانزاحت الفقاعة بنصف الفرق مرتين
        contentAlignment = Alignment.TopStart
    ) {
        val slotW = (maxWidth - innerPad * 2) / items.size
        val p = press.value.coerceIn(0f, 1.2f)
        val st = stretch
        val bubbleW = ((slotW + 8.dp) + (pressedDiameter - (slotW + 8.dp)) * p) * (1f + st)
        val bubbleH = (restHeight + (pressedDiameter - restHeight) * p) / (1f + st * 0.7f)
        val bubbleRadius = bubbleH / 2
        // في العربية الفتحة صفر على اليمين، وoffset يقيس من اليسار: يُعكس
        val slotLeft = if (isRtl) {
            maxWidth - innerPad - slotW * (pos + 1f)
        } else {
            innerPad + slotW * pos
        }
        val bubbleLeft = slotLeft + (slotW - bubbleW) / 2
        val bubbleTop = (pressedDiameter - bubbleH) / 2

        // الكبسولة: ظل، ثم تعبئة داكنة، ثم صبغة الكروان، ثم الحدّ
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(capsuleHeight)
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(capsuleHeight / 2),
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(capsuleHeight / 2))
                // زجاج حقيقي: الطبقة المسجَّلة من محتوى الصفحات تُبلور هنا
                .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                // طبقة خفيفة للقراءة، وبديل المكتبة قبل أندرويد ١٢
                .background(Color(0xFF0B1220).copy(alpha = 0.20f))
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
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.30f)
                        )
                    ),
                    shape = RoundedCornerShape(capsuleHeight / 2)
                )
        )

        // الفقاعة تحت الأيقونات: الكروان يرسمها فوقها لأنها تكبير للقطة،
        // وبلا عدسة يجب أن تبقى تحتها وإلا حجبت أيقونة المحدد
        Box(
            modifier = Modifier
                // absoluteOffset لا offset: الثاني يُعكس في RTL، والموضع
                // هنا محسوب من اليسار في الحالتين
                .absoluteOffset(x = bubbleLeft, y = bubbleTop)
                .size(width = bubbleW, height = bubbleH)
                .shadow(
                    elevation = (10.dp + 10.dp * p),
                    shape = RoundedCornerShape(bubbleRadius),
                    ambientColor = Color.Black.copy(alpha = 0.10f + 0.12f * p),
                    spotColor = Color.Black.copy(alpha = 0.10f + 0.12f * p)
                )
                .clip(RoundedCornerShape(bubbleRadius))
                // في الراحة كانت 0.20→0.09 بإطار 0.30 فوق كبسولة مصبوغة،
                // فكانت تختفي حتى يظهر الضغط. الآن لها حضور دائم: تعبئة
                // 0.22→0.16 وإطار 0.50، والضغط يزيدها ولا هو الذي يُظهرها
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f + 0.08f * p),
                            Color.White.copy(alpha = 0.16f + 0.06f * p)
                        )
                    )
                )
                .border(
                    width = 1.2.dp + 0.4.dp * p,
                    color = Color.White.copy(alpha = 0.50f + 0.20f * p),
                    shape = RoundedCornerShape(bubbleRadius)
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(capsuleHeight)
                .padding(horizontal = innerPad)
                .pointerInput(items.size, slotW) {
                    // لمسة واحدة تدير كل شيء: النزول يكبّر الفقاعة على الفتحة
                    // تحته، والسحب ينقلها، والرفع يستقر ويفتح التبويب
                    fun slotAt(x: Float): Float {
                        val w = slotW.toPx()
                        if (w <= 0f) return pos
                        val raw = if (isRtl) {
                            (size.width - innerPad.toPx() - x) / w - 0.5f
                        } else {
                            (x - innerPad.toPx()) / w - 0.5f
                        }
                        return raw.coerceIn(0f, (items.size - 1).toFloat())
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // الموضع من المؤشر مباشرة، بلا نابض بينهما
                        pos = slotAt(down.position.x)
                        pressed = true
                        stretch = 0f
                        down.consume()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        var lastSlot = Math.round(pos)
                        var lastTime = System.nanoTime()
                        // إلغاء اللمسة (سحب من حافة الشاشة، أو استيلاء حاوية
                        // أخرى) حالة مستقلة: لا تُثبّت تبويباً ولا تبتلع ما بعدها
                        var cancelled = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) {
                                    // غيرنا أخذ الإيماءة: إلغاء لا اختيار
                                    cancelled = true
                                    break
                                }
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val next = slotAt(change.position.x)
                                val now = System.nanoTime()
                                val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                                // السرعة من أحداث المؤشر وحدها: وحدات فتحة/ثانية
                                stretch = (Math.abs(next - pos) / dt * 0.05f)
                                    .coerceIn(0f, 0.28f)
                                pos = next
                                lastTime = now
                                val rounded = Math.round(next)
                                if (rounded != lastSlot) {
                                    lastSlot = rounded
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                change.consume()
                            }
                        } finally {
                            pressed = false
                            stretch = 0f
                        }
                        if (cancelled) {
                            // يعود إلى مكانه الحالي، ولا تبويب
                            settleTo = if (currentMatched >= 0) currentMatched.toFloat() else pos
                        } else {
                            // الاستقرار على أقرب فتحة بنابض الاستقرار
                            val landed = Math.round(pos).coerceIn(0, items.size - 1)
                            settleTo = landed.toFloat()
                            if (landed != currentMatched) {
                                // هذا التغيّر جاء من الشريط: لا يُعاد لقطه
                                dragLanded = landed
                                onNavigate(items[landed].second)
                            }
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                // prox = 1 على الفتحة التي وصلتها الفقاعة، ويهبط تدريجياً
                val prox = (1f - kotlin.math.abs(index - pos)).coerceIn(0f, 1f)
                // أثناء السحب يتبع الإصبع (prox)، وفي الراحة الموضع ملتصق
                // بالتبويب المفتوح، فلا تبقى أيقونة ممتلئة على غيره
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
                                .scale(1f + 0.10f * prox * press.value.coerceIn(0f, 1f)),
                            tint = tint
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.first,
                            fontSize = 11.sp,
                            fontWeight = if (on) FontWeight.W800 else FontWeight.W500,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Visible,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}