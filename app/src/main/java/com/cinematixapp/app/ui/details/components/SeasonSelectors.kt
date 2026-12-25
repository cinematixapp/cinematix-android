package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.data.Season
import com.cinematixapp.app.ui.theme.CinematixCyan

/**
 * مكون عرض القائمة المنسدلة لاختيار المواسم.
 */
@Composable
fun SeasonDropdown(
    seasons: List<Season>,
    selectedSeason: Season?,
    onSeasonSelect: (Season) -> Unit,
    onSeasonClick: () -> Unit = {}
) {
    val isSingleSeason = seasons.size <= 1

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .then(if (isSingleSeason) Modifier else Modifier.clickable { onSeasonClick() })
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "الموسم ${selectedSeason?.safeSeasonNumber ?: 1}",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            if (!isSingleSeason) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * واجهة كاملة تظهر فوق المحتوى لاختيار الموسم بشكل تفاعلي.
 */
@Composable
fun FullSeasonSelectionOverlay(
    seasons: List<Season>,
    selectedSeason: Season,
    onSeasonSelect: (Season) -> Unit,
    onDismiss: () -> Unit,
    primaryColor: Color? = null,
    secondaryColor: Color? = null,
    darkColor: Color? = null
) {
    val listState = rememberLazyListState()
    val sortedSeasons = remember(seasons) { seasons.sortedBy { it.safeSeasonNumber } }

    LaunchedEffect(Unit) {
        val index = sortedSeasons.indexOfFirst { it.safeSeasonNumber == selectedSeason.safeSeasonNumber }
        if (index >= 0) {
            listState.scrollToItem(index)
        }
    }

    val overlayBackground = if (primaryColor != null && secondaryColor != null && darkColor != null) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.5f),
                secondaryColor.copy(alpha = 0.85f),
                darkColor
            )
        )
    } else {
        Brush.linearGradient(listOf(Color(0xFF0D1321).copy(alpha = 0.88f), Color(0xFF0D1321).copy(alpha = 0.88f)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(overlayBackground)
            .background(darkColor?.copy(alpha = 0.6f) ?: Color.Black.copy(alpha = 0.5f)) // Extra dimming
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(top = 100.dp, bottom = 140.dp)
            ) {
                items(sortedSeasons) { season ->
                    val isSelected = season.safeSeasonNumber == selectedSeason.safeSeasonNumber
                    val textColor = if (isSelected) CinematixCyan else Color.White

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSeasonSelect(season)
                            }
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (season.title.isNotEmpty() && season.title != "الموسم ${season.safeSeasonNumber}") {
                            Text(
                                text = season.title,
                                color = textColor,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "موسم ${season.safeSeasonNumber}",
                                color = textColor.copy(alpha = 0.7f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "موسم ${season.safeSeasonNumber}",
                                color = textColor,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (season != sortedSeasons.last()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 40.dp),
                            thickness = 1.dp,
                            color = Color.White.copy(alpha = 0.2f)
                        )
                    }
                }
            }
        }

        // Close Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = Color.Black,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview
@Composable
fun FullSeasonSelectionOverlayPreview() {
    val dummySeasons = listOf(
        Season(seasonNumber = 1, title = ""),
        Season(seasonNumber = 2, title = "المداح"),
        Season(seasonNumber = 3, title = "أسطورة العودة")
    )
    FullSeasonSelectionOverlay(
        seasons = dummySeasons,
        selectedSeason = dummySeasons[0],
        onSeasonSelect = {},
        onDismiss = {}
    )
}
