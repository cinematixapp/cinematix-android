package com.cinematixapp.app.ui.details.components

import com.cinematixapp.app.util.categoryLabels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.Season
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.util.num

/**
 * نافذة سفلية عائمة بتصميم مضغوط ومطابق 100% لتطبيق شاهد (MBC Shahid)
 * مع اللون المطلوب #1A222C ومحاذية للأسفل بمسافة 28.dp لإظهار أسماء شريط التنقل فقط،
 * وتدعم السحب اليدوي لأسفل والضغط خارج النافذة للإغلاق.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreInfoBottomSheet(
    content: Content,
    selectedSeason: Season? = null,
    onDismiss: () -> Unit,
    onDetailsClick: () -> Unit,
    onTrailerClick: (String) -> Unit,
    onMyListClick: () -> Unit,
    primaryColor: Color? = null,
    secondaryColor: Color? = null,
    darkColor: Color? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // العضوية تُقرأ من نفس الـFlow الذي تُرسم منه «قائمتي» نفسها، لا من قيمة
    // مرّرت لحظة الفتح. القيمة المررَّرة كانت لقطة: الضغط داخل الورقة يغيّر
    // القائمة، والورقة تظل تعرض ما وصلها عند الفتح — فلا يتغيّر شيء حتى
    // تُغلق وتُفتح. وهذا يسري على كل ورقة من هذا النوع، لا على تفاصيل وحدها
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val prefs = remember(appContext) { com.cinematixapp.app.PreferencesManager.getInstance(appContext) }
    // القيمة الحالية تُقرأ فوراً، لا من قائمة فارغة: البدء بفارغ يُظهر «ليست
    // في قائمتي» لإطار واحد على عمل محفوظ، فيُقرأ وميضاً ثم يتبدّل
    val myList by prefs.myListFlow.collectAsStateWithLifecycle(
        initialValue = remember(prefs) { prefs.getMyList() }
    )
    val isInMyList = remember(myList, content.safeId) {
        myList.any { it.safeId == content.safeId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent, // جعل الخلفية شفافة للحصول على شكل الكارت العائم
        dragHandle = null, // إخفاء المؤشر الافتراضي واستبداله بمؤشر مخصص داخل الكارت
        scrimColor = Color.Black.copy(alpha = 0.55f) // تعتيم الخلفية
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
            val cardBackground = if (primaryColor != null && secondaryColor != null && darkColor != null) {
                Brush.verticalGradient(
                    colors = listOf(
                        primaryColor,
                        secondaryColor,
                        darkColor
                    )
                )
            } else {
                Brush.linearGradient(listOf(Color(0xFF1A222C), Color(0xFF1A222C)))
            }

            val solidContainerColor = if (primaryColor != null && darkColor != null) darkColor else Color(0xFF1A222C)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    // تم الضبط على 28.dp لكشف الأسماء فقط في بار التنقل السفلي وتغطية الأيقونات
                    .padding(start = 12.dp, end = 12.dp, bottom = 28.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = solidContainerColor
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBackground)
                        .padding(bottom = 16.dp)
                ) {
                    // مؤشر السحب اليدوي (Drag Handle)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        // 1. البوستر (تعميم اللوجيك لاستخدام الموسم المختار)
                        val displayBackdrop = remember(content, selectedSeason) {
                            if (selectedSeason != null && selectedSeason.backdrop.isNotBlank()) {
                                selectedSeason.backdrop
                            } else if (content.horizontalPoster?.isNotBlank() == true) {
                                content.horizontalPoster
                            } else {
                                content.backdrop
                            }
                        }

                        val displayLogo = remember(content, selectedSeason) {
                            if (selectedSeason != null && selectedSeason.logoUrl.isNotBlank()) {
                                selectedSeason.logoUrl
                            } else {
                                content.logoUrl
                            }
                        }

                        val displayDescription = remember(content, selectedSeason) {
                            if (selectedSeason != null && selectedSeason.description.isNotBlank()) {
                                selectedSeason.description
                            } else {
                                content.description
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = displayBackdrop,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                                            startY = 50f
                                        )
                                    )
                            )

                            if (content.isLogoEnabled && displayLogo.isNotBlank()) {
                                AsyncImage(
                                    model = displayLogo,
                                    contentDescription = content.title,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 8.dp)
                                        .height(48.dp)
                                        .fillMaxWidth(0.6f),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 2. البيانات: السنة • الموسم • التصنيف
                        val displayYear = remember(content, selectedSeason) {
                            if (selectedSeason != null && selectedSeason.safeReleaseYear > 0) {
                                selectedSeason.safeReleaseYear.toString()
                            } else if (content.safeReleaseYear > 0) {
                                content.safeReleaseYear.toString()
                            } else {
                                ""
                            }
                        }

                        val seasonText = if (content.type == "series" || content.type == "program") {
                            if (selectedSeason != null) {
                                stringResource(R.string.details_season, num(selectedSeason.safeSeasonNumber))
                            } else {
                                val count = content.seasons.size
                                if (count > 0) stringResource(R.string.details_season, num(count)) else null
                            }
                        } else null

                        val ratingText = content.safeRating.takeIf { 
                            it.isNotBlank() && (it.toDoubleOrNull() ?: 0.0) > 0.0 
                        }
                        val durationText = content.duration.takeIf { content.type == "movie" && !it.isNullOrBlank() }
                        val topGenres = categoryLabels((content.displayGenres + content.displayCategories).distinct().take(2))

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Center,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            var first = true
                            val metadataColor = Color.White.copy(alpha = 0.6f)
                            val metadataStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = CairoFontFamily,
                                color = metadataColor
                            )

                            @Composable
                            fun AddSeparator() {
                                if (!first) {
                                    Text("•", style = metadataStyle, modifier = Modifier.padding(horizontal = 2.dp))
                                }
                                first = false
                            }

                            if (displayYear.isNotEmpty()) {
                                AddSeparator()
                                Text(displayYear, style = metadataStyle)
                            }

                            if (ratingText != null) {
                                AddSeparator()
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(ratingText, style = metadataStyle)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_tmdb),
                                        contentDescription = "TMDB",
                                        modifier = Modifier.height(10.dp),
                                        tint = Color.Unspecified
                                    )
                                }
                            }

                            if (durationText != null) {
                                AddSeparator()
                                Text(durationText, style = metadataStyle)
                            }

                            if (seasonText != null) {
                                AddSeparator()
                                Text(seasonText, style = metadataStyle)
                            }

                            if (topGenres.isNotEmpty()) {
                                AddSeparator()
                                Text(topGenres.joinToString(" • "), style = metadataStyle)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // 3. الوصف
                        Text(
                            text = displayDescription,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // 4. الأزرار
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val trailerUrl = if (content.type == "series" || content.type == "program") {
                                selectedSeason?.trailerUrl ?: content.trailerUrl
                            } else {
                                content.trailerUrl
                            }

                            if (!trailerUrl.isNullOrEmpty()) {
                                ProfessionalActionRow(
                                    icon = CupIcons.PlayArrow,
                                    label = stringResource(R.string.prof_watch_trailer),
                                    onClick = { onTrailerClick(trailerUrl) }
                                )
                            }

                            ProfessionalActionRow(
                                icon = if (isInMyList) CupIcons.Check else CupIcons.Add,
                                label = stringResource(R.string.prof_my_list),
                                color = if (isInMyList) CinematixCyan else Color.White,
                                onClick = onMyListClick
                            )

                            ProfessionalActionRow(
                                icon = CupIcons.Info,
                                label = stringResource(R.string.prof_more_info),
                                onClick = onDetailsClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfessionalActionRow(
    icon: ImageVector,
    label: String,
    color: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117)
@Composable
fun MoreInfoBottomSheetPreview() {
    val sampleContent = Content(
        title = "مازلت في الـ 17",
        description = "بين الفقدان والغيبوبة ودور الأيتام، عاش آراس طفولة ممزقة. ومع بلوغه سن السابعة عشر، وما من شيء يخسره، تصله رسالة غامضة تكشف خيطاً يقوده نحو رحلة مصيرية للعثور على شقيقه المفقود منذ سنوات.",
        backdrop = "https://via.placeholder.com/600x400",
        type = "series",
        releaseYear = 2026,
        categories = listOf("دراما"),
        seasons = listOf(Season(id = "1", seasonNumber = 1))
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .padding(start = 12.dp, end = 12.dp, bottom = 28.dp), // نفس مسافة الـ 28.dp للمعاينة
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A222C)),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(32.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                    }

                    Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(165.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.DarkGray)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "2026 • 8.5 • 2h 15m • دراما • تشويق",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = sampleContent.description,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProfessionalActionRow(CupIcons.PlayArrow, "شاهد الإعلان", onClick = {})
                            ProfessionalActionRow(CupIcons.Add, "قائمتي", onClick = {})
                            ProfessionalActionRow(CupIcons.Info, "مزيد من المعلومات", onClick = {})
                        }
                    }
                }
            }
        }
    }
}