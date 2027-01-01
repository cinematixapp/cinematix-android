package com.cinematixapp.app.ui.details

import com.cinematixapp.app.util.categoryLabels
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.DetailsSpacing
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.cinematixapp.app.data.*
import com.cinematixapp.app.utils.FormatUtils
import com.cinematixapp.app.ui.components.*
import com.cinematixapp.app.ui.components.singleClickable
import com.cinematixapp.app.ui.details.components.*
import com.cinematixapp.app.ui.player.*
import com.cinematixapp.app.ui.theme.*
import kotlinx.coroutines.launch
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.num

/**
 * واجهة تفاصيل المسلسل (أو الأعمال متعددة الحلقات والمواسم).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesDetailsContent(
    content: Content,
    selectedSeason: Season?,
    selectedTab: String,
    similarContent: List<Content>,
    backgroundColor: Color,
    uiState: DetailsUiState,
    isSimilarFailed: Boolean = false,
    onRetrySimilar: () -> Unit = {},
    effectiveIsSoon: Boolean = false,
    episodeSortOrder: String = "ASC",
    isGridView: Boolean = false,
    watchedEpisodeIds: Set<String> = emptySet(), // --- NEW: استقبال القائمة هنا ---
    onToggleSort: () -> Unit = {},
    onLayoutToggle: (Boolean) -> Unit = {},
    onSeasonSelect: (Season) -> Unit,
    onTabSelect: (String) -> Unit,
    onBackClick: () -> Unit,
    onContentClick: (String, String) -> Unit,
    onPlayClick: (String, String, Episode?) -> Unit,
    onContinueWatchingClick: () -> Unit = {},
    onDownloadClick: (String) -> Unit,
    onSeasonClick: () -> Unit = {},
    onServersReady: (List<Server>, String, TdmAction, Episode?) -> Unit = { _, _, _, _ -> },
    onMoreInfoClick: () -> Unit,
    onMyListClick: () -> Unit,
    onReportClick: (Episode?) -> Unit,
    onCommentsClick: (() -> Unit)? = {},
    // هل قُرئ مفتاح التعليقات؟ قبل ذلك تبقى خانته محجوزة لا غائبة
    commentsResolved: Boolean = true,
    isAddedToMyList: Boolean = false,
    latestProgress: PlaybackProgress? = null,
    isDynamicColorsEnabled: Boolean = true,
    /** حلقة يشير إليها إشعار: تُمرَّر إلى العرض وتُبرز وتُمرَّر إليها الصفحة */
    revealEpisodeNumber: Int? = null,
    /** موسم الإشعار: الإبراز لا يحدث إلا إذا كان المعروض هو الموسم المذكور */
    revealSeasonNumber: Int? = null
) {
    val context = LocalContext.current
    val onComingSoonTap = rememberComingSoonReminder(content)
    val config = LocalConfiguration.current

    val primaryColor = (uiState as? DetailsUiState.Success)?.primaryColor ?: CinematixCyan
    val accentColorFromState = (uiState as? DetailsUiState.Success)?.accentColor
    val accentColor = if (isDynamicColorsEnabled) (accentColorFromState ?: primaryColor) else CinematixCyan

    val ratingValue = remember(content.safeRating) { content.safeRating.toDoubleOrNull() ?: 0.0 }
    val showRating = ratingValue > 0.0
    // حالة واحدة لحلّ طاقم التبويب؛ الشريط يقرأ المستند مباشرة
    val resolvedCast = rememberResolvedCast(content)

    val gridState = rememberLazyGridState()
    // الإبراز مشروط بالموسم. لو حُذف موسم الإشعار بقيت الصفحة على موسمها
    // الافتراضي، وكانت حلقة تحمل الرقم نفسه في الموسم الآخر فكانت تُبرز كأنها
    // المقصودة. وبلا موسم في الإشعار لا نُبرز إلا إذا كان للعمل موسم واحد.
    val revealSeasonMatches = if (revealSeasonNumber != null) {
        selectedSeason?.safeSeasonNumber == revealSeasonNumber
    } else {
        content.seasons.size <= 1
    }

    val coroutineScope = rememberCoroutineScope()

    // مصدر واحد للحلقات: حلقات الموسم المختار إن كانت قد وصلت، وإلا حلقات
    // الحالة مفلترة على رقم الموسم. كانت الشاشة تقرأ كائن الموسم وحده، وكائن
    // الموسم يصل من الكارت بلا حلقات، فيُقرأ الغياب كأنه جواب: «(0)» ثم
    // «لا توجد حلقات» قبل أن تصل القراءة. هذه هي الشكوى نفسها أربع مرات.
    val detailsState = uiState as? DetailsUiState.Success
    val stateEpisodes = detailsState?.episodes.orEmpty()
    val episodesLoadingNow = detailsState?.isEpisodesLoading == true
    val seasonEpisodes = selectedSeason?.episodes.orEmpty()
    val episodes = seasonEpisodes.ifEmpty {
        val seasonNumber = selectedSeason?.safeSeasonNumber ?: 1
        stateEpisodes.filter { it.safeSeasonNumber == seasonNumber }
    }
    // العدد معلوم فقط بعد جواب فعلي: لا رقم ولا رسالة فراغ والقراءة جارية
    // معلوم إذا كانت الحلقات بين أيدينا، أو إذا انتهت القراءة فعلاً (فيكون
    // الصفر جواباً لا غياباً). وإعادة قراءة وحلقات معروضة تُبقي الرقم ظاهراً
    val episodesKnown = episodes.isNotEmpty() ||
        (!episodesLoadingNow && detailsState != null)
    val sortedEpisodes = remember(episodes, episodeSortOrder) {
        try {
            if (episodeSortOrder == "ASC") {
                episodes.sortedBy { it.safeEpisodeNumber }
            } else {
                episodes.sortedByDescending { it.safeEpisodeNumber }
            }
        } catch (e: Exception) {
            episodes // Fallback to unsorted if sort fails
        }
    }

    // Safe Data Resolvers to avoid NullPointerExceptions on `.ifEmpty`
    val safeBackdropUrl = remember(selectedSeason, content.backdrop) {
        val sBackdrop = selectedSeason?.backdrop
        val cBackdrop = content.backdrop
        if (!sBackdrop.isNullOrEmpty()) sBackdrop else if (!cBackdrop.isNullOrEmpty()) cBackdrop else ""
    }

    val safeLogoUrl = remember(selectedSeason, content.logoUrl) {
        val sLogo = selectedSeason?.logoUrl
        val cLogo = content.logoUrl
        if (!sLogo.isNullOrEmpty()) sLogo else if (!cLogo.isNullOrEmpty()) cLogo else ""
    }

    val safeDescriptionText = remember(selectedSeason, content.description) {
        val sDesc = selectedSeason?.description
        val cDesc = content.description
        if (!sDesc.isNullOrBlank()) sDesc.trim() else if (!cDesc.isNullOrBlank()) cDesc.trim() else ""
    }

    // الاتجاه يتبع اللغة: عربي من اليمين وإنجليزي من اليسار. فرض اليمين كان
    // يجعل الإنجليزية تُرسم من اليمين، وهو ما لا يُقرأ
    CompositionLocalProvider(LocalLayoutDirection provides LocalLayoutDirection.current) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hero & Logo
            item(span = { GridItemSpan(3) }) {
                Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        // بلا Precision.EXACT: المعنى الحرفي له أن الصورة يجب أن
                        // تُفكّ بمقاس الطلب بالضبط، وصورة كبيرة لا تُفكّ كذلك،
                        // فيعود الطلب فاشلاً وتُعرض المساحة فارغة — وهو ما رآه
                        // صاحب الحساب على صفحة موانا: لا خلفية ولا عنوان
                        val backdropRequest = remember(safeBackdropUrl) {
                            ImageRequest.Builder(context)
                                .data(safeBackdropUrl)
                                .crossfade(true)
                                .diskCacheKey(safeBackdropUrl)
                                .memoryCacheKey(safeBackdropUrl)
                                .build()
                        }

                        // الخلفية الاحتياطية تُرسم فقط حتى تصل الصورة: كانت
                        // تُرسم دائماً فتُظهر حدّها السفلي خطاً أفقياً حين تبهت
                        // الصورة فوقها. ونهايتها بلون الصفحة نفسه، فلا حدّ حتى
                        // حين لا صورة
                        var backdropLoaded by remember(safeBackdropUrl) { mutableStateOf(false) }
                        if (!backdropLoaded) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            // نفس خلفية الصفحة: الطبقة التي تظهر
                                            // قبل الغلاف كانت أغمق منها فتُقرأ
                                            // مستطيلاً أسود منفصلاً
                                            0.0f to CinematixBackground,
                                            0.72f to CinematixBackground.copy(alpha = 0.86f),
                                            1.0f to Color.Transparent
                                        )
                                    )
                            )
                        }
                        AsyncImage(
                            model = backdropRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Black,
                                                0.74f to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                },
                            onSuccess = { backdropLoaded = true },
                            contentScale = ContentScale.Crop,
                            alignment = calculateHeroAlignment(
                                selectedSeason?.enableMobileCrop ?: content.enableMobileCrop,
                                selectedSeason?.mobileCropPositionX ?: content.mobileCropPositionX,
                                selectedSeason?.mobileCropPositionY ?: content.mobileCropPositionY
                            )
                        )

                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .padding(16.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(0.4f))
                        ) {
                            Icon(
                                CupIcons.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        // شعار فشل تحميله لا يُترك فراغاً: يعود النص عنواناً
                        var logoFailed by remember(safeLogoUrl) { mutableStateOf(false) }
                        if (content.isLogoEnabled && safeLogoUrl.isNotEmpty() && !logoFailed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(modifier = Modifier.height(16.dp))

                                val logoRequest = remember(safeLogoUrl) {
                                    ImageRequest.Builder(context)
                                        .data(safeLogoUrl)
                                        .crossfade(true)
                                        .diskCacheKey(safeLogoUrl)
                                        .memoryCacheKey(safeLogoUrl)
                                        .build()
                                }

                                AsyncImage(
                                    model = logoRequest,
                                    contentDescription = content.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 110.dp),
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.High,
                                    onError = { logoFailed = true }
                                )
                            }
                        } else {
                            // Fallback to Title Text if logo is missing or disabled
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = content.title,
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Content Info Row (Age Rating, Duration, Rating, Note)
                    // الاحتفاظ بالمدة المكتشفة بشكل آمن لمنع الوميض والانهيار
                    var persistedDuration by remember(content.safeId) { mutableStateOf<String?>(null) }

                    // تحديث الحالة بشكل آمن خارج مرحلة الرسم (Composition) لمنع الانهيار
                    LaunchedEffect(content.smartDuration) {
                        val duration = content.smartDuration
                        if (!duration.isNullOrBlank()) {
                            persistedDuration = duration
                        }
                    }

                    if (content.ageRating != null || content.smartDuration != null || showRating || content.bannerNote.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))

                        // منطق ألوان وسام السن
                        val ageText = content.ageRating ?: ""
                        val ageBadgeColor = remember(ageText) {
                            when {
                                ageText.contains("18") || ageText.contains("R", ignoreCase = true) -> Color(0xFFB71C1C)
                                ageText.contains("16") -> Color(0xFFE65100)
                                ageText.contains("13") || ageText.contains("PG", ignoreCase = true) -> Color(0xFFFFA000)
                                else -> Color(0xFF2E7D32)
                            }
                        }

                        // استخدام CompositionLocalProvider لإلغاء الحد الأدنى لمساحة اللمس (48dp) لتقليص الارتفاع
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                var needsDot = false

                                // 1. التصنيف العمري (وسام ملون احترافي)
                                if (!content.ageRating.isNullOrBlank()) {
                                    Surface(
                                        color = ageBadgeColor,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = content.ageRating.orEmpty(),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                lineHeight = 11.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 1.dp)
                                        )
                                    }
                                    needsDot = true
                                }

                                // 2. ملاحظة العمل (وسام زجاجي - مترجم/مدبلج)
                                if (content.bannerNote.isNotEmpty()) {
                                    if (needsDot) {
                                        Text(
                                            text = " • ",
                                            color = Color.White.copy(alpha = 0.4f),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.White.copy(alpha = 0.15f))
                                            .border(
                                                0.5.dp,
                                                Color.White.copy(alpha = 0.2f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = content.bannerNote,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            style = TextStyle(
                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                lineHeight = 11.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 0.dp)
                                        )
                                    }
                                    needsDot = true
                                }

                                // 3. مدة العمل
                                val durationToDisplay = persistedDuration ?: content.smartDuration
                                if (!durationToDisplay.isNullOrBlank()) {
                                    val formatted = FormatUtils.formatDuration(durationToDisplay)
                                    if (formatted.isNotEmpty()) {
                                        if (needsDot) {
                                            Text(
                                                text = " • ",
                                                color = Color.White.copy(alpha = 0.4f),
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = formatted,
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        needsDot = true
                                    }
                                }

                                // 4. التقييم
                                if (showRating) {
                                    if (needsDot) {
                                        Text(
                                            text = " • ",
                                            color = Color.White.copy(alpha = 0.4f),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(id = com.cinematixapp.app.R.drawable.ic_tmdb),
                                                contentDescription = "TMDB",
                                                tint = Color.Unspecified,
                                                modifier = Modifier.size(width = 28.dp, height = 12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = content.safeRating,
                                                color = Color.White.copy(alpha = 0.9f),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // توازن المسافات
                    Spacer(modifier = Modifier.height(0.dp))
                }
            }

            // 2. Main Action Buttons Row
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = DetailsSpacing.ButtonsVerticalPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CinematixIconButton(
                        icon = if (isAddedToMyList) CupIcons.Check else CupIcons.Add,
                        onClick = onMyListClick,
                        contentDescription = "My List",
                        containerColor = Color.White.copy(alpha = 0.1f),
                        contentColor = if (isAddedToMyList) accentColor else Color.White
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    val isEpisodeProgress = latestProgress != null &&
                            latestProgress.type == "episode" &&
                            !latestProgress.episodeInfo.isNullOrBlank()

                    if (isEpisodeProgress && !effectiveIsSoon) {
                        // زر "متابعة مشاهدة" للمسلسلات مع شريط التقدم (تم تعديل العرض ليطابق طول النص)
                        Button(
                            onClick = onContinueWatchingClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // 1. أيقونة التشغيل في الأول
                                Icon(
                                    imageVector = CupIcons.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(24.dp)
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                // 2. العمود اللي شايل النص وشريط التقدم
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.width(IntrinsicSize.Max)
                                ) {
                                    // الأرقام المحفوظة أولاً؛ تحليل النص احتياط لسجل قديم فقط
                                    val savedEpisodeText = if ((latestProgress?.episodeNumber ?: 0) > 0) {
                                        stringResource(R.string.player_episode_number, num(latestProgress!!.episodeNumber))
                                    } else ""
                                    val savedSeasonText = if ((latestProgress?.seasonNumber ?: 0) > 0) {
                                        stringResource(R.string.player_season_number, num(latestProgress!!.seasonNumber))
                                    } else ""
                                    val savedSeparator = stringResource(R.string.player_list_separator)
                                    val formattedEpisodeInfo = remember(latestProgress?.episodeInfo, savedEpisodeText, savedSeasonText) {
                                        val info = latestProgress?.episodeInfo ?: ""
                                        if (savedEpisodeText.isNotEmpty() && savedSeasonText.isNotEmpty()) {
                                            "$savedEpisodeText$savedSeparator$savedSeasonText"
                                        } else if (info.contains(":") && info.contains("الحلقة") && info.contains("الموسم")) {
                                            val parts = info.split(":")
                                            val season = parts.getOrNull(0)?.trim() ?: ""
                                            val episode = parts.getOrNull(1)?.trim() ?: ""
                                            "$episode، $season"
                                        } else {
                                            info
                                        }
                                    }

                                    // نص الحلقة والموسم
                                    Text(
                                        text = formattedEpisodeInfo,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    // شريط تقدم مخصص يمتد بعرض النص بالكامل (fillMaxWidth)
                                    val progressFraction = remember(latestProgress?.progressAsFloat) {
                                        val prog = latestProgress?.progressAsFloat ?: 0f
                                        if (prog.isNaN()) 0f else prog.coerceIn(0f, 1f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color.Gray.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progressFraction)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(CinematixCyan)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Standard Button
                        // نفس قاعدة صفحة الفيلم: الغياب يُعلن بعد وصول المستند
                        // فقط، والمسلسل الحلقاتي لا يُحكم عليه هنا لأن زرّه ينزل
                        // إلى قائمة الحلقات ولكل حلقة مصدرها
                        val seriesHasSource = content.servers.any {
                            it.isActive && (it.url.isNotBlank() || it.downloadUrl.isNotBlank())
                        }
                        val seriesDocumentLoaded = (uiState as? DetailsUiState.Success)?.documentLoaded == true
                        val seriesSourceMissing = seriesDocumentLoaded && !seriesHasSource && !content.isEpisodic
                        CinematixDetailsActionButton(
                            text = when {
                                effectiveIsSoon -> stringResource(R.string.details_action_soon)
                                seriesSourceMissing -> stringResource(R.string.details_source_not_ready)
                                else -> stringResource(R.string.details_action_watch_now)
                            },
                            isSoon = effectiveIsSoon,
                            enabled = !seriesSourceMissing,
                            onClick = {
                                if (effectiveIsSoon) {
                                    onComingSoonTap()
                                } else if (seriesSourceMissing) {
                                    // لا مصدر: لا يُفتح مشغّل لا يعمل
                                } else {
                                    if (content.isEpisodic) {
                                        coroutineScope.launch {
                                            gridState.animateScrollToItem(6)
                                        }
                                    } else {
                                        onPlayClick(content.safeId, content.type, null)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    CinematixIconButton(
                        icon = CupIcons.MoreHoriz,
                        onClick = onMoreInfoClick,
                        contentDescription = "More"
                    )
                }
            }

            // 2.1 Season Selector
            if (content.isEpisodic && content.seasons.isNotEmpty() && !content.isUpcoming) {
                item(span = { GridItemSpan(3) }) {
                    Box(modifier = Modifier) {
                        SeasonDropdown(
                            seasons = content.seasons,
                            selectedSeason = selectedSeason,
                            onSeasonSelect = onSeasonSelect,
                            onSeasonClick = onSeasonClick
                        )
                    }
                }
            }

            // 3. Series Metadata Section
            item(span = { GridItemSpan(3) }) {
                Column(
                    modifier = Modifier,
                    horizontalAlignment = Alignment.Start
                ) {
                    val seasonYear = selectedSeason?.safeReleaseYear ?: 0
                    val yearToShow = if (seasonYear > 0) seasonYear else content.safeReleaseYear
                    val yearText = if (yearToShow > 0) yearToShow.toString() else ""
                    val episodesCount = episodes.size
                    // النصان يُحسبان داخل التركيب، لأن buildString ليست @Composable
                    val seasonLabel = stringResource(R.string.details_season, num(selectedSeason?.safeSeasonNumber ?: 1))
                    val episodeCountLabel = stringResource(R.string.details_episode_count, num(episodesCount))
                    // التصنيفات تُترجم قبل buildString: هي ليست composable
                    val seriesQualitative = categoryLabels((content.displayCategories + content.displayGenres).distinct().take(3))

                    val metadataText = buildString {
                        try {
                            append(yearText)
                            if (content.isEpisodic) {
                                if (yearText.isNotEmpty()) append(" • ")
                                append(seasonLabel)
                                if (!effectiveIsSoon && episodesKnown && episodesCount > 0) {
                                    append(" • $episodeCountLabel")
                                }
                            }

                            if (seriesQualitative.isNotEmpty()) {
                                append(" • ${seriesQualitative.joinToString(" | ")}")
                            }
                        } catch (e: Exception) {
                            // Fallback in case of parsing errors during list building
                        }
                    }

                    Text(
                        text = metadataText,
                        color = Color.Gray,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(DetailsSpacing.MetadataToDescription))

                    Text(
                        text = safeDescriptionText,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Start,
                        lineHeight = 22.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // الشريط العلوي: طاقم المستند دائماً، لا TMDB ولا استبدال
                    val stripCast = content.cast
                    if (stripCast.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(DetailsSpacing.DescriptionToCast))
                        Text(
                            text = stringResource(R.string.details_cast_prefix, stripCast.take(3).joinToString(stringResource(R.string.player_list_separator))),
                            color = Color.Gray,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4. Secondary Actions Row
            item(span = { GridItemSpan(3) }) {
                HorizontalDivider(
                    modifier = Modifier
                        .padding(top = DetailsSpacing.DividerTopPadding),
                    color = Color.White.copy(alpha = 0.1f),
                    thickness = 1.dp
                )
            }

            item(span = { GridItemSpan(3) }) {
                // إعلان الموسم أولاً، ثم إعلان العمل نفسه: الزر يُرسم من حسم
                // العمل، فلا يجوز أن يكون بلا رابط حين لا يكون للموسم إعلان
                val effectiveAdLink = when {
                        !selectedSeason?.trailerUrl.isNullOrEmpty() -> selectedSeason?.trailerUrl
                        !selectedSeason?.adLink.isNullOrEmpty() -> selectedSeason?.adLink
                        content.trailerUrl?.isNotEmpty() == true -> content.trailerUrl
                        content.adLink.isNotEmpty() -> content.adLink
                        else -> null
                    }
                    if (!effectiveAdLink.isNullOrEmpty()) {
                        LaunchedEffect(effectiveAdLink) {
                            TrailerPlayerActivity.prefetch(context, effectiveAdLink, content.poster)
                        }
                    }

                    // لكل خانة حالتان لا ثالثة: محجوزة حتى يُعرف الجواب، ثم زر
                    // أو لا شيء. الفارغة تخرج من الصفّ فيتوزّع الباقي على العرض
                    // كلّه بالتساوي، بلا فراغ في الطرف ولا مجموعة منزاحة
                    // الجواب محسوم مرة واحدة عند الفتح (DetailsActions)، لا
                    // يُعاد حسابه من نسخة العمل التي تتبدّل عند وصول المستند
                    val actions = (uiState as? DetailsUiState.Success)?.actions
                    val rowReady = actions != null && commentsResolved
                    val trailerState = if (actions?.hasTrailer == true) {
                        ActionSlotState.Present
                    } else {
                        ActionSlotState.Absent
                    }
                    val commentsState = if (commentsResolved && onCommentsClick != null) {
                        ActionSlotState.Present
                    } else {
                        ActionSlotState.Absent
                    }

                    if (!rowReady) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = DetailsSpacing.SecondaryActionsPadding,
                                    bottom = 2.dp
                                ),
                            verticalAlignment = Alignment.Top
                        ) {
                            repeat(3) { ActionCellPlaceholder() }
                        }
                        return@item
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = DetailsSpacing.SecondaryActionsPadding,
                                bottom = 2.dp
                            ),
                        verticalAlignment = Alignment.Top
                    ) {
                        ActionCell(trailerState) { enabled ->
                            MovieActionIcon(
                                icon = CupIcons.PlayCircleFilled,
                                label = stringResource(R.string.details_action_trailer),
                                enabled = enabled,
                                onClick = { effectiveAdLink?.let { onPlayClick(it, "trailer", null) } }
                            )
                        }
                        ActionCell(ActionSlotState.Present) { _ ->
                            // داخل لامبدا: النصوص تُقرأ هنا
                            val shareChooserTitle = stringResource(R.string.details_share_series)
                            val shareTemplate = stringResource(R.string.details_share_text)
                            MovieActionIcon(
                                icon = CupIcons.Reply,
                                label = stringResource(R.string.details_action_share),
                                onClick = {
                                    val shareText = shareTemplate.format(content.title)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, shareChooserTitle))
                                }
                            )
                        }
                        ActionCell(commentsState) { enabled ->
                            MovieActionIcon(
                                icon = CupIcons.Comment,
                                label = stringResource(R.string.details_action_comments),
                                enabled = enabled,
                                onClick = { onCommentsClick?.invoke() }
                            )
                        }
                    }
            }

            // 5. Series Tabs
            item(span = { GridItemSpan(3) }) {
                // لا رقم قبل أن نعرف: «(0)» كانت تُقرأ كحقيقة قبل وصول الحلقات
                val episodesCount = episodes.size
                // التبويب يتبع الحسم نفسه: عمل إعلانه في الكارت يُظهر التبويب
                // من أول إطار، ولا يظهر تبويب بعد وصول المستند
                val settledActions = (uiState as? DetailsUiState.Success)?.actions
                val hasTrailerTab = settledActions?.hasTrailer == true
                // العدد من الحسم لا من وصول الحلقات: عنوان التبويب لا يتغيّر
                // عرضه بعد أول رسم
                val settledEpisodeCount = settledActions?.episodeCount ?: 0
                val tabs = if (content.isEpisodic) {
                    val list = mutableListOf<String>()

                    if (!effectiveIsSoon) {
                        list.add(if (settledEpisodeCount > 0) "الحلقات ($settledEpisodeCount)" else "الحلقات")
                    }

                    if (hasTrailerTab) {
                        list.add("إعلانات ترويجية")
                    }

                    list.add("التفاصيل")
                    list.add("أعمال مشابهة")
                    list
                }
 else {
                    val list = mutableListOf("المشاهدة")
                    if (hasTrailerTab) {
                        list.add("إعلانات ترويجية")
                    }
                    list.addAll(listOf("التفاصيل", "أعمال مشابهة"))
                    list
                }

                Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                    ScrollableTabRow(
                        selectedTabIndex = tabs.indexOfFirst { it == selectedTab || (it.startsWith("الحلقات") && selectedTab.startsWith("الحلقات")) }
                            .coerceAtLeast(0),
                        containerColor = Color.Transparent,
                        contentColor = accentColor,
                        edgePadding = 20.dp,
                        divider = {},
                        indicator = { tabPositions ->
                            val index =
                                tabs.indexOfFirst { it == selectedTab || (it.startsWith("الحلقات") && selectedTab.startsWith("الحلقات")) }
                                    .coerceAtLeast(0)
                            if (index < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
                                    color = accentColor
                                )
                            }
                        }
                    ) {
                        tabs.forEach { tab ->
                            val isSelected = (tab == selectedTab) || (tab.startsWith("الحلقات") && selectedTab.startsWith("الحلقات"))
                            Tab(
                                selected = isSelected,
                                onClick = { onTabSelect(tab) },
                                text = {
                                    Text(
                                        text = detailsTabText(tab),
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else Color.Gray
                                    )
                                },
                                selectedContentColor = Color.White,
                                unselectedContentColor = Color.Gray
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(0.1f), thickness = 0.5.dp)
                }
            }

            // Tab Content
            val cleanTab = selectedTab.substringBefore(" (")
            val isSuccess = uiState is DetailsUiState.Success

            if (cleanTab == "الحلقات" && effectiveIsSoon) {
                // Empty
            } else {
                when (cleanTab) {
                    "الحلقات", "المشاهدة" -> {
                        // الحلقات من المصدر الموحّد أعلاه، لا من كائن الموسم وحده
                        // القراءة جارية أو العدد غير معلوم: هيكل، لا «لا توجد حلقات»
                        if (!episodesKnown) {
                            items(count = 6, span = { GridItemSpan(3) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                        .height(96.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(0.05f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 135.dp, height = 76.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(0.05f))
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Box(modifier = Modifier.width(100.dp).height(16.dp).background(Color.White.copy(0.05f), RoundedCornerShape(4.dp)))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Box(modifier = Modifier.fillMaxWidth(0.7f).height(12.dp).background(Color.White.copy(0.05f), RoundedCornerShape(4.dp)))
                                    }
                                }
                            }
                        } else if (episodes.isEmpty()) {
                            item(span = { GridItemSpan(3) }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        stringResource(R.string.details_no_episodes),
                                        color = Color.Gray,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(3) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = DetailsSpacing.TabToContentVerticalPadding),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onLayoutToggle(false) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = CupIcons.ViewList,
                                                contentDescription = stringResource(R.string.details_view_list),
                                                tint = if (!isGridView) accentColor else Color.Gray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = { onLayoutToggle(true) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = CupIcons.GridView,
                                                contentDescription = stringResource(R.string.details_view_grid),
                                                tint = if (isGridView) accentColor else Color.Gray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    val sortText = if (episodeSortOrder == "ASC") stringResource(R.string.details_sort_oldest) else stringResource(R.string.details_sort_newest)
                                    val sortIcon = if (episodeSortOrder == "ASC") CupIcons.ArrowDownward else CupIcons.ArrowUpward

                                    Surface(
                                        onClick = onToggleSort,
                                        color = Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = sortIcon,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = sortText,
                                                color = Color.White.copy(alpha = 0.7f),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            if (isGridView) {
                                // Safe Index-Based Key Construction to avoid ANY duplication crash
                                itemsIndexed(
                                    items = sortedEpisodes,
                                    key = { index, episode -> "${episode.safeId}_$index" },
                                    span = { _, _ -> GridItemSpan(1) }
                                ) { _, episode ->
                                    val isTarget = revealEpisodeNumber != null &&
                                        revealSeasonMatches &&
                                        episode.safeEpisodeNumber == revealEpisodeNumber
                                    val revealRequester = remember { BringIntoViewRequester() }
                                    LaunchedEffect(isTarget, sortedEpisodes.size) {
                                        if (isTarget) {
                                            // بعد إطار: الصفّ يجب أن يكون قد رُسم قبل الطلب
                                            delay(200)
                                            revealRequester.bringIntoView()
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .padding(bottom = 14.dp)
                                            .bringIntoViewRequester(revealRequester)
                                    ) {
                                        CompactEpisodeCard(
                                            episode = episode,
                                            fallbackImage = safeBackdropUrl,
                                            isWatched = watchedEpisodeIds.contains(episode.safeId), // --- NEW: تمرير حالة المشاهدة ---
                                            onPlay = {
                                                onPlayClick(episode.safeId, "episode", episode)
                                            }
                                        )
                                    }
                                }
                            } else {
                                // Safe Index-Based Key Construction to avoid ANY duplication crash
                                itemsIndexed(
                                    items = sortedEpisodes,
                                    key = { index, episode -> "${episode.safeId}_$index" },
                                    span = { _, _ -> GridItemSpan(3) }
                                ) { _, episode ->
                                    val isTarget = revealEpisodeNumber != null &&
                                        revealSeasonMatches &&
                                        episode.safeEpisodeNumber == revealEpisodeNumber
                                    val revealRequester = remember { BringIntoViewRequester() }
                                    LaunchedEffect(isTarget, sortedEpisodes.size) {
                                        if (isTarget) {
                                            delay(200)
                                            revealRequester.bringIntoView()
                                        }
                                    }
                                    Box(modifier = Modifier.bringIntoViewRequester(revealRequester)) {
                                    ModernEpisodeCard(
                                        episode = episode,
                                        fallbackImage = safeBackdropUrl,
                                        currentSeasonNumber = selectedSeason?.safeSeasonNumber ?: 0,
                                        isWatched = watchedEpisodeIds.contains(episode.safeId), // --- NEW: تمرير حالة المشاهدة ---
                                        onPlay = {
                                            onPlayClick(episode.safeId, "episode", episode)
                                        },
                                        onReport = {
                                            onReportClick(episode)
                                        },
                                        accentColor = accentColor
                                    )
                                    }
                                }
                            }
                        }
                    }

                    "إعلانات ترويجية" -> {
                        trailersTabContent(
                            // عمل له رابط إعلان ولا قائمة إعلانات: يُعرض رابطه
                            trailers = content.trailers.ifEmpty {
                                val link = content.trailerUrl?.takeIf { it.isNotEmpty() } ?: content.adLink
                                if (link.isNotEmpty()) listOf(Trailer(url = link, title = content.title)) else emptyList()
                            },
                            contentTitle = content.title,
                            fallbackImage = safeBackdropUrl,
                            accentColor = accentColor,
                            onTrailerClick = { onPlayClick(it, "trailer", null) }
                        )
                    }

                    "التفاصيل" -> {
                        item(span = { GridItemSpan(3) }) {
                            Column(
                                Modifier
                                    .padding(top = DetailsSpacing.TabSectionGap, bottom = DetailsSpacing.TabSectionGap)
                                    .fillMaxWidth()
                            ) {
                                val factsSeparator = stringResource(R.string.player_list_separator)

                                if (safeDescriptionText.isNotEmpty()) {
                                    DetailsSectionHeader(stringResource(R.string.details_story))
                                    Spacer(Modifier.height(DetailsSpacing.TabHeaderGap))
                                    Text(
                                        text = safeDescriptionText,
                                        color = Color.Gray,
                                        fontSize = 14.sp,
                                        lineHeight = 22.sp
                                    )
                                }

                                // الحقائق صفاً لكل معلومة، بعمود تسمية ثابت
                                val facts = buildList {
                                    val categories = categoryLabels(content.displayCategories)
                                    if (categories.isNotEmpty()) add(
                                        DetailsFact(stringResource(R.string.details_fact_category), categories.joinToString(factsSeparator))
                                    )
                                    val country = content.country?.trim()
                                    if (!country.isNullOrEmpty()) add(
                                        DetailsFact(stringResource(R.string.details_fact_country), country)
                                    )
                                    val genres = categoryLabels(content.displayGenres)
                                    if (genres.isNotEmpty()) add(
                                        DetailsFact(stringResource(R.string.details_fact_genre), genres.joinToString(factsSeparator))
                                    )
                                    if (showRating) add(
                                        DetailsFact(stringResource(R.string.details_fact_rating), "${content.safeRating}/10")
                                    )
                                    if (!content.ageRating.isNullOrBlank()) add(
                                        DetailsFact(stringResource(R.string.details_fact_age_rating), content.ageRating.orEmpty())
                                    )
                                    val duration = FormatUtils.formatDuration(content.smartDuration)
                                    if (duration.isNotEmpty()) add(
                                        DetailsFact(stringResource(R.string.details_fact_duration), duration)
                                    )
                                }
                                if (facts.isNotEmpty()) {
                                    Spacer(Modifier.height(DetailsSpacing.TabSectionGap))
                                    DetailsSectionHeader("التفاصيل")
                                    Spacer(Modifier.height(DetailsSpacing.TabHeaderGap))
                                    DetailsFactsList(facts)
                                }

                                Spacer(Modifier.height(DetailsSpacing.TabSectionGap))
                                CastSection(
                                    contentId = content.safeId,
                                    resolved = resolvedCast
                                )
                            }
                        }
                    }

                    "أعمال مشابهة" -> {
                        val isSimilarLoading = (uiState as? DetailsUiState.Success)?.isSimilarLoading == true

                        if (isSimilarLoading && similarContent.isEmpty()) {
                            items(12) {
                                Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                    ShimmerMovieCard()
                                }
                            }
                        } else if (similarContent.isEmpty()) {
                            // لا يوجد مشابه فعلاً، أو تعذّرت قراءته: لكلٍّ نصّه
                            item(span = { GridItemSpan(3) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = stringResource(
                                                if (isSimilarFailed) R.string.details_related_failed
                                                else R.string.details_related_empty
                                            ),
                                            color = Color.Gray,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (isSimilarFailed) {
                                            TextButton(onClick = onRetrySimilar) {
                                                Text(stringResource(R.string.common_retry), color = CinematixCyan)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Safe unique keys for Similar items as well
                            itemsIndexed(
                                items = similarContent.take(12),
                                key = { index, item -> "${item.safeId}_$index" }
                            ) { _, similar ->
                                Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                    StandardMediaCard(
                                        content = similar,
                                        showEpisodeBadge = false,
                                        onClick = onContentClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}