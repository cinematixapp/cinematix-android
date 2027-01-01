@file:Suppress("SpellCheckingInspection")

package com.cinematixapp.app.ui.components

import com.cinematixapp.app.ErrorReporter
import com.cinematixapp.app.data.Diagnostics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.cinematixapp.app.R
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
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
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
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** سقف تصوير العدسة: بعده تُترك اللقطة وتعود الفقاعة الشفافة. */
private const val LENS_CAPTURE_TIMEOUT_MS = 500L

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
    val brandFirst = stringResource(R.string.brand_first)
    val brandSecond = stringResource(R.string.brand_second)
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

                val kidsProfileActive by com.cinematixapp.app.data.ContentRepository
                    .getInstance().kidsOnlyFlow.collectAsStateWithLifecycle()
                val menuItems = listOf(
                    CinematixDrawerItemData(stringResource(R.string.nav_home), "home", CinematixIcons.NavHouse, selectedIcon = CinematixIcons.NavHouseFill),
                    CinematixDrawerItemData(stringResource(R.string.nav_browse), "search", CinematixIcons.NavMagnifier, selectedIcon = CinematixIcons.NavMagnifier),
                    CinematixDrawerItemData(stringResource(R.string.nav_movies), "movies", CinematixIcons.NavFilm, selectedIcon = CinematixIcons.NavFilmFill),
                    CinematixDrawerItemData(stringResource(R.string.nav_series), "series", CinematixIcons.NavTv, selectedIcon = CinematixIcons.NavTvFill),
                    // رمضان: هلال بنجوم من الخط نفسه (moon_stars_fill) بدل الشكل المرسوم يدوياً
                    CinematixDrawerItemData(stringResource(R.string.nav_ramadan), "ramadan", CupIcons.MoonStars),
                    // الأطفال: وجه طفل من الحزمة نفسها (ChildCare) بدل الشرارات وصورة الكتكوت.
                    CinematixDrawerItemData(stringResource(R.string.nav_kids), "kids", CupIcons.ChildCare),
                    CinematixDrawerItemData(stringResource(R.string.nav_coming_soon), "coming_soon", CupIcons.CalendarMonth),
                    CinematixDrawerItemData(stringResource(R.string.nav_account), "account", CinematixIcons.NavPerson, selectedIcon = CinematixIcons.NavPersonFill),
                    CinematixDrawerItemData(stringResource(R.string.nav_request_content), "request_content", CupIcons.PlusCircle),
                    CinematixDrawerItemData(stringResource(R.string.nav_notifications), "notifications", CupIcons.NotificationsNone),
                    CinematixDrawerItemData(stringResource(R.string.nav_my_list), "my_list", CupIcons.BookmarkBorder)
                // في ملف الأطفال لا تُعرض صفحة الأطفال: التطبيق كله صار محتوى
                // أطفال، فالصفحة تكرار. المسار يبقى، فأي رابط آخر إليها يفتحها
                ).filterNot { it.route == "kids" && kidsProfileActive }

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

                // النسخة الحقيقية من الحزمة، لا رقم مكتوب في الكود
                val versionContext = androidx.compose.ui.platform.LocalContext.current
                val appVersionName = androidx.compose.runtime.remember(versionContext) {
                    runCatching {
                        versionContext.packageManager
                            .getPackageInfo(versionContext.packageName, 0).versionName
                    }.getOrNull().orEmpty()
                }
                Text(
                    stringResource(R.string.version_label, appVersionName),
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

/**
 * وميض يُقرأ في طور الرسم لا في طور التركيب.
 *
 * النسخة القديمة (shimmerBrush) كانت تُنشئ انتقالاً لانهائياً داخل تركيب كل
 * كارت وتقرأ قيمته في التركيب نفسه، فتُعاد تهيئة كل كارت ظاهر في كل إطار —
 * وهو ما جعل التمرير السريع في «عرض الكل» يتجمّد. هنا تُقرأ القيمة داخل
 * drawBehind، فلا يُبطَل إلا الرسم
 */
@Composable
fun Modifier.shimmerBackground(): Modifier {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_progress"
    )
    val colors = remember {
        listOf(
            Color.LightGray.copy(alpha = 0.1f),
            Color.LightGray.copy(alpha = 0.3f),
            Color.LightGray.copy(alpha = 0.1f)
        )
    }
    return this.drawBehind {
        val at = progress.value
        drawRect(
            Brush.linearGradient(
                colors = colors,
                start = Offset.Zero,
                end = Offset(x = at, y = at)
            )
        )
    }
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
            .background(Color.White.copy(alpha = 0.05f))
            .shimmerBackground()
    )
}

