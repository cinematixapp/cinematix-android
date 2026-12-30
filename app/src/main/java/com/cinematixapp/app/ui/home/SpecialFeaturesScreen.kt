package com.cinematixapp.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpecialFeaturesScreen(
    onBack: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.special_title),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .glassMorphism(CircleShape, baseAlpha = 0.2f)
                            ) {
                                Icon(
                                    CupIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                },
                containerColor = Color.Transparent,
                bottomBar = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                            .height(60.dp)
                            .glassMorphism(RoundedCornerShape(30.dp), baseAlpha = 0.2f)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(CinematixCyan, CinematixGradientGreen)
                                ).let {
                                    // Use a simpler way if copy is not available on Brush
                                    it
                                }
                            )
                            .clickable { /* Proceed to Subscribe */ },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.special_subscribe),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        PremiumFeatureCard(
                            icon = CupIcons.Block,
                            title = stringResource(R.string.special_no_ads_title),
                            description = stringResource(R.string.special_no_ads_body),
                            glowColor = Color(0xFFFF4B4B)
                        )
                    }
                    item {
                        PremiumFeatureCard(
                            icon = CupIcons.HighQuality,
                            title = stringResource(R.string.special_4k_title),
                            description = stringResource(R.string.special_4k_body),
                            glowColor = CinematixCyan
                        )
                    }
                    item {
                        PremiumFeatureCard(
                            icon = CupIcons.Download,
                            title = stringResource(R.string.special_downloads_title),
                            description = stringResource(R.string.special_downloads_body),
                            glowColor = CinematixGradientGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PremiumFeatureCard(
    icon: ImageVector,
    title: String,
    description: String,
    glowColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassMorphism(RoundedCornerShape(24.dp), baseAlpha = 0.15f)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .glassMorphism(RoundedCornerShape(16.dp), baseAlpha = 0.2f),
                contentAlignment = Alignment.Center
            ) {
                // Glow effect placeholder (Simplified)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(glowColor.copy(alpha = 0.2f), CircleShape)
                )
                Icon(
                    icon,
                    contentDescription = null,
                    tint = glowColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(20.dp))
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
