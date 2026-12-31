package com.cinematixapp.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * شريط تقدّم واحد لكل الشاشات: يبدأ فارغاً، ويمتلئ من جهة واحدة، ولا نقطة
 * في نهايته.
 *
 * كان في التطبيق شكلان: شاشة تحديث التطبيق ترسم الشريط بالقيمة، وبطاقة
 * التنزيل تستخدم الشكل الأحدث من Material الذي يرسم علامة عند نهاية المسار —
 * وهي النقطة الزرقاء التي رآها في التنزيلات. هنا الشريط نفسه فقط: مسار باهت،
 * ثم تعبئة بلون التطبيق من الحافة الأولى.
 */
@Composable
fun CinematixProgressLine(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    color: Color = Color(0xFF00A7F8),
    trackColor: Color = Color.White.copy(alpha = 0.12f)
) {
    val fraction = progress.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius, size = size)
        val filled = size.width * fraction
        if (filled > 0f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, 0f),
                size = Size(filled, size.height),
                cornerRadius = radius
            )
        }
    }
}