@Composable
fun CinematixHeader(
    onMenuClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    scrollState: LazyListState? = null,
    backgroundColor: Color = CinematixBackground,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    onTitleLongPress: (() -> Unit)? = null
) {
    val brandFirst = stringResource(R.string.brand_first)
    val brandSecond = stringResource(R.string.brand_second)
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
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    // ضغطة مطوّلة نحو ثانيتين على العنوان تفتح لوحة التشخيص،
                    // فلا زر دائم على الشاشة
                    .pointerInput(onTitleLongPress) {
                        val openPanel = onTitleLongPress ?: return@pointerInput
                        detectTapGestures(
                            onPress = {
                                val startedAt = System.currentTimeMillis()
                                val released = tryAwaitRelease()
                                if (released && System.currentTimeMillis() - startedAt >= 2000L) {
                                    openPanel()
                                }
                            }
                        )
                    }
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
    fontSize: TextUnit = 18.sp,
    iconTint: Color? = null,
    // زر لا يفعل شيئاً لا يُترك يبدو عاملاً: يُعطَّل ويُخفَّت، فلا يدعو إلى ضغطة
    // تذهب إلى العدم
    enabled: Boolean = true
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
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = Color.White.copy(alpha = 0.14f),
            disabledContentColor = Color.White.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(50.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        border = border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = iconTint ?: contentColor, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text = text, color = contentColor, fontWeight = FontWeight.ExtraBold, fontSize = fontSize)
        }
    }
}

/**
 * زر الإجراء في صفحة العمل — تعريف واحد لـ«شاهد الآن» و«قريباً».
 *
 * «قريباً» كان كتلة رمادية مسطّحة (0xFF2D3748) بجانب زر أبيض، فيبدو قطعة من
 * تطبيق آخر. الآن نفس الحبّة ونفس الوزن ونفس الحشو، لكنه زجاجي هادئ بحدّ رقيق
 * وأيقونة بلون التطبيق: زر ثانوي واضح، لا زر معطّل.
 */
@Composable
fun CinematixDetailsActionButton(
    text: String,
    isSoon: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    CinematixPrimaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = if (isSoon) CupIcons.CalendarMonth else CupIcons.PlayArrow,
        containerColor = if (isSoon) Color.White.copy(alpha = 0.14f) else Color.White,
        contentColor = if (isSoon) Color.White else Color.Black,
        border = if (isSoon) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null,
        iconTint = if (isSoon) CinematixCyan else null
    )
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
            text = stringResource(R.string.common_error_title),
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
            Text(text = stringResource(R.string.common_retry), color = Color.Black)
        }
    }
}

@Composable
fun CinematixBottomNavigation(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    hazeState: HazeState,
    shotLayer: GraphicsLayer? = null,
    shotActive: MutableState<Boolean>? = null,
    /**
     * الوجهات: (نص، مسار، أيقونتان). الافتراضي شريط التطبيق؛ الوضع الآمن يمرّر
     * وجهاته هو، فيبقى الشريط نفسه بالشكل والمقاس والحركة — تتغيّر الوجهات فقط.
     */
    navItems: List<Triple<Int, String, Pair<ImageVector, ImageVector>>>? = null,
    /**
     * هل كل وجهة مسار في الرسم البياني؟ شريط التطبيق نعم. شريط الوضع الآمن لا:
     * وجهاته تبويبات داخل الشاشة نفسها (kids_home / kids_search / kids_exit)،
     * ولا شاشة باسمها تُركَّب أبداً. كانت المراقبة تنتظرها ٩٠٠ms ثم تُبلّغ
     * IllegalStateException «screen-not-composed: kids_search» — وهو ما وصل
     * إليه المستخدم كعطل، لا عطلاً حقيقياً.
     */
    routeBacked: Boolean = true
) {
    // ترتيب منطقي: ٠ الرئيسية … ٤ حسابي. الشريط نفسه LTR دائماً كما في
    // nav.dart:211، والعربية تُدار بعكس رقم الفتحة وحده (_slot/_tabOf في
    // nav.dart:57-58)، فلا يوجد أي حساب مرآة في الهندسة
    val items = navItems ?: listOf(
        Triple(R.string.nav_home, "home", CinematixIcons.NavHouseFill to CinematixIcons.NavHouse),
        Triple(R.string.nav_movies, "movies", CinematixIcons.NavFilmFill to CinematixIcons.NavFilm),
        Triple(R.string.nav_series, "series", CinematixIcons.NavTvFill to CinematixIcons.NavTv),
        Triple(R.string.nav_search, "search", CinematixIcons.NavMagnifier to CinematixIcons.NavMagnifier),
        Triple(R.string.nav_account, "account", CinematixIcons.NavPersonFill to CinematixIcons.NavPerson)
    )
    val count = items.size
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current

    // عدسة التكبير (glass_nav.dart:139-204): لقطة مجمّدة عند النزول، وشيدر
    // AGSL يكبّرها. الشيدر يحتاج API 33، وما دونه تبقى الفقاعة الشفافة.
    val captureScope = rememberCoroutineScope()
    // لا نحفظ اللقطة هنا: مالكها الوحيد الشيدر (GlassLensShader.held).
    // علم فقط، فلا تعيش على الشاشة الواحدة صورتان: واحدة عندنا وواحدة عنده
    var hasShot by remember { mutableStateOf(false) }
    // رقم آخر تصوير: يُمرَّر للشيدر بدل مقارنة المراجع
    var shotGen by remember { mutableStateOf(0) }
    var lensHidden by remember { mutableStateOf(false) }
    // الشاشة التي التُقطت لها الصورة: لقطة واحدة لكل شاشة، لا مع كل لمسة.
    // كل لقطة ~١٠ ميجا + نسخة ARGB ثانية، والتقاطها مع كل تنقّل كان
    // يولّد نفايات أسرع من الـGC فيموت العملية
    var shotRoute by remember { mutableStateOf<String?>(null) }
    // حارس إعادة الدخول: لمسة أثناء تصوير قائم لا تفتح تصويراً ثانياً
    val capturing = remember { mutableStateOf(false) }
    // رقم التصوير الحالي: الحارس المتأخر لا يصفّر تصويراً أحدث منه
    val captureSeq = remember { intArrayOf(0) }
    val lensRootPx = remember { floatArrayOf(0f, 0f) }
    val lensShader = remember {
        if (android.os.Build.VERSION.SDK_INT >= 33) GlassLensShader() else null
    }
    val lensBrush = remember(lensShader) { lensShader?.shader?.let { ShaderBrush(it) } }

    // لقطة لا تعيش تنقّلاً: إطار مجمَّد لشاشة سابقة يبقى في الذاكرة بلا
    // مستخدم، ويخالف القاعدة بأن كل شاشة تُصوَّر لنفسها. حارس shotRoute
    // يمنع استخدامها، وهذا يمنع بقاءها
    LaunchedEffect(currentRoute) {
        lensShader?.dropShot()
        hasShot = false
    }

    fun slotOf(index: Int): Int = if (isRtl) count - 1 - index else index
    fun tabOf(slot: Int): Int = if (isRtl) count - 1 - slot else slot

    // nav.dart:32 — _h = 74، _pad = 6
    val h = 74.dp
    val pad = 6.dp
    // كان المؤشر النشط أصغر من الشريط نفسه (74 - 12 = 62) فيجلس داخله ولا يرتفع عنه.
    // المطلوب أن يكون أكبر من الشريط قليلاً فيطفو فوق حافته
    // السكون: قياس صورة المرجع image-e3cdb95e (١٠٨٠×٢٤٦) بالبكسل، على الحلقة
    // الخارجية لا على التعبئة. الشريط ٢٧..٢٣٥ أي ٢٠٩، والمؤشر الساكن ٤٤..٢١٨
    // أي ١٧٥ = ٠٫٨٤ من ارتفاع الشريط. وعرضه ٢٢٢ أي ١٫٢٧ من ارتفاعه: بيضاوي
    // يلفّ الأيقونة والملصق معاً، وليس دائرة. والفراغ فوقه وتحته ١٧px متساوٍ
    val restLensH = h * 0.84f
    val restLensW = restLensH * 1.27f
    // الضغط والسحب ١٫٤ (مرجع الكروان ١٫٣٩): يخرج عن الشريط من الجهتين بالتساوي
    val pressedSize = h * 1.4f
    val capsuleRadius = h / 2
    // هامش فوق الشريط وتحته، مشتق من أكبر مقاس يُرسم لا مكتوب بيد: الفقاعة عند
    // أقصى ضغط قطرها pressedSize، والفائض عن الشريط من كل جهة (pressedSize - h) / 2
    // = 14.8. أي تغيير في معامل 1.4 يتبعه هذا تلقائياً فلا يعود القصّ
    val lensOverflow = (pressedSize - h) / 2
    // + 2 حتى لا يلامس الحدّ تماماً عند أقصى ضغط
    val rise = lensOverflow + 2.dp

    // nav.dart:204-206 — 10 + (bottom > 0 ? bottom * .6 : 6)
    val systemBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    // المسافة من حدّ النافذة إلى أسفل الشريط. الشريط يجلس داخل صندوق ارتفاعه
    // h + 2×rise، فأسفله = هذه المسافة + rise. المطلوب أن يكون أسفل الشريط
    // فوق شريط الإيماءات بقليل (gesture + 2)، لا أن يطفو فوقه بفراغ:
    //   navBottom = systemBottom + 2 − rise
    // وعند ٢٤dp إيماءات: ٢٤ + ٢ − ١٦٫٨ = ٩٫٢dp، أي أسفل الشريط ٢٦dp من الحدّ
    // بدل ٤١٫٢dp. الفقاعة عند الضغط تنزل تحت الشريط ١٤٫٨dp فتصل إلى ١١٫٢dp من
    // الحدّ — داخل نطاق الإيماءات العلوي لكنها مرسومة كاملة وغير مقصوصة
    val navBottom = (systemBottom + 2.dp - rise).coerceAtLeast(6.dp)

    val matchedIndex = items.indexOfFirst { it.second == currentRoute }
    val matchedSlot = if (matchedIndex >= 0) slotOf(matchedIndex) else -1
    // أحدث قيمة للتاب المفتوح، تُقرأ من كوروتين التحقق بعد اللمسة
    val matchedIndexLatest = rememberUpdatedState(matchedIndex)
    // نفس العلة في ثلاثة مواضع أخرى: `pointerInput(count)` مفتاحه ثابت (٥)،
    // فالكوروتين لا يُعاد تشغيله ويحمل قيم أول تركيب أبداً. أول تركيب دائماً
    // «home»، فيبقى matchedIndex الملتقط صفراً ما دامت العملية حيّة — ولهذا
    // كانت «الرئيسية» لا تتنقّل أبداً (0 != 0 غير صحيح) بينما أفلام ومسلسلات
    // تعملان (1 و2 تخالفان الصفر). الغلاف يُقرأ عند اللمسة لا عند التركيب
    val matchedSlotLatest = rememberUpdatedState(matchedSlot)
    val currentRouteLatest = rememberUpdatedState(currentRoute)
    val onNavigateLatest = rememberUpdatedState(onNavigate)

    // nav.dart:235 — BackdropFilter(ImageFilter.blur(sigmaX: 28, sigmaY: 28))
    val blurStyle = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(28.dp)
            noiseFactor(0f)
            backgroundColor(Color.Transparent)
        }
    }

    // تشخيص الزجاج على الجهاز نفسه بلا بناء جديد:
    //   adb shell setprop log.tag.CinematixNav DEBUG
    androidx.compose.runtime.SideEffect {
        if (android.util.Log.isLoggable("CinematixNav", android.util.Log.DEBUG)) {
            dev.chrisbanes.haze.HazeLogger.enabled = true
        }
    }

    // نابضان nav.dart يُعاد كتابتهما كما هما: k وc هما ثابتا nav.dart نفسه،
    // والصيغة ζ = c / (2×√k) تحوّلهما إلى (stiffness, dampingRatio) بلا تغيير
    // في الفيزياء. التكامل نفسه يتركّه Compose لإطارات النظام، فلا يمكن أن
    // تتوقف الحلقة ويبقى الموضع أو الضغط مجمداً كما حدث في cp73.
    val posAnim = remember { Animatable(if (matchedSlot >= 0) matchedSlot.toFloat() else 0f) }
    val pressAnim = remember { Animatable(0f) }
    var posTarget by remember { mutableFloatStateOf(posAnim.value) }
    var pressTarget by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    // سرعة المُكامل اليدوي أثناء السحب، تُسلَّم لنابض الاستقرار عند الرفع
    var dragVel by remember { mutableFloatStateOf(0f) }
    // آخر فتحة مرّ عليها السحب، لهزّة واحدة لكل تغيير كما في glass_nav.dart:169
    var lastNear by remember { mutableIntStateOf(-1) }

    // pos أثناء السحب: مُكامل واحد كل إطار، كما في nav.dart:110-137، لا
    // إعادة تشغيل لنابض كل إطار (وهو ما كان يُجمّد الموضع إطاراً ويحرّكه
    // إطاراً فيتخلّف عن الإصبع). الحلقة مشروطة بـdragging، فأي سحب جديد
    // يعيد تشغيلها ولا تبقى ميتة.
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        var last = 0L
        var p = posAnim.value
        var v = dragVel
        while (dragging) {
            val now = withFrameNanos { it }
            // glass_nav.dart:155 — أول إطار dt = 1/60، لا يُتخطّى
            val dt = if (last == 0L) {
                1f / 60f
            } else {
                ((now - last) / 1_000_000_000f).coerceIn(0.001f, 1f / 30f)
            }
            last = now
            // k=620 c=40 كما في nav.dart
            v += (-620f * (p - posTarget) - 40f * v) * dt
            p += v * dt
            posAnim.snapTo(p)
            dragVel = v
        }
    }
    // pos عند الاستقرار: k=330 c=24 ← ζ=0.66058، منبثقة من سرعة السحب نفسها
    LaunchedEffect(posTarget, dragging) {
        if (dragging) return@LaunchedEffect
        val v0 = if (dragVel != 0f) dragVel else posAnim.velocity
        dragVel = 0f
        posAnim.animateTo(
            targetValue = posTarget,
            animationSpec = spring<Float>(dampingRatio = 0.66058f, stiffness = 330f),
            initialVelocity = v0
        )
    }
    // press: نمو k=420 c=17 ← ζ=0.41475، انكماش k=300 c=21 ← ζ=0.60622
    LaunchedEffect(pressTarget) {
        val spec = if (pressTarget > 0.5f) {
            spring<Float>(dampingRatio = 0.41475f, stiffness = 420f)
        } else {
            spring<Float>(dampingRatio = 0.60622f, stiffness = 300f)
        }
        pressAnim.animateTo(pressTarget, spec)
    }
    // glass_nav.dart:130-134 — didUpdateWidget: يُعاد الهدف عند تغيّر التبويب
    // فقط حين لا يكون الإصبع على الشريط، بلا أي راية إضافية
    LaunchedEffect(matchedIndex, matchedSlot, dragging) {
        if (matchedIndex < 0 || dragging) return@LaunchedEffect
        posTarget = matchedSlot.toFloat()
    }
    // glass_nav.dart:117-124 — didChangeDependencies: عند تغيّر الاتجاه يُعاد
    // الجلوس بلا حركة، لا بنابض
    LaunchedEffect(isRtl) {
        if (matchedSlot >= 0) {
            posTarget = matchedSlot.toFloat()
            posAnim.snapTo(matchedSlot.toFloat())
            dragVel = 0f
        }
    }

    // nav.dart:207-209 — LayoutBuilder: عرض فقط، ثم الصندوق ارتفاعه 74 وحده
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                // لمسة تبدأ على الكبسولة لا تُسرق بسحب الحافة أو زر الرئيسية
                .systemGestureExclusion()
                // مساحة فوق الشريط وتحته للمؤشر المرتفع: الشريط نفسه يبقى 74 في الوسط،
                // وبلاها يقصّه حدّ الشاشة عند الحافة
                // الحشو السفلي bottomPad كاملاً بلا خصم: خصم rise منه كان ينزل
                // بالشريط بمقدار المساحة التي يحتاجها فتصير الفقاعة عند الضغط
                // بارزة من فوق فقط ومقطوعة من تحت عند حدّ إيماءة النظام
                .padding(start = 10.dp, end = 10.dp, bottom = navBottom)
                // الصندوق بارتفاع الشريط + مساحة الفقاعة فوقه وتحته، والشريط
                // نفسه يُزاح داخله بـ rise. بهذا تُرسم الفقاعة كاملة داخل حدود
                // أبيها فلا يقصّها أي حدّ، وتتمدد من محور الشريط بالتساوي
                .height(h + rise * 2)
                .pointerInput(count) {
                    // nav.dart:57 — ((dx - _pad) / slotW - .5).clamp(0, n-1)
                    fun slotAt(x: Float): Float {
                        val slotWpx = (size.width - 2 * pad.toPx()) / count
                        if (slotWpx <= 0f) return posTarget
                        return ((x - pad.toPx()) / slotWpx - 0.5f)
                            .coerceIn(0f, (count - 1).toFloat())
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        posTarget = Math.round(slotAt(down.position.x)).toFloat()
                        pressTarget = 1f
                        dragging = false
                        down.consume()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        lastNear = -1
                        // لقطة واحدة عند النزول، والفقاعة مخفيّة أثناءها كي لا
                        // تُخبز في الصورة (glass_nav.dart:173, :193-204)
                        val layer = shotLayer
                        if (layer != null && shotActive != null &&
                            android.os.Build.VERSION.SDK_INT >= 33 &&
                            !GlassLensShader.rejected && !capturing.value &&
                            (!hasShot || shotRoute != currentRouteLatest.value)
                        ) {
                            capturing.value = true
                            val myId = ++captureSeq[0]
                            // حارس المهلة منفصل: `withFrameNanos` تعليق مقيَّد
                            // لا يُستدعى داخل لامدا `withTimeout`، فالسقف الزمني
                            // كوروتين مستقل ينام ويصفّر الحالات إن بقيت معلّقة
                            captureScope.launch {
                                delay(LENS_CAPTURE_TIMEOUT_MS)
                                if (capturing.value && captureSeq[0] == myId) {
                                    shotActive.value = false
                                    lensHidden = false
                                    capturing.value = false
                                    android.util.Log.w("CinematixNav", "lens capture timed out")
                                }
                            }
                            captureScope.launch {
                                // التسجيل يعمل من هذه اللحظة فقط، ويُطفأ بعد
                                // اللقطة: لا كلفة على الرسم في بقية الوقت
                                lensHidden = true
                                shotActive.value = true
                                try {
                                    // نحرّر صورة الشاشة السابقة قبل تصوير
                                    // الجديدة: لا تعيش أكثر من واحدة
                                    lensShader?.dropShot()
                                    hasShot = false
                                    // إطاران: الأول يمحو الفقاعة من الرسم،
                                    // والثاني يضمن أن الطبقة سُجّلت بلا فقاعة
                                    withFrameNanos { }
                                    withFrameNanos { }
                                    val captured = layer.toImageBitmap()
                                    // الشيدر يتملّك اللقطة، ولا مرجع عندنا بعدها
                                    hasShot = lensShader?.take(captured, myId) == true
                                    shotGen = myId
                                    shotRoute = currentRouteLatest.value
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    // فشل اللقطة لا يوقف الشريط: الفقاعة
                                    // الشفافة تعود كما كانت
                                    android.util.Log.w(
                                        "CinematixNav",
                                        "lens capture failed: ${e.message}"
                                    )
                                } finally {
                                    // لا مسار يترك التسجيل أو الإخفاء مفعّلاً،
                                    // وحارس متأخر لا يصفّر تصويراً أحدث
                                    if (captureSeq[0] == myId) {
                                        shotActive.value = false
                                        lensHidden = false
                                        capturing.value = false
                                    }
                                }
                            }
                        }
                        var travelled = 0f
                        var lastX = down.position.x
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
                                if (!dragging && travelled > 6.dp.toPx()) {
                                    dragging = true
                                    // glass_nav.dart:229 — تُزرع الفتحة الحالية عند بدء السحب
                                    lastNear = Math.round(posAnim.value).coerceIn(0, count - 1)
                                }
                                if (dragging) {
                                    posTarget = slotAt(change.position.x)
                                    val near = Math.round(posTarget).coerceIn(0, count - 1)
                                    if (near != lastNear) {
                                        if (lastNear != -1) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        lastNear = near
                                    }
                                }
                                change.consume()
                            }
                        } finally {
                            pressTarget = 0f
                            dragging = false
                        }
                        if (cancelled) {
                            // يعود إلى التبويب المفتوح، ولا تنقّل
                            posTarget = if (matchedSlotLatest.value >= 0) {
                                matchedSlotLatest.value.toFloat()
                            } else {
                                posTarget
                            }
                        } else {
                            val landedSlot = Math.round(slotAt(lastX)).coerceIn(0, count - 1)
                            posTarget = landedSlot.toFloat()
                            // glass_nav.dart:243-244 — الهزّة دائماً عند الرفع،
                            // والتنقّل فقط عند تغيّر التبويب: onSelect عندهم يضع
                            // رقماً في IndexedStack، وعندنا popUpTo+restoreState
                            // فيعيد بناء الشاشة المفتوحة
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val landedTab = tabOf(landedSlot)
                            // تشخيص: التاب الذي هبطت عليه اللمسة، والتاب
                            // المفتوح الذي قُورن به، وهل نُودي onNavigate
                            Diagnostics.note(
                                "nav",
                                "tap slot=$landedSlot tab=$landedTab route=${items[landedTab].second} " +
                                    "matchedIndex=${matchedIndexLatest.value} " +
                                    "matchedSlot=${matchedSlotLatest.value} " +
                                    "onNavigate=${landedTab != matchedIndexLatest.value}"
                            )
                            if (landedTab != matchedIndexLatest.value) {
                                val tappedAt = System.currentTimeMillis()
                                onNavigateLatest.value(items[landedTab].second)
                                // الفقاعة لا تُوهم: تتبع الضغطة فوراً، فإن لم
                                // يصل الـroute إلى التاب المطلوب خلال ٤٠٠ms
                                // ترجع بنابض إلى التاب المفتوح
                                captureScope.launch {
                                    // وجهات ليست مسارات: الشاشة تتبدّل بحالة داخلية،
                                    // فلا مسار ينتظره شيء ولا بلاغ يُرسل
                                    if (!routeBacked) return@launch
                                    // حلقة قصيرة بلا لامدا تعليق متداخلة:
                                    // ٤٠٠ms سقفاً، ثم ترجع الفقاعة
                                    var waited = 0
                                    while (waited < 400 &&
                                        matchedIndexLatest.value != landedTab
                                    ) {
                                        delay(16)
                                        waited += 16
                                    }
                                    if (matchedIndexLatest.value != landedTab) {
                                        // دليل لا نظرية: هذا هو عطل الرئيسية إن
                                        // بقي بعد cp85، ويُصوّره المستخدم
                                        val fromRoute = if (matchedIndexLatest.value in items.indices) {
                                            items[matchedIndexLatest.value].second
                                        } else {
                                            "?"
                                        }
                                        // في اللوحة أيضاً، لا في ErrorReporter وحده:
                                        // الرسالة تُقرأ بنقرة واحدة من الجهاز
                                        Diagnostics.error(
                                            "nav",
                                            "nav-failed: $fromRoute -> ${items[landedTab].second} " +
                                                "(no route change within 400ms)"
                                        )
                                        ErrorReporter.report(
                                            IllegalStateException(
                                                "nav-failed: $fromRoute -> ${items[landedTab].second}"
                                            ),
                                            "التنقّل لم يُغيّر الشاشة خلال ٤٠٠ms"
                                        )
                                        posTarget = if (matchedSlotLatest.value >= 0) {
                                            matchedSlotLatest.value.toFloat()
                                        } else {
                                            posTarget
                                        }
                                    }
                                    // التنقّل وصل. السؤال الباقي: هل رُكِّبت
                                    // الشاشة فعلاً؟ هذه المسافة بين «الحالة
                                    // تغيّرت» و«الصفحة تبدّلت»، وهي عطلنا
                                    val target = items[landedTab].second
                                    var waitedShown = 0
                                    while (waitedShown < 900 &&
                                        !ErrorReporter.screenShownSince(target, tappedAt)
                                    ) {
                                        delay(16)
                                        waitedShown += 16
                                    }
                                    if (matchedIndexLatest.value == landedTab &&
                                        !ErrorReporter.screenShownSince(target, tappedAt)
                                    ) {
                                        ErrorReporter.report(
                                            IllegalStateException(
                                                "screen-not-composed: $target (route arrived)"
                                            ),
                                            "التنقّل تمّ والشاشة لم تُركَّب خلال ٩٠٠ms"
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.TopStart
        ) {
            val slotW = (maxWidth - pad * 2) / count
            val pos = posAnim.value
            val press = pressAnim.value
            val p = press.coerceIn(0f, 1.2f)
            // تمطيط سائل: st = (|vel| × 0.05).clamp(0, 0.28) × press
            val stretchVel = if (dragging) dragVel else posAnim.velocity
            val st = (kotlin.math.abs(stretchVel) * 0.05f).coerceIn(0f, 0.28f) *
                press.coerceIn(0f, 1f)
            // راحة: بيضاوي ٠٫٨٤×١٫٢٧ من الشريط. ضغط: دائرة قطرها pressedSize
            // p مقصوصة عند ١ للنابض: تجاوز النابض (حتى ١٫٢) كان يجعل الفقاعة
            // أكبر من المساحة المحفوظة لها فتُقصّ من تحت عند أقصى الضغط
            val pg = p.coerceIn(0f, 1f)
            val lensW = (restLensW + (pressedSize - restLensW) * pg) * (1f + st)
            val lensH = (restLensH + (pressedSize - restLensH) * pg) / (1f + st * 0.7f)
            val lensRadius = lensH / 2
            // left = _pad + pos × slotW + (slotW − lensW)/2، مقصوصة عند الراحة
            val lensLeftRaw = pad + slotW * pos + (slotW - lensW) / 2
            val lensLeft = if (p < 0.05f) {
                lensLeftRaw.coerceIn(2.dp, maxWidth - 2.dp - lensW)
            } else {
                lensLeftRaw
            }
            // محور الشريط داخل الصندوق الأطول: rise + h/2. الفقاعة تُوسَّط عليه
            // فتبرز فوق حافة الشريط وتحتها بالمقدار نفسه بالضبط، في الراحة
            // والضغط والسحب على السواء
            val lensTop = rise + (h - lensH) / 2


            // (أ) ظل الكبسولة وحده: أسود ٣٥٪، ضباب ٢٨، إزاحة (0,10)،
            // وspread −4 يُترجم بتصغير الصندوق ٤ نقاط (nav.dart:227)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(h)
                    .absoluteOffset(y = rise + 10.dp)
                    .padding(4.dp)
                    .shadow(
                        elevation = 28.dp,
                        shape = RoundedCornerShape(capsuleRadius - 4.dp),
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f)
                    )
            )

            // (ب) الكبسولة: قصّ بنصف قطر ٣٧، ثم بلور الخلفية، ثم الصبغة
            // #B9BCC6 ٢٦٪ ← #7C7F8A ٣٠٪ (nav.dart:235-238)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(h)
                    .absoluteOffset(y = rise)
                    .clip(RoundedCornerShape(capsuleRadius))
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFB9BCC6).copy(alpha = 0.26f),
                                Color(0xFF7C7F8A).copy(alpha = 0.30f)
                            )
                        )
                    )
            )

            // (ج) الحدّ: خطّ ١.٢ على RRect مصغّر ٠.٦، بتدرّج أبيض
            // ٥٥٪ ← ١٠٪ عند المنتصف ← ٣٠٪ (nav.dart:229-233)
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(h)
                    .absoluteOffset(y = rise)
            ) {
                val deflate = 0.6.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = 0.55f),
                            0.5f to Color.White.copy(alpha = 0.10f),
                            1.0f to Color.White.copy(alpha = 0.30f)
                        )
                    ),
                    topLeft = Offset(deflate, deflate),
                    size = Size(size.width - 2 * deflate, size.height - 2 * deflate),
                    cornerRadius = CornerRadius(capsuleRadius.toPx() - deflate),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            // (د) الصف: حشو أفقي ٦، خمس فتحات متساوية، وكل فتحة تأخذ
            // تبويبها بعكس الرقم في العربية
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(h)
                    .absoluteOffset(y = rise)
                    .padding(horizontal = pad),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until count) {
                    val item = items[tabOf(slot)]
                    // prox = (1 − |slot − pos|).clamp(0,1)
                    val prox = (1f - kotlin.math.abs(slot - pos)).coerceIn(0f, 1f)
                    // التبديل حاد عند النصف، واللون متصل (nav.dart:141)
                    val on = prox > 0.5f
                    val tint = lerp(Color.White.copy(alpha = 0.70f), Color.White, prox)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            // glass_nav.dart:323-325 — التحجيم يلفّ العمود كله،
                            // الأيقونة والملصق معاً
                            modifier = Modifier.scale(1f + 0.10f * prox * press.coerceIn(0f, 1f)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (on) item.third.first else item.third.second,
                                contentDescription = stringResource(item.first),
                                modifier = Modifier.size(25.dp),
                                tint = tint
                            )
                            // glass_nav.dart:327-334 — فراغ ٣، وحشو أفقي ٣ حول الملصق
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(modifier = Modifier.padding(horizontal = 3.dp)) {
                                Text(
                                    text = stringResource(item.first),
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

            // (هـ) الفقاعة، مكتوبة أخيراً فتُرسم فوق كل ما سبق (nav.dart:222،
            // Stack(clipBehavior: Clip.none)). ظلّها أولاً ثم هي
            val lastLensPx = remember { intArrayOf(0, 0) }
            val lastLensAt = remember { floatArrayOf(Float.NaN, Float.NaN) }
            val pcl = p.coerceIn(0f, 1f)
            // glass_nav.dart:373 — الشيدر يحتاج البرنامج واللقطة، ويُستعمل فوق
            // ٠.٠٤ من الضغط فقط؛ وما دون ذلك الفقاعة الشفافة نفسها
            val useShader = lensBrush != null && hasShot && pcl > 0.04f

            // سطر واحد عند تغيّر القرار فقط، لا في كل رسم: هو ما يقول
            // من اللوج أي فرع رُسم — شيدر أم بديل، ولماذا
            val branch = when {
                GlassLensShader.rejected -> "fallback:shader-rejected"
                lensBrush == null -> "fallback:no-shader"
                !hasShot -> "fallback:no-shot"
                pcl <= 0.04f -> "fallback:rest"
                else -> "shader"
            }
            val lastBranch = remember { arrayOfNulls<String>(1) }
            if (lastBranch[0] != branch) {
                lastBranch[0] = branch
                android.util.Log.d("CinematixNav", "lens branch: $branch")
            }

            if (!lensHidden) {
                // ظلّ الفقاعة لا وجود له في فرع الشيدر عندهم
                if (!useShader) {
                    Box(
                        modifier = Modifier
                            .absoluteOffset(x = lensLeft, y = lensTop + (2.dp + 4.dp * p))
                            .requiredSize(width = lensW, height = lensH)
                            .shadow(
                                elevation = 10.dp + 10.dp * p,
                                shape = RoundedCornerShape(lensRadius),
                                ambientColor = Color.Black.copy(alpha = 0.10f + 0.12f * p),
                                spotColor = Color.Black.copy(alpha = 0.10f + 0.12f * p)
                            )
                    )
                }

                Box(
                    modifier = Modifier
                        // absoluteOffset لا offset: الثاني يُعكس في RTL، والموضع
                        // هنا محسوب من اليسار في الحالتين
                        .absoluteOffset(x = lensLeft, y = lensTop)
                        .requiredSize(width = lensW, height = lensH)
                        // دليل مرسوم لا محسوب: مقاس العقدة كما قاسها التخطيط
                        .onSizeChanged { s ->
                            if (s.width != lastLensPx[0] || s.height != lastLensPx[1]) {
                                lastLensPx[0] = s.width
                                lastLensPx[1] = s.height
                                android.util.Log.d(
                                    "CinematixNav",
                                    "lens node measured ${s.width}x${s.height}px"
                                )
                            }
                        }
                        .onGloballyPositioned { co ->
                            val o = co.positionInRoot()
                            lensRootPx[0] = o.x
                            lensRootPx[1] = o.y
                            if (o.x.isNaN() || o.y.isNaN() ||
                                kotlin.math.abs(o.x - lastLensAt[0]) > 0.5f ||
                                kotlin.math.abs(o.y - lastLensAt[1]) > 0.5f
                            ) {
                                lastLensAt[0] = o.x
                                lastLensAt[1] = o.y
                                android.util.Log.d(
                                    "CinematixNav",
                                    "lens node at root ${o.x.toInt()},${o.y.toInt()}px"
                                )
                            }
                        }
                        .then(
                            if (useShader) {
                                Modifier.drawBehind {
                                    val sh = lensShader
                                    val br = lensBrush
                                    if (sh != null && br != null) {
                                        // اللقطة شاشة كاملة، فأصل الشيدر هو
                                        // موضع الفقاعة في الجذر مباشرة. الشيدر
                                        // يملك اللقطة، فلا نمرّر صورة
                                        val ok = sh.update(
                                            generation = shotGen,
                                            sizeWidthPx = size.width,
                                            sizeHeightPx = size.height,
                                            press = press,
                                            originXPx = lensRootPx[0],
                                            originYPx = lensRootPx[1]
                                        )
                                        if (ok) drawRect(br)
                                    }
                                }
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(lensRadius))
                                    // في الراحة: أبيض ٢٠٪ ← ٩٪ (nav.dart:103-106)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.20f - p * 0.08f),
                                                Color.White.copy(alpha = 0.09f - p * 0.03f)
                                            )
                                        )
                                    )
                            }
                        )
                        // فرع الشيدر: إطار ١pt بشفافية ٠.٢٠+٠.٣٠×p (nav.dart:317)
                        .border(
                            width = if (useShader) 1.dp else 1.dp + 0.4.dp * p,
                            color = Color.White.copy(
                                alpha = if (useShader) 0.20f + pcl * 0.30f else 0.30f + 0.35f * p
                            ),
                            shape = RoundedCornerShape(lensRadius)
                        )
                )
            }

        }
    }
}

/** عرض الشريط الجانبي، ويُقرأ من الشاشة لحجز مساحته من المحتوى. */
val NavigationRailWidth: Dp = 96.dp

/**
 * الشريط الجانبي للشاشات العريضة: تابلت، فولدابل مفتوح، أو نافذة عريضة.
 *
 * نفس الوجهات الخمس وبنفس الترتيب، عمودياً على حافة البداية. بلا سطح خلفه،
 * كشريط الأسفل بعد 179: الأيقونات والملصقات على الصفحة مباشرة، والمختار وحده
 * يُضاء. شريط الأسفل لا يُرسم في هذا العرض إطلاقاً، فالهاتف لا يتغيّر سلوكه.
 */
@Composable
fun CinematixNavigationRail(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(R.string.nav_home, "home", CinematixIcons.NavHouseFill to CinematixIcons.NavHouse),
        Triple(R.string.nav_movies, "movies", CinematixIcons.NavFilmFill to CinematixIcons.NavFilm),
        Triple(R.string.nav_series, "series", CinematixIcons.NavTvFill to CinematixIcons.NavTv),
        Triple(R.string.nav_search, "search", CinematixIcons.NavMagnifier to CinematixIcons.NavMagnifier),
        Triple(R.string.nav_account, "account", CinematixIcons.NavPersonFill to CinematixIcons.NavPerson)
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(NavigationRailWidth)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items.forEach { (labelRes, route, icons) ->
            val selected = currentRoute == route
            val tint = if (selected) Color.White else Color.White.copy(alpha = 0.62f)
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { if (!selected) onNavigate(route) }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .width(64.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(labelRes),
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
