package com.cinematixapp.app.ui.system

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen

@Composable
fun UpdateScreen(
    onUpdateClick: () -> Unit,
    isDownloading: Boolean = false,
    isComplete: Boolean = false,
    progress: Float = 0f,
    sizeInfo: String = "",
    errorMessage: String? = null
) {
    val context = LocalContext.current

    // ألوان مستوحاة من منصات الـ VIP
    val surfaceDark = Color(0xFF121418)
    val backgroundDark = Color(0xFF090A0C)

    // أنيميشن خفيف ولطيف للأيقونة
    val infiniteTransition = rememberInfiniteTransition(label = "icon_bounce")
    val iconOffset by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ), label = "bounce_anim"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {} // لمنع الضغط على الخلفية
            )
            .background(backgroundDark)
    ) {
        // إضاءة علوية خفيفة جداً (تأثير مسرحي)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(450.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            CinematixCyan.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            // الأيقونة المركزية (مربع بحواف دائرية مثل أيقونات التطبيقات الفخمة)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(y = iconOffset.dp)
                    .size(130.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(CinematixCyan, CinematixGradientGreen)
                        ),
                        shape = RoundedCornerShape(32.dp)
                    )
                    // طبقة تظليل داخلية لزيادة الفخامة
                    .padding(3.dp)
                    .background(
                        color = surfaceDark,
                        shape = RoundedCornerShape(30.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.RocketLaunch,
                    contentDescription = "تحديث",
                    modifier = Modifier.size(60.dp),
                    tint = CinematixCyan
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            // النصوص (واضحة، مباشرة، جريئة)
            Text(
                text = "تحديث جديد بانتظارك!",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "استمتع بتجربة مشاهدة لا مثيل لها. قمنا بتحسين الأداء وإضافة مزايا جديدة لنجعل سهرتك السينمائية أفضل.",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                lineHeight = 24.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF6B6B),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // قسم شريط التحميل أو زر الإجراء (أسفل الشاشة)
            if (isDownloading) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "جاري التحميل...",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            color = CinematixCyan,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // شريط تحميل سميك نسبياً وواضح
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CinematixCyan,
                        trackColor = surfaceDark
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = sizeInfo,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 13.sp
                    )
                }
            } else {
                // زر التحديث الضخم (أسلوب شاهد VIP)
                Button(
                    onClick = onUpdateClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinematixCyan,
                        contentColor = Color.Black // نص أسود على زر سماوي لتباين أعلى
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isComplete) Icons.Default.SystemUpdate else Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isComplete) "تثبيت التحديث الآن" else "تحديث التطبيق",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // قسم الدعم הפשוט (بدون حواف أو تعقيد)
            Text(
                text = "هل تواجه مشكلة في التحديث؟",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 14.sp
            )

            TextButton(
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, "https://t.me/Cinematics_notices_bot".toUri())
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "لا يمكن فتح الرابط حالياً", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text(
                    text = "تواصل معنا عبر تيلجرام",
                    color = CinematixCyan,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}