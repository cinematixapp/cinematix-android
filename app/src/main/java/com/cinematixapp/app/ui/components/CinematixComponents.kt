@file:Suppress("SpellCheckingInspection")

package com.cinematixapp.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.shadow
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
    onNavigate: (String) -> Unit
) {
    val items = listOf(
        Triple("الرئيسية", "home", CinematixIcons.HouseFill to CinematixIcons.House),
        Triple("أفلام", "movies", CinematixIcons.FilmFill to CinematixIcons.Film),
        Triple("مسلسلات", "series", CinematixIcons.TvFill to CinematixIcons.Tv),
        Triple("تصفح", "search", CinematixIcons.MagnifyingGlassBold to CinematixIcons.MagnifyingGlass),
        Triple("حسابي", "account", CinematixIcons.PersonCropCircleFill to CinematixIcons.PersonCropCircle)
    )

    // من لقطات المرجع: كبسولة عائمة، والمحدد دائرة أكبر منها تتجاوزها من أعلى
    // وأسفل. الكبسولة تُرسم وحدها، والدائرة طفل فوقها لا داخلها، فلا يقصّها
    // الأب. والقياسات من الصورة: 56 للكبسولة و64 للدائرة، أي 4 أعلى و4 أسفل
    val capsuleHeight = 56.dp
    val selectedSize = 64.dp
    val capsuleColor = Color(0xFF16161A).copy(alpha = 0.92f)
    val selectedFill = Color(0xFF2E2E35)
    val idleColor = Color(0xFF9C9CA6)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            // شريط النظام: الشريط العائم لا يجلس فوق أزرار الجهاز
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(capsuleHeight)
                .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(100.dp),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                )
                .clip(RoundedCornerShape(100.dp))
                .background(capsuleColor)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(100.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(selectedSize),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (label, route, icons) ->
                val isSelected = currentRoute == route

                // الأبيض للمحدد وحده، والرمادي للبقية: لا خط ولا صندوق
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else idleColor,
                    label = "tab_content_color"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (!isSelected) onNavigate(route) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(selectedSize)
                                .clip(CircleShape)
                                .background(selectedFill),
                            contentAlignment = Alignment.Center
                        ) {
                            TabItemContent(icons.first, label, contentColor, selected = true)
                        }
                    } else {
                        TabItemContent(icons.second, label, contentColor, selected = false)
                    }
                }
            }
        }
    }
}

/** أيقونة فوق نصّها: الحجم والمسافة نفساهما في الحالتين، فيتساوى الارتفاع. */
@Composable
private fun TabItemContent(
    icon: ImageVector,
    label: String,
    color: Color,
    selected: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(if (selected) 23.dp else 22.dp),
            tint = color
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            textAlign = TextAlign.Center
        )
    }
}