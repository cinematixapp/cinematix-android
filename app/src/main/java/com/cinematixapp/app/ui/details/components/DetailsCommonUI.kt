package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.cinematixapp.app.ui.components.singleClickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Modifier to ignore horizontal parent padding by expanding the layout width.
 */
fun Modifier.ignoreHorizontalParentPadding(padding: Dp): Modifier = this.layout { measurable, constraints ->
    val paddingPx = padding.roundToPx()
    val placeable = measurable.measure(constraints.copy(
        maxWidth = constraints.maxWidth + 2 * paddingPx
    ))
    layout(placeable.width - 2 * paddingPx, placeable.height) {
        placeable.place(-paddingPx, 0)
    }
}

/**
 * Calculates the alignment based on the content's focal point (mobile crop settings).
 */
fun calculateHeroAlignment(
    enableMobileCrop: Boolean,
    posX: Double?,
    posY: Double?
): Alignment {
    return if (enableMobileCrop) {
        val x = (posX ?: 50.0).toFloat()
        val y = (posY ?: 50.0).toFloat()
        val biasX = (x / 50f) - 1.0f
        val biasY = (y / 50f) - 1.0f
        androidx.compose.ui.BiasAlignment(biasX, biasY)
    } else {
        Alignment.TopCenter
    }
}

/**
 * أيقونة عمل بسيطة (مثل إضافة للقائمة أو مشاركة) تستخدم في صفحة التفاصيل.
 */
@Composable
fun MovieActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    iconColor: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.wrapContentWidth()
    ) {
        Box(
            modifier = Modifier
                .size(38.dp) // تصغير الدائرة لتطابق حجم شاهد تماماً
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.05f)) // زجاجي خفيف جداً وأنيق
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.1f), // إطار هادئ غير مزعج للعين
                    shape = CircleShape
                )
                .singleClickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(18.dp) // تصغير الأيقونة لتصبح أرق
            )
        }
        Spacer(Modifier.height(4.dp)) // تقريب الكلمة من الأيقونة
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.7f), // لون أهدى للنص
            fontSize = 11.sp, // خط أصغر وملموم
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * صف لعرض معلومة محددة (مثل المخرج أو الممثلين) في قسم المعلومات.
 */
@Composable
fun DetailRow(label: String, value: String) {
    if (value.isEmpty()) return
    Row(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            color = Color.White.copy(0.6f),
            fontSize = 14.sp,
            modifier = Modifier.width(100.dp)
        )
        Text(text = value, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
    }
}