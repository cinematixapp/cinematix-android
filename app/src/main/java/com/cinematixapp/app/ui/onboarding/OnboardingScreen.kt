package com.cinematixapp.app.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.cinematixapp.app.ui.components.CupIcons

/**
 * بيانات القصة الواحدة في واجهة الاستعراض (Onboarding Story Model)
 *
 * الصورة مورد داخل التطبيق لا رابط بعيد: شاشات الاستعراض أول ما يراه المستخدم
 * على أول تشغيل، وكانت تنتظر الشبكة قبل أن تظهر. الصور محزومة بعرض 960 بكسل
 * (عرض الشاشة على الهاتف) فتبقى حادة على الشاشات الكثيفة.
 */
data class OnboardingStory(
    val id: Int,
    val titleRes: Int,
    val descriptionRes: Int,
    val badgeRes: Int,
    val icon: ImageVector,
    val accentColor: Color,
    val gradientColors: List<Color>,
    val imageRes: Int,
    val isFullMockup: Boolean = true,
    val fadeStartFraction: Float = 0.6f,
    val fadeEndFraction: Float = 0.95f
)

// مصادر الصور الخمس (للإعادة التوليد إن تغيّرت الرسومات):
//   onboarding_1  https://i.ibb.co/6R6cyK4M/20260904-213025.png   961x1920
//   onboarding_2  https://i.ibb.co/p6W2L9KM/20260904-214427.png   960x681
//   onboarding_3  https://i.ibb.co/9k0ZMVcx/20260904-213227.png   961x1920
//   onboarding_4  https://i.ibb.co/svCsMH8f/20260904-213603.png   961x1920
//   onboarding_5  https://i.ibb.co/tp405J21/20260904-214227.png   960x973
// حُوّلت PNG إلى WebP بجودة 86 مع الحفاظ على المقاس: 6.5MB صارت 598KB.
// لا تُحوَّل إلى AVIF: أندرويد لا يفكّها أصلاً قبل API 31 وminSdk هنا 24.
val defaultOnboardingStories = listOf(
    OnboardingStory(
        id = 1,
        titleRes = R.string.onboarding_1_title,
        descriptionRes = R.string.onboarding_1_desc,
        badgeRes = R.string.onboarding_1_badge,
        icon = CupIcons.Movie,
        accentColor = Color(0xFF00E5FF),
        gradientColors = listOf(Color(0xFF0038A8), Color(0xFF5100B6), Color(0xFF1B0033)),
        imageRes = R.drawable.onboarding_1,
        isFullMockup = true,
        // الحل السحري: التدريج هيبدأ من 60% ويوصل لشفافية كاملة عند 83% عشان يختفي تماماً قبل خط القص
        fadeStartFraction = 0.60f,
        fadeEndFraction = 0.83f
    ),
    OnboardingStory(
        id = 2,
        titleRes = R.string.onboarding_2_title,
        descriptionRes = R.string.onboarding_2_desc,
        badgeRes = R.string.onboarding_2_badge,
        icon = CupIcons.PlayCircle,
        accentColor = Color(0xFF00E676),
        gradientColors = listOf(Color(0xFF0044CC), Color(0xFF6B00B6), Color(0xFF1A0033)),
        imageRes = R.drawable.onboarding_2,
        isFullMockup = false,
        fadeStartFraction = 0.85f,
        fadeEndFraction = 1.0f
    ),
    OnboardingStory(
        id = 3,
        titleRes = R.string.onboarding_3_title,
        descriptionRes = R.string.onboarding_3_desc,
        badgeRes = R.string.onboarding_3_badge,
        icon = CupIcons.ChildCare,
        accentColor = Color(0xFFFFD700),
        gradientColors = listOf(Color(0xFF0052D4), Color(0xFF6500B6), Color(0xFF1F0038)),
        imageRes = R.drawable.onboarding_3,
        isFullMockup = true,
        fadeStartFraction = 0.60f,
        fadeEndFraction = 0.83f
    ),
    OnboardingStory(
        id = 4,
        titleRes = R.string.onboarding_4_title,
        descriptionRes = R.string.onboarding_4_desc,
        badgeRes = R.string.onboarding_4_badge,
        icon = CupIcons.FileDownload,
        accentColor = Color(0xFFFF3D00),
        gradientColors = listOf(Color(0xFF003BB3), Color(0xFF7A00B6), Color(0xFF22003B)),
        imageRes = R.drawable.onboarding_4,
        isFullMockup = true,
        fadeStartFraction = 0.60f,
        fadeEndFraction = 0.83f
    ),
    OnboardingStory(
        id = 5,
        titleRes = R.string.onboarding_5_title,
        descriptionRes = R.string.onboarding_5_desc,
        badgeRes = R.string.onboarding_5_badge,
        icon = CupIcons.AutoAwesome,
        accentColor = Color(0xFFE040FB),
        gradientColors = listOf(Color(0xFF002B99), Color(0xFF8800B6), Color(0xFF280042)),
        imageRes = R.drawable.onboarding_5,
        isFullMockup = false,
        fadeStartFraction = 0.85f,
        fadeEndFraction = 1.0f
    )
)

private const val STORY_DURATION_MS = 5000L

@Composable
fun OnboardingScreen(
    stories: List<OnboardingStory> = defaultOnboardingStories,
    onOnboardingFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { stories.size })
    var isPaused by remember { mutableStateOf(false) }

    val currentIndex = pagerState.currentPage
    val currentStory = stories[currentIndex]

    LaunchedEffect(currentIndex, isPaused, pagerState.isScrollInProgress) {
        if (!isPaused && !pagerState.isScrollInProgress) {
            delay(STORY_DURATION_MS)
            if (pagerState.currentPage < stories.size - 1) {
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            } else {
                onOnboardingFinished()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = currentStory.gradientColors
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 16.dp, bottom = 24.dp)
        ) {
            // الشريط العلوي: زر التخطي
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.3f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable { onOnboardingFinished() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.common_skip),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Icon(
                            imageVector = CupIcons.SkipNext,
                            contentDescription = stringResource(R.string.common_skip),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // هيكل الـ Pager مع فصل جذري بين الصورة والنص
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val story = stories[page]

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(page) {
                            detectTapGestures(
                                onPress = {
                                    isPaused = true
                                    tryAwaitRelease()
                                    isPaused = false
                                },
                                onTap = { offset ->
                                    val screenWidth = size.width
                                    if (offset.x > screenWidth * (2f / 3f)) {
                                        if (pagerState.currentPage > 0 && !pagerState.isScrollInProgress) {
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                            }
                                        }
                                    } else {
                                        if (pagerState.currentPage < stories.size - 1 && !pagerState.isScrollInProgress) {
                                            scope.launch {
                                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                            }
                                        } else if (!pagerState.isScrollInProgress) {
                                            onOnboardingFinished()
                                        }
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 20.dp)
                ) {
                    // مساحة الصورة
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        PhoneMockupPreview(story = story)
                    }

                    // منطقة النصوص
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = if (story.id == 5) 24.dp else 4.dp, top = 16.dp)
                    ) {
                        Text(
                            text = stringResource(story.titleRes),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            lineHeight = 32.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stringResource(story.descriptionRes),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
            }

            // العناصر السفلية (ثابتة مكانها بدون أي إزاحة إضافية)
            //
            // خلفية بلون الصفحة تحت «استكشف الآن» والنقاط الأربع: كانت تُرسم فوق
            // صورة الشاشة مباشرة، فيضيع الزر الأبيض والنقشات حين تكون الصورة
            // فاتحة تحتها. الشريط يبدأ شفافاً ثم يصير لون الصفحة نفسه، فلا يُرى
            // حده ويبقى كل ما فيه مقروءاً.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.35f to currentStory.gradientColors.last(),
                            1f to currentStory.gradientColors.last()
                        )
                    )
                    .padding(top = 20.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = currentIndex == stories.size - 1,
                        enter = fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.85f),
                        exit = fadeOut(animationSpec = tween(200)) + scaleOut(targetScale = 0.85f)
                    ) {
                        Button(
                            onClick = onOnboardingFinished,
                            modifier = Modifier
                                .height(46.dp)
                                .widthIn(min = 160.dp, max = 200.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_explore),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                OnboardingDotsIndicator(
                    totalDots = stories.size,
                    selectedIndex = currentIndex,
                    onDotClick = { index ->
                        if (!pagerState.isScrollInProgress) {
                            scope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun OnboardingDotsIndicator(
    totalDots: Int,
    selectedIndex: Int,
    onDotClick: (Int) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        repeat(totalDots) { index ->
            val isSelected = index == selectedIndex
            val size by animateDpAsState(
                targetValue = if (isSelected) 18.dp else 9.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                label = "DotSize"
            )
            val alpha by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0.35f,
                animationSpec = tween(300),
                label = "DotAlpha"
            )

            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alpha))
                    .clickable { onDotClick(index) }
            )
        }
    }
}

@Composable
fun PhoneMockupPreview(story: OnboardingStory) {
    if (story.isFullMockup) {
        AsyncImage(
            model = story.imageRes,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = 0.99f
                    scaleX = 1.18f
                    scaleY = 1.18f
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height * story.fadeStartFraction,
                            endY = size.height * story.fadeEndFraction
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )
    } else {
        AsyncImage(
            model = story.imageRes,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = 0.99f
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black, Color.Transparent),
                            startY = size.height * story.fadeStartFraction,
                            endY = size.height * story.fadeEndFraction
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )
    }
}