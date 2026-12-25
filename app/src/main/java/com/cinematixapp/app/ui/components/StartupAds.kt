package com.cinematixapp.app.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.cinematixapp.app.data.StartupAd
import com.cinematixapp.app.ui.home.HomeViewModel
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import kotlinx.coroutines.launch

/**
 * ملف موحد لإدارة وعرض إعلانات الانطلاق (Startup Ads).
 * تم التعديل ليطابق التصميم السينمائي بدون نصوص مكررة لاسم العمل وبدون زر "لاحقاً".
 */
@Composable
fun StartupAdsManager(
    viewModel: HomeViewModel,
    onDetailsClick: (String, String) -> Unit
) {
    val currentStartupAd by viewModel.currentStartupAd.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.checkAndQueueStartupAds()
    }

    currentStartupAd?.let { ad ->
        StartupAdModal(
            ad = ad,
            onDismiss = { viewModel.dismissStartupAd(ad) },
            onActionClick = {
                viewModel.dismissStartupAd(ad)
                handleAdNavigation(ad, context, onDetailsClick)
            }
        )
    }
}

/**
 * تصميم واجهة الإعلان (Modal) - مطابق للصورة المرفقة تماماً
 */
@Composable
private fun StartupAdModal(
    ad: StartupAd,
    onDismiss: () -> Unit,
    onActionClick: () -> Unit
) {
    // أنيميشن الدخول السينمائي للكارت (Scale + Fade)
    val scaleAnim = remember { Animatable(0.9f) }
    val alphaAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(durationMillis = 350))
        }
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.85f)) // خلفية مظلمة جداً لتركيز الانتباه
                .clickable(enabled = false) {}
        ) {
            // تأثير الضبابية للخلفية (Blur Effect)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(20.dp)
                    .background(Color.Transparent)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // حاوية الإعلان الأساسية
                Card(
                    modifier = Modifier
                        .scale(scaleAnim.value)
                        .alpha(alphaAnim.value)
                        .fillMaxWidth(0.95f)
                        .wrapContentHeight()
                        .shadow(
                            elevation = 32.dp,
                            shape = RoundedCornerShape(28.dp),
                            spotColor = CinematixCyan.copy(alpha = 0.45f)
                        ),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = CinematixBackground),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // الجزء العلوي: الصورة والبادج وزر الإغلاق
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                        ) {
                            val imageUrl = ad.imageUrlMobile.ifBlank { ad.imageUrlPc }

                            AsyncImage(
                                model = imageUrl,
                                contentDescription = ad.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )

                            // تدرج ظل سفلي مكثف يندمج مع خلفية الكارت
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Transparent,
                                            0.50f to Color.Transparent,
                                            0.85f to CinematixBackground.copy(alpha = 0.9f),
                                            1.0f to CinematixBackground
                                        )
                                    )
                            )

                            // زر الإغلاق (أعلى اليسار)
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(16.dp)
                                    .size(36.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "إغلاق",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // بادج "حصري" (أعلى اليمين)
                            if (ad.isExclusive) {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp),
                                    color = CinematixCyan,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "حصري",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // الجزء السفلي: النصوص والأزرار
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // شعار العمل (بدلاً من العنوان النصي)
                            if (ad.logoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ad.logoUrl,
                                    contentDescription = ad.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(100.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }

                            // العنوان الفرعي (حصرياً على سينماتيكس)
                            if (ad.subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = ad.subtitle,
                                    color = CinematixCyan,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // الوصف
                            if (ad.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = ad.description,
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // التصنيف / الچنرات
                            if (ad.genres.isNotBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = ad.genres,
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            // زر "شاهد الآن"
                            if (ad.linkType != "none") {
                                Button(
                                    onClick = onActionClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .shadow(
                                            elevation = 16.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            spotColor = CinematixCyan
                                        ),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CinematixCyan
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "شاهد الآن",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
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
}

/**
 * معالج التنقل عند الضغط على الإعلان
 */
private fun handleAdNavigation(
    ad: StartupAd,
    context: android.content.Context,
    onDetailsClick: (String, String) -> Unit
) {
    when (ad.linkType) {
        "content" -> {
            ad.targetContentId?.let { contentId ->
                onDetailsClick(contentId, "all")
            }
        }
        "external" -> {
            ad.externalUrl?.let { url ->
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                } catch (_: Exception) {
                    Toast.makeText(context, "لا يمكن فتح الرابط حالياً", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}