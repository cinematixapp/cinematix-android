package com.cinematixapp.app.ui.components

import com.cinematixapp.app.util.categoryLabels
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.UiState
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.utils.ImageUtils
import com.cinematixapp.app.utils.ultraGlassMorphism
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

@Composable
fun SharedHeroCarousel(
    heroState: UiState,
    onDetailsClick: (String, String) -> Unit,
    onMoreInfoClick: (Content) -> Unit,
    onToggleMyList: (Content) -> Unit,
    isInMyList: (String) -> Boolean,
    hasProgress: (Content) -> Boolean = { false },
    onPlayTrailer: (String) -> Unit = {},
    // الهيكل العظمي لطلبٍ جارٍ فقط: شاشة تعرف أن الطلب فشل بلا كاش
    // تمرّر false وتعرض رسالة صريحة بدلاً منه
    showShimmer: Boolean = true
) {
    when (heroState) {
        // الفشل ليس طلباً جارياً: الهيكل العظمي للتحميل وحده. خطأ هنا كان
        // يُبقي الهيكل إلى الأبد على صفحة لم تجد بطلاً
        is UiState.Loading -> {
            if (showShimmer) ShimmerHeroSection()
        }
        is UiState.Error -> Unit
        // لا شيء مميّز: الواجهة الحاضنة تعرض حالتها الفارغة، فلا نرسم
        // هيكلاً عظمياً لطلب انتهى ولا صندوقاً فارغاً بلا كلام
        is UiState.Empty -> Unit
        is UiState.Success -> {
            FeaturedHeroPager(
                featuredContent = heroState.data,
                onDetailsClick = onDetailsClick,
                onMoreInfoClick = onMoreInfoClick,
                onToggleMyList = onToggleMyList,
                isInMyList = isInMyList,
                hasProgress = hasProgress,
                onPlayTrailer = onPlayTrailer
            )
        }
    }
}

@Composable
fun ShimmerHeroSection() {
    DetailedShimmerHero()
}

@Composable
fun FeaturedHeroPager(
    featuredContent: List<Content>,
    onDetailsClick: (String, String) -> Unit,
    onMoreInfoClick: (Content) -> Unit = {},
    onToggleMyList: (Content) -> Unit = {},
    isInMyList: (String) -> Boolean = { false },
    hasProgress: (Content) -> Boolean = { false },
    onPlayTrailer: (String) -> Unit = {}
) {
    if (featuredContent.isEmpty()) return

    // 1. التعديل الأول: استخدام رقم آمن بحجم القائمة لمنع قسمة الصفر والانهيارات
    val contentSize = featuredContent.size
    val safePageCount = (contentSize * 2000).coerceAtLeast(1)
    val initialPage = (contentSize * 1000).coerceAtLeast(0)
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { safePageCount }
    )

    // Detect user interaction to pause auto-scroll
    var isInteracting by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.interactionSource) {
        pagerState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> isInteracting = true
                is DragInteraction.Stop, is DragInteraction.Cancel -> isInteracting = false
            }
        }
    }

    // 2. التعديل الثاني: معالجة التهنيج عند العودة من صفحة أخرى وتغطية الاستثناءات لحماية السلايدر
    LaunchedEffect(isInteracting, contentSize) {
        if (!isInteracting && contentSize > 0) {
            // فحص أمان: إذا كان المشغل عالقاً بين صفحتين (بسبب العودة من صفحة أخرى)، قم بتسويته أولاً
            if (pagerState.currentPageOffsetFraction != 0f && !pagerState.isScrollInProgress) {
                try {
                    val targetPage = if (pagerState.currentPageOffsetFraction > 0.5f) {
                        pagerState.currentPage + 1
                    } else {
                        pagerState.currentPage
                    }
                    pagerState.animateScrollToPage(targetPage)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                }
            }

            // حلقة التقليب التلقائي
            while (true) {
                delay(3000) // 3 seconds wait
                if (!pagerState.isScrollInProgress) {
                    try {
                        pagerState.animateScrollToPage(
                            page = pagerState.currentPage + 1,
                            animationSpec = tween(durationMillis = 800)
                        )
                    } catch (e: Exception) {
                        if (e is kotlinx.coroutines.CancellationException) throw e
                    }
                }
            }
        }
    }

    val configuration = LocalConfiguration.current
    val heroHeight = configuration.screenHeightDp.dp * 0.65f
    val context = LocalContext.current

    // Optimize index and content calculations to avoid recomposition with complete null safety
    val currentVisibleIndex by remember(contentSize, pagerState.currentPage) {
        derivedStateOf {
            if (contentSize > 0) (pagerState.currentPage % contentSize).coerceIn(0, contentSize - 1) else 0
        }
    }
    val currentContent = featuredContent.getOrNull(currentVisibleIndex) ?: return

    Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            pageSpacing = 0.dp,
            contentPadding = PaddingValues(0.dp),
            beyondViewportPageCount = 1 // Optimization: Pre-load neighbor pages to prevent glitches
        ) { page ->
            val safeSize = featuredContent.size
            if (safeSize == 0) return@HorizontalPager
            val index = (page % safeSize).coerceIn(0, safeSize - 1)
            val contentItem = featuredContent.getOrNull(index) ?: return@HorizontalPager

            // Optimize offset calculation
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction

            HeroSection(
                content = contentItem,
                offset = pageOffset,
                onClick = {
                    onDetailsClick(contentItem.safeId, contentItem.type)
                }
            )
        }

        // 3. Fixed UI Hierarchy (Floating on top of Pager)
        // تم التعديل: قراءة الكاش الحقيقي مباشرة عبر الـ Flow لمنع التحديث الوهمي
        val prefs = remember { com.cinematixapp.app.PreferencesManager.getInstance(context) }
        val myList by prefs.myListFlow.collectAsState()
        val isAddedToMyList = myList.any { it.safeId == currentContent.safeId }

        val isSoon = currentContent.categories.contains("قريباً") || currentContent.isUpcoming
        val hasPromo = !currentContent.trailerUrl.isNullOrEmpty()
        val isSoonWithPromo = isSoon && hasPromo

        val handleAction = {
            onDetailsClick(currentContent.safeId, currentContent.type)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                // تم تعديل التسمية والمسافة السفلية لإنزال نقاط التمرير وزيادة المساحة للأعلى لمنع التداخل البصري
                .padding(bottom = 4.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Action Buttons (Fixed Layer)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Add to List (Toggleable)
                CinematixIconButton(
                    icon = if (isAddedToMyList) CupIcons.Check else CupIcons.Add,
                    onClick = {
                        onToggleMyList(currentContent)
                    },
                    contentDescription = "My List",
                    containerColor = Color.White.copy(alpha = 0.1f),
                    contentColor = if (isAddedToMyList) CinematixCyan else Color.White
                )

                Spacer(modifier = Modifier.width(16.dp))

                val hasWatched = remember(currentContent.safeId) { hasProgress(currentContent) }
                
                val buttonText = when {
                    isSoonWithPromo -> stringResource(R.string.hero_watch_promo)
                    isSoon -> stringResource(R.string.hero_coming_soon)
                    hasWatched -> stringResource(R.string.hero_continue_watching)
                    else -> stringResource(R.string.hero_watch_now)
                }

                val buttonIcon = when {
                    isSoonWithPromo -> CupIcons.PlayArrow
                    isSoon -> CupIcons.CalendarMonth
                    else -> CupIcons.PlayArrow
                }

                val containerColor = when {
                    isSoonWithPromo -> Color.White
                    isSoon -> Color(0xFF2D3748).copy(alpha = 0.8f)
                    else -> Color.White
                }

                val contentColor = when {
                    isSoonWithPromo -> Color.Black
                    isSoon -> Color.White.copy(alpha = 0.9f)
                    else -> Color.Black
                }

                // Watch Now / Coming Soon / Watch Promo Button
                CinematixPrimaryButton(
                    text = buttonText,
                    icon = buttonIcon,
                    onClick = {
                        if (isSoonWithPromo) {
                            val url = currentContent.trailerUrl
                            // يوتيوب أيضاً يُشغَّل في مشغلنا: المشغل يستخرج رابط
                            // البث بنفسه، فلا متصفح ولا مشغل يوتيوب خارجي
                            if (!url.isNullOrEmpty()) onPlayTrailer(url)
                        } else {
                            handleAction()
                        }
                    },
                    containerColor = containerColor,
                    contentColor = contentColor,
                    modifier = Modifier.weight(1f),
                    fontSize = 18.sp
                )

                Spacer(modifier = Modifier.width(16.dp))

                // More Info (...) opens bottom sheet
                CinematixIconButton(
                    icon = CupIcons.MoreHoriz,
                    onClick = {
                        onMoreInfoClick(currentContent)
                    },
                    contentDescription = "More"
                )
            }

            // زيادة المسافة الفاصلة بين الأزرار ونقاط التمرير لتفادي أي تداخل وضغط بصري
            Spacer(modifier = Modifier.height(20.dp))

            // 5. Pager Indicator (Fixed Layer)
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(featuredContent.size) { iteration ->
                    val isActive = currentVisibleIndex == iteration
                    val color = if (isActive) Color.White else Color.White.copy(alpha = 0.3f)
                    val width = if (isActive) 24.dp else 8.dp
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .clip(CircleShape)
                            .background(color)
                            .width(width)
                            .height(6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HeroSection(
    content: Content,
    offset: Float = 0f,
    onClick: () -> Unit = {}
) {
    val context = LocalContext.current
    // The parallax offset is in physical pixels: graphicsLayer does not mirror it, but the
    // pager does lay its neighbours out in layout order. In RTL the next page sits to the
    // left and a negative translationX pushes it further out. In LTR the next page sits at
    // [w, 2w] and the same negative value drags it to [0.55w, w], inside the viewport, so
    // the current item is joined by both neighbours at 45% of the width: a neighbour logo
    // over the title, a season line crossing a category-year line, the synopsis on itself.
    // The sign follows the direction, so LTR gets the same parallax with the neighbours out.
    val layoutDirection = LocalLayoutDirection.current
    val parallaxSign = if (layoutDirection == LayoutDirection.Rtl) 1f else -1f

    // Dynamic Alignment based on Focal Point
    val focalAlignment = if (content.enableMobileCrop) {
        val posX = (content.mobileCropPositionX ?: 50.0).toFloat()
        val posY = (content.mobileCropPositionY ?: 50.0).toFloat()
        val biasX = (posX / 50f) - 1.0f
        val biasY = (posY / 50f) - 1.0f
        BiasAlignment(biasX, biasY)
    } else {
        Alignment.Center
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val shimmer = shimmerBrush()

        // Backdrop Image (Prioritize mobileBackdropUrl and optimize size)
        SubcomposeAsyncImage(
            model = remember(content.displayBackdrop) {
                ImageRequest.Builder(context)
                    .data(ImageUtils.optimizeHeroUrl(content.displayBackdrop))
                    .crossfade(true)
                    .diskCacheKey(content.displayBackdrop) // Ensure stable cache key
                    .memoryCacheKey(content.displayBackdrop)
                    .build()
            },
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .clickable { onClick() },
            contentScale = ContentScale.Crop,
            alignment = focalAlignment,
            loading = {
                Box(modifier = Modifier.fillMaxSize().background(shimmer))
            },
            error = {
                Box(modifier = Modifier.fillMaxSize().background(shimmer))
            },
            onError = { state ->
                android.util.Log.e("HeroSection", "Error loading image: ${state.result.throwable.message}")
            }
        )

        // 2. Fixed Gradient Overlay (Moves with Pager item, but covers ONLY the image)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to CinematixBackground,
                        0.4f to CinematixBackground.copy(alpha = 0.6f),
                        1.0f to Color.Transparent,
                        startY = Float.POSITIVE_INFINITY,
                        endY = 0f
                    )
                )
        )

        // 3. Content Column (Title, Metadata, Description)
        // PARALLAX: تم عكس المعاملات لتصبح البيانات هي التي تسبق وتتحرك أسرع
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    translationX = offset * size.width * 0.45f * parallaxSign
                }
                // تعديل الهامش السفلي لإنزال العناصر فوق الأزرار قليلاً (من 120.dp إلى 112.dp) لإتاحة مساحة أكبر للصورة
                .padding(bottom = 100.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Banner Note (Above Logo)
            if (content.bannerNote.isNotEmpty()) {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = content.bannerNote,
                            fontFamily = CairoFontFamily,
                            color = CinematixCyan,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = TextStyle(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeight = 14.sp
                            )
                        )
                    }
                }
            }

            // 2. Logo
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onClick() }
                    .padding(4.dp)
            ) {
                if (content.isLogoEnabled && content.logoUrl.isNotEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(content.logoUrl)
                            .crossfade(true)
                            .size(Size.ORIGINAL)
                            .build(),
                        contentDescription = content.title,
                        modifier = Modifier
                            .heightIn(max = 80.dp)
                            .fillMaxWidth(0.6f),
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High
                    )
                } else {
                    Text(
                        text = content.title,
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // 3. Metadata Row: Year • Season X • Genres
            // الموسم يُحسب ويُحلّ قبل buildString: اللامدا ليست composable
            val maxSeason = if (content.cardLatestSeasonNumber > 0) {
                content.cardLatestSeasonNumber
            } else {
                content.seasons.maxOfOrNull { it.safeSeasonNumber } ?: 1
            }
            val seasonSuffix = stringResource(R.string.hero_season_suffix, num(maxSeason))
            // التصنيفات تُترجم هنا، قبل buildString: هي ليست composable
            val heroGenres = categoryLabels(content.genres.take(3))
            val metadataText = buildString {
                append(content.safeReleaseYear)
                if (content.isEpisodic) {
                    append(seasonSuffix)
                }
                if (heroGenres.isNotEmpty()) {
                    append(" • ${heroGenres.joinToString(" | ")}")
                }
            }
            Text(
                text = metadataText,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            if (content.description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = content.description,
                    color = Color.White,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}