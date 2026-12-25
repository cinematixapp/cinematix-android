package com.cinematixapp.app.ui.system

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.*
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MaintenanceScreen(
    title: String = "تحديثات لتقديم الأفضل",
    message: String = "عذراً للمقاطعة. نقوم حالياً بإجراء بعض التحسينات التقنية على خوادم سينماتيكس لضمان تجربة مشاهدة استثنائية وأكثر استقراراً. سنعود إليكم خلال وقت قصير جداً، نشكركم على تفهمكم.",
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var startAnimation by remember { mutableStateOf(false) }

    // تشغيل أنيميشن الدخول فور فتح الشاشة
    LaunchedEffect(Unit) {
        startAnimation = true
    }

    // تدرج لوني فخم كخلفية مشابه لستايل شاهد
    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F172A), // لون أزرق ليلي عميق
            CinematixBackground,
            Color(0xFF020617)  // لون مقارب للأسود
        )
    )

    // إعدادات Lottie Animation مع دعم حالة الفشل
    val lottieCompositionResult = rememberLottieComposition(
        spec = LottieCompositionSpec.Url("https://lottie.host/80408544-7808-4171-8930-975514f08f86/FJa561SVSA.json")
    )
    val progress by animateLottieCompositionAsState(
        composition = lottieCompositionResult.value,
        iterations = LottieConstants.IterateForever,
        isPlaying = lottieCompositionResult.isSuccess
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
    ) {
        // تأثير توهج احترافي وآمن (بدون استخدام blur لمنع الكراش)
        Box(
            modifier = Modifier
                .size(350.dp)
                .align(Alignment.TopEnd)
                .offset(x = 100.dp, y = (-100).dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            CinematixCyan.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(300.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-80).dp, y = 80.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        // حاوية متحركة لدخول العناصر بشكل فخم
        AnimatedVisibility(
            visible = startAnimation,
            enter = fadeIn(tween(800)) + slideInVertically(
                initialOffsetY = { 50 },
                animationSpec = tween(800, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(60.dp))

                // العنوان (Title) بخط عريض وواضح
                Text(
                    text = title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(18.dp))

                // نص الرسالة الاحترافي (Message)
                Text(
                    text = message,
                    fontSize = 15.sp,
                    color = Color.White.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                // منطقة عرض الرسوم المتحركة في المنتصف
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (lottieCompositionResult.isFailure) {
                        // أيقونة بديلة فخمة في حال فشل تحميل Lottie لعدم وجود إنترنت
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Maintenance Icon",
                            modifier = Modifier.size(100.dp),
                            tint = CinematixCyan.copy(alpha = 0.6f)
                        )
                    } else {
                        LottieAnimation(
                            composition = lottieCompositionResult.value,
                            progress = { progress },
                            modifier = Modifier.size(320.dp)
                        )
                    }
                }

                // منطقة الأزرار السفلية
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    // زر تحديث الحالة (مع أنيميشن التحميل)
                    Button(
                        onClick = {
                            if (!isRefreshing) {
                                scope.launch {
                                    isRefreshing = true
                                    try {
                                        onRefresh()
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                    delay(1500) // محاكاة وقت الاتصال بالسيرفر
                                    isRefreshing = false
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(60.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.1f)
                                    )
                                ),
                                shape = RoundedCornerShape(20.dp)
                            ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.08f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isRefreshing,
                                transitionSpec = {
                                    (fadeIn(tween(300)) + scaleIn(tween(300))).togetherWith(
                                        fadeOut(tween(300)) + scaleOut(tween(300))
                                    )
                                }, label = "RefreshTransition"
                            ) { refreshing ->
                                if (refreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = CinematixCyan,
                                        strokeWidth = 3.dp
                                    )
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            "تحديث الحالة",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // زر العودة للخلف (شفاف وبسيط)
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            "",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}