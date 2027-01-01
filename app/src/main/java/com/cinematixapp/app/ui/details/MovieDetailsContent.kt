package com.cinematixapp.app.ui.details

import com.cinematixapp.app.util.categoryLabels
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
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
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.DetailsSpacing
import com.cinematixapp.app.utils.FormatUtils
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.ui.details.components.rememberComingSoonReminder
import com.cinematixapp.app.data.DetailsUiState
import com.cinematixapp.app.data.Trailer
import com.cinematixapp.app.ui.player.TrailerPlayerActivity
import com.cinematixapp.app.ui.components.*
import com.cinematixapp.app.ui.details.components.*
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CupIcons

/**
 * واجهة تفاصيل الفيلم.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MovieDetailsContent(
    content: Content,
    selectedTab: String,
    similarContent: List<Content>,
    uiState: DetailsUiState,
    isSimilarFailed: Boolean = false,
    onRetrySimilar: () -> Unit = {},
    effectiveIsSoon: Boolean = false,
    onTabSelect: (String) -> Unit,
    onBackClick: () -> Unit,
    onContentClick: (String, String) -> Unit,
    onPlayClick: (String, String, com.cinematixapp.app.data.Episode?) -> Unit,
    onContinueWatchingClick: () -> Unit = {},
    onDownloadClick: (String) -> Unit,
    onMoreInfoClick: () -> Unit,
    onMyListClick: () -> Unit,
    onReportClick: () -> Unit,
    onCommentsClick: (() -> Unit)? = {},
    // هل قُرئ مفتاح التعليقات؟ قبل ذلك تبقى خانته محجوزة لا غائبة
    commentsResolved: Boolean = true,
    isAddedToMyList: Boolean = false,
    hasProgress: Boolean = false,
    isDynamicColorsEnabled: Boolean = true
) {
    val context = LocalContext.current
    val onComingSoonTap = rememberComingSoonReminder(content)

    val primaryColor = (uiState as? DetailsUiState.Success)?.primaryColor ?: CinematixCyan
    val accentColorFromState = (uiState as? DetailsUiState.Success)?.accentColor
    val accentColor = if (isDynamicColorsEnabled) (accentColorFromState ?: primaryColor) else CinematixCyan

    val ratingValue = remember(content.safeRating) { content.safeRating.toDoubleOrNull() ?: 0.0 }
    val showRating = ratingValue > 0.0
    // حالة واحدة لحلّ طاقم التبويب: يُقرأ مرة ويُمرَّر إلى CastSection.
    // الشريط لا يقرأها بقصد — انظر تعليق الشريط أدناه
    val resolvedCast = rememberResolvedCast(content)

    // الاتجاه يتبع اللغة: عربي من اليمين وإنجليزي من اليسار. فرض اليمين كان
    // يجعل الإنجليزية تُرسم من اليمين، وهو ما لا يُقرأ
    CompositionLocalProvider(LocalLayoutDirection provides LocalLayoutDirection.current) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hero & Logo + Spacer to push buttons down
            item(span = { GridItemSpan(3) }) {
                Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        // خلفية الصفحة نفسها خلف الغلاف: كان الصندوق فارغاً حتى
                        // يصل الغلاف، فيظهر أسودَ غير مدموج. الآن ما يظهر قبل
                        // الوصول — أو عند فشله — هو لون الصفحة متلاشياً، فلا
                        // مستطيل ولا حدّ، والصورة تتلاشى فوقه (crossfade)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to CinematixBackground,
                                        0.72f to CinematixBackground.copy(alpha = 0.86f),
                                        1.0f to Color.Transparent
                                    )
                                )
                        )

                        val backdropRequest = remember(content.backdrop) {
                            ImageRequest.Builder(context)
                                .data(content.backdrop)
                                .crossfade(true)
                                .diskCacheKey(content.backdrop)
                                .memoryCacheKey(content.backdrop)
                                .precision(Precision.EXACT)
                                .build()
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
                                                0.65f to Color.Black,
                                                1.0f to Color.Transparent
                                            )
                                        ),
                                        blendMode = BlendMode.DstIn
                                    )
                                },
                            contentScale = ContentScale.Crop,
                            alignment = calculateHeroAlignment(
                                content.enableMobileCrop,
                                content.mobileCropPositionX,
                                content.mobileCropPositionY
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

                        if (content.isLogoEnabled && content.logoUrl.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .align(Alignment.BottomCenter)
                                    .offset(y = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(modifier = Modifier.height(16.dp))
                                
                                val logoRequest = remember(content.logoUrl) {
                                    ImageRequest.Builder(context)
                                        .data(content.logoUrl)
                                        .crossfade(true)
                                        .diskCacheKey(content.logoUrl)
                                        .memoryCacheKey(content.logoUrl)
                                        .precision(Precision.EXACT)
                                        .build()
                                }

                                AsyncImage(
                                    model = logoRequest,
                                    contentDescription = content.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 110.dp),
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.High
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
                    var persistedDuration by remember(content.safeId) { mutableStateOf<String?>(null) }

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

            // 2. Main Action Buttons Row (Hero Style)
            item(span = { GridItemSpan(3) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = DetailsSpacing.ButtonsVerticalPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Right (Start): My List (+)
                    CinematixIconButton(
                        icon = if (isAddedToMyList) CupIcons.Check else CupIcons.Add,
                        onClick = onMyListClick,
                        contentDescription = "My List",
                        containerColor = Color.White.copy(alpha = 0.1f),
                        contentColor = if (isAddedToMyList) accentColor else Color.White
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    // بلا سيرفر فعّال لا يُعرض زر مشاهدة يعمل: الزر يقول الحقيقة.
                    // لكن بطاقة الحمولة لا تحمل سيرفرات أصلاً، فأول إطار في كل
                    // صفحة فيلم كان يقول «المصدر غير متاح» وهو لا يعرف بعد.
                    // الغياب لا يُعلن إلا بعد وصول المستند: قبله مجهول لا ناقص
                    val hasPlayableSource = content.servers.any {
                        it.isActive && (it.url.isNotBlank() || it.downloadUrl.isNotBlank())
                    }
                    val documentLoaded = (uiState as? DetailsUiState.Success)?.documentLoaded == true
                    val sourceMissing = documentLoaded && !hasPlayableSource
                    val buttonText = when {
                        effectiveIsSoon -> stringResource(R.string.details_action_soon)
                        sourceMissing -> stringResource(R.string.details_source_not_ready)
                        hasProgress -> stringResource(R.string.details_action_continue)
                        else -> stringResource(R.string.details_action_watch_now)
                    }

                    // Center: Watch Now
                    CinematixDetailsActionButton(
                        text = buttonText,
                        isSoon = effectiveIsSoon,
                        enabled = !sourceMissing,
                        onClick = {
                            if (effectiveIsSoon) {
                                onComingSoonTap()
                            } else if (sourceMissing) {
                                // لا شيء يُفتح: الزر لا يفتح مشغّلاً بلا مصدر
                            } else {
                                if (hasProgress) {
                                    onContinueWatchingClick()
                                } else {
                                    onPlayClick(content.safeId, content.type, null)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    // Left (End): More (...)
                    CinematixIconButton(
                        icon = CupIcons.MoreHoriz,
                        onClick = onMoreInfoClick,
                        contentDescription = "More"
                    )
                }
            }

            // 3. Movie Metadata Section (RTL & textAlign = TextAlign.Start)
            item(span = { GridItemSpan(3) }) {
                Column(
                    modifier = Modifier,
                    horizontalAlignment = Alignment.Start
                ) {
                    // Language Badge (Blue as requested)
                    // (تم نقل هذا القسم إلى سطر المعلومات بالأعلى لإعطاء مظهر Premium)
                    
                    val movieQualitative = categoryLabels((content.displayCategories + content.displayGenres).distinct().take(3))
                    val metadataText = buildString {
                        if (content.safeReleaseYear > 0) append("${content.safeReleaseYear} • ")
                        
                        // Extra metadata for concerts
                        if (content.isConcert) {
                            if (!content.duration.isNullOrEmpty()) append("${content.duration} • ")
                            if (!content.ageRating.isNullOrEmpty()) append("${content.ageRating} • ")
                        }

                        if (movieQualitative.isNotEmpty()) {
                            append(movieQualitative.joinToString(" | "))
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
                        text = content.description,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Start,
                        lineHeight = 22.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // الشريط العلوي: طاقم المستند دائماً، أي ما كتبه هو في اللوحة.
                    // لا TMDB هنا ولا استبدال — قائمته المختصرة تبقى كما هي،
                    // ويُرسم مرة واحدة من بيانات الصفحة نفسها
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
                val effectiveAdLink = content.trailerUrl?.takeIf { it.isNotEmpty() }
                    ?: content.adLink.takeIf { it.isNotEmpty() }
                if (!effectiveAdLink.isNullOrEmpty()) {
                    // الملصق مسبقاً: أول إطار للمشغّل يجب أن يكون الصورة
                    LaunchedEffect(effectiveAdLink) {
                        TrailerPlayerActivity.prefetch(context, effectiveAdLink, content.poster)
                    }
                }

                // الصفّ يُبنى من قرار محسوم مرة واحدة عند فتح الصفحة
                // (DetailsActions)، لا من نسخة العمل الحالية: النسخة تتبدّل
                // عند وصول المستند، وقراءة الرايتين منها كانت تعني أن زرّاً
                // يُرسم ثم يختفي أو يغيب ثم يظهر. والصفّ لا يُرسم أصلاً قبل أن
                // يُعرف جوابه: مكانه خانات فارغة، فلا زرّ على تخمين ولا حركة
                val actions = (uiState as? DetailsUiState.Success)?.actions
                val rowReady = actions != null && commentsResolved
                val downloadState = if (actions?.hasDownload == true && !actions.isUpcoming) {
                    ActionSlotState.Present
                } else {
                    ActionSlotState.Absent
                }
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
                        repeat(4) { ActionCellPlaceholder() }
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
                    ActionCell(downloadState) { enabled ->
                        MovieActionIcon(
                            icon = CupIcons.FileDownload,
                            label = stringResource(R.string.details_action_download),
                            enabled = enabled,
                            onClick = { onDownloadClick("") }
                        )
                    }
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
                        val shareChooserTitle = stringResource(R.string.details_share_movie)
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
                    ActionCell(ActionSlotState.Present) { _ ->
                        MovieActionIcon(
                            icon = CupIcons.PriorityHigh,
                            label = stringResource(R.string.details_action_report),
                            onClick = onReportClick
                        )
                    }
                }
            }

            // 5. Movie Tabs
            item(span = { GridItemSpan(3) }) {
                // التبويب يتبع الحسم نفسه لا المستند: عمل إعلانه في الكارت
                // يُظهر التبويب من أول إطار، ولا يظهر تبويب بعد وصول المستند
                val hasTrailerTab = (uiState as? DetailsUiState.Success)?.actions?.hasTrailer == true
                val tabs = mutableListOf("ذات صلة")
                if (hasTrailerTab) {
                    tabs.add("إعلانات ترويجية")
                }
                tabs.add("المزيد من المعلومات")
                
                val currentTab = when (selectedTab) {
                    "إعلانات ترويجية" -> if (hasTrailerTab) "إعلانات ترويجية" else "ذات صلة"
                    "المزيد من المعلومات", "التفاصيل" -> "المزيد من المعلومات"
                    else -> "ذات صلة"
                }

                Column(modifier = Modifier.ignoreHorizontalParentPadding(20.dp)) {
                    ScrollableTabRow(
                        selectedTabIndex = tabs.indexOf(currentTab).coerceAtLeast(0),
                        containerColor = Color.Transparent,
                        contentColor = accentColor,
                        edgePadding = 20.dp,
                        divider = {},
                        indicator = { tabPositions ->
                            val index = tabs.indexOf(currentTab).coerceAtLeast(0)
                            if (index < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[index]),
                                    color = accentColor
                                )
                            }
                        }
                    ) {
                        tabs.forEach { tab ->
                            Tab(
                                selected = currentTab == tab,
                                onClick = { onTabSelect(tab) },
                                text = {
                                    Text(
                                        text = detailsTabText(tab),
                                        fontSize = 14.sp,
                                        fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal,
                                        color = if (currentTab == tab) Color.White else Color.Gray
                                    )
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(0.1f), thickness = 0.5.dp)
                }
            }

            // Tab Content
            val currentTab = when (selectedTab) {
                "إعلانات ترويجية" -> if (content.trailers.isNotEmpty()) "إعلانات ترويجية" else "ذات صلة"
                "المزيد من المعلومات", "التفاصيل" -> "المزيد من المعلومات"
                else -> "ذات صلة"
            }

            when (currentTab) {
                "ذات صلة" -> {
                    val isSimilarLoading = (uiState as? DetailsUiState.Success)?.isSimilarLoading == true

                    if (isSimilarLoading && similarContent.isEmpty()) {
                        items(12) {
                            Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                ShimmerMovieCard()
                            }
                        }
                    } else if (similarContent.isEmpty()) {
                        // الفراغ له معنيان مختلفان: لا يوجد مشابه فعلاً، أو
                        // تعذّرت قراءته. الأول نصّ، والثاني نصّ وزر إعادة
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
                        items(
                            items = similarContent.take(12),
                            key = { it.safeId }
                        ) { similar ->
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
                "إعلانات ترويجية" -> {
                    trailersTabContent(
                        // عمل له رابط إعلان ولا قائمة إعلانات: يُعرض رابطه
                        // بدل تبويب فارغ
                        trailers = content.trailers.ifEmpty {
                            val link = content.trailerUrl?.takeIf { it.isNotEmpty() } ?: content.adLink
                            if (link.isNotEmpty()) listOf(Trailer(url = link, title = content.title)) else emptyList()
                        },
                        contentTitle = content.title,
                        fallbackImage = content.backdrop,
                        accentColor = accentColor,
                        onTrailerClick = { onPlayClick(it, "trailer", null) }
                    )
                }
                else -> {
                    item(span = { GridItemSpan(3) }) {
                        Column(
                            Modifier
                                .padding(top = DetailsSpacing.TabSectionGap, bottom = DetailsSpacing.TabSectionGap)
                                .fillMaxWidth()
                        ) {
                            val factsSeparator = stringResource(R.string.player_list_separator)

                            DetailsSectionHeader(stringResource(R.string.details_story))
                            Spacer(Modifier.height(DetailsSpacing.TabHeaderGap))
                            Text(
                                text = content.description,
                                color = Color.Gray,
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            )

                            // الحقائق صفاً لكل معلومة، بعمود تسمية ثابت
                            val facts = buildList {
                                if (content.safeReleaseYear > 0) add(
                                    DetailsFact(stringResource(R.string.details_fact_year), content.safeReleaseYear.toString())
                                )
                                if (showRating) add(
                                    DetailsFact(stringResource(R.string.details_fact_rating), "${content.safeRating}/10")
                                )
                                val duration = FormatUtils.formatDuration(content.smartDuration)
                                if (duration.isNotEmpty()) add(
                                    DetailsFact(stringResource(R.string.details_fact_duration), duration)
                                )
                                if (!content.ageRating.isNullOrBlank()) add(
                                    DetailsFact(stringResource(R.string.details_fact_age_rating), content.ageRating.orEmpty())
                                )
                                val country = content.country?.trim()
                                if (!country.isNullOrEmpty()) add(
                                    DetailsFact(stringResource(R.string.details_fact_country), country)
                                )
                                val genres = categoryLabels(content.displayGenres)
                                if (genres.isNotEmpty()) add(
                                    DetailsFact(stringResource(R.string.details_fact_genre), genres.joinToString(factsSeparator))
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
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, backgroundColor = 0xFF141B29)
@Composable
fun MovieDetailsHeroPreview() {
    val dummyContent = Content(
        id = "1",
        title = "فيلم تجريبي",
        backdrop = "https://images.unsplash.com/photo-1536440136628-849c177e76a1?w=2100&h=900&fit=crop", // Ultra-wide (21:9)
        type = "movie",
        isLogoEnabled = false
    )
    MovieDetailsContent(
        content = dummyContent,
        selectedTab = "ذات صلة",
        similarContent = emptyList(),
        uiState = DetailsUiState.Success(dummyContent, emptyList()),
        onTabSelect = {},
        onBackClick = {},
        onContentClick = { _, _ -> },
        onPlayClick = { _, _, _ -> },
        onDownloadClick = {},
        onMoreInfoClick = {},
        onMyListClick = {},
        onReportClick = {}
    )
}
