package com.cinematixapp.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import kotlin.math.min

/**
 * السحب من أعلى للتنزيل، بالحركة التي أرسلها صاحب الحساب في الفيديو.
 *
 * ما يفترق عن مؤشر Material:
 *  - المحتوى لا يتحرك: الصفحة تبقى في مكانها، والمؤشر وحده يظهر فوقها.
 *  - المؤشر قرص صغير داكن بداخله قوس أبيض رفيع يدور، لا سهم ولا دائرة مفرغة.
 *  - يظهر تحت الشريط العلوي مباشرة، ويختفي بعد التنزيل.
 *
 * السحب يُستهلك هنا حين تكون القائمة في أولها فقط، فالسكرول العادي لا يتأثر.
 */
@Composable
fun CinematixPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    atTop: () -> Boolean,
    modifier: Modifier = Modifier,
    /**
     * المسافة من أعلى منطقة المحتوى إلى أسفل الهيدر. المؤشر كان يُثبَّت عند
     * أعلى المحتوى، والهيدر شعاره فوق ذلك الموضع، فكان يبدو خارجاً من تحت
     * الشعار. المرجع: قرص أبيض صغير في وسط المحتوى تحت الهيدر مباشرة.
     */
    topInset: androidx.compose.ui.unit.Dp = 72.dp,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val maxPullPx = with(density) { 96.dp.toPx() }
    val thresholdPx = with(density) { 64.dp.toPx() }

    var pull by remember { mutableFloatStateOf(0f) }

    val connection = remember(isRefreshing) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // إصبع إلى أعلى: السحب يُغلق، والقائمة تتولى الباقي كما هي
                if (available.y < 0f && pull > 0f) {
                    val consumed = pull.coerceAtMost(-available.y)
                    pull -= consumed
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isRefreshing) return Offset.Zero
                // إصبع إلى أسفل والقائمة في أولها: هذا هو السحب
                if (available.y > 0f && atTop()) {
                    pull = min(pull + available.y * 0.5f, maxPullPx)
                    return Offset(0f, available.y)
                }
                if (pull > 0f && !atTop()) pull = 0f
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (!isRefreshing && pull >= thresholdPx) {
                    pull = 0f
                    onRefresh()
                } else {
                    pull = 0f
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    val spin = rememberInfiniteTransition(label = "pullSpinner")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pullSpinnerAngle"
    )

    val pullProgress = (pull / maxPullPx).coerceIn(0f, 1f)
    val visible = isRefreshing || pull > 0f
    val drop = if (isRefreshing) with(density) { 12.dp.toPx() } else pull * 0.9f

    Box(modifier = modifier.nestedScroll(connection)) {
        content()

        // الظهور والخروج: يختفي بتلاشٍ وارتفاع قصير، كما في المرجع، بدل أن
        // يقفز من الشاشة في لحظة واحدة
        val indicatorAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
            label = "pullIndicatorAlpha"
        )
        val exitRise by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (visible) 0.dp else (-8).dp,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
            label = "pullIndicatorRise"
        )
        if (visible || indicatorAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = topInset + exitRise + with(density) { drop.toDp() })
                    .alpha(indicatorAlpha * if (isRefreshing) 1f else (0.35f + pullProgress * 0.65f))
                    // أثناء التنزيل: قرص أبيض وقوس داكن رفيع (المرجع).
                    // أثناء السحب: القرص الداكن المعتمد، فلا يتغيّر ما أقرّه.
                    .size(if (isRefreshing) 44.dp else 36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isRefreshing) Color.White.copy(alpha = 0.96f)
                        else Color(0xFF1B2027).copy(alpha = 0.92f)
                    )
                    .padding(if (isRefreshing) 7.dp else 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().rotate(if (isRefreshing) angle else pullProgress * 270f)) {
                    val stroke = 2.5.dp.toPx()
                    drawArc(
                        color = if (isRefreshing) Color(0xFF12203A) else Color.White,
                        startAngle = -90f,
                        sweepAngle = if (isRefreshing) 100f else 40f + pullProgress * 230f,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
