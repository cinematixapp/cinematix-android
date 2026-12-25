package com.cinematixapp.app.utils

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// -----------------------------------------------------------
// 1. أداة التحويل للزجاج الفاخر (Premium Glassmorphism)
// -----------------------------------------------------------
fun Modifier.glassMorphism(
    shape: Shape,
    baseAlpha: Float = 0.1f
): Modifier = this
    .clip(shape)
    .background(
        // تدرج لوني داخلي ليعطي عمق الزجاج
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = baseAlpha),
                Color.White.copy(alpha = baseAlpha * 0.2f)
            )
        )
    )
    .border(
        width = 0.5.dp,
        // تدرج لوني للإطار ليعطي إحساس انعكاس الإضاءة (Reflection)
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.2f),
                Color.Transparent,
                Color.White.copy(alpha = 0.05f)
            )
        ),
        shape = shape
    )

// -----------------------------------------------------------
// 2. أداة التحويل للزجاج الفائق (Ultra Glassmorphism)
// -----------------------------------------------------------
fun Modifier.ultraGlassMorphism(
    shape: Shape,
    baseAlpha: Float = 0.12f
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = baseAlpha),
                Color.White.copy(alpha = baseAlpha * 0.3f),
                Color.White.copy(alpha = baseAlpha * 0.05f)
            )
        )
    )
    .border(
        width = 0.5.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.25f),
                Color.White.copy(alpha = 0.02f),
                Color.White.copy(alpha = 0.1f)
            )
        ),
        shape = shape
    )

// خلفية متدرجة للصفحة بالكامل لبروز الزجاج
val PremiumBackgroundGradient = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF0B1221), // كحلي عميق
        Color(0xFF16243D), // كحلي أفتح بلمسة سماوي
        Color(0xFF0B1221)
    )
)

val ProgressGreen = Color(0xFF00E676)
val ShahidDividerColor = Color.White.copy(alpha = 0.15f) // فواصل زجاجية ناعمة
