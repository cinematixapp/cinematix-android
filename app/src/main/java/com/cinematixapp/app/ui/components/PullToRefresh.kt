package com.cinematixapp.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * السحب من أعلى للتنزيل، بحالة صريحة لا بعوضات خام.
 *
 * كان المؤشر يُرسم من [pull] وحده: يظهر عند أقل حركة، ويبقى نصف مرسوم حين
 * ينتهي السحب بلا أن يبدأ شيء. الآن له خمس حالات، ولكل حالة ما ترسمه:
 *
 *  - [PullPhase.Idle] لا شيء.
 *  - [PullPhase.Dragging] القرص يتبع الإصبع، والقوس يمتد مع المسافة. لا يظهر
 *    قبل [SHOW_AFTER_DP] حتى لا تومض الحركة العابرة مؤشراً.
 *  - [PullPhase.Armed] تجاوز السحب [thresholdPx]: القوس يكتمل لوناً وشكلاً،
 *    والإفلات هنا يبدأ التحديث.
 *  - [PullPhase.Refreshing] دوران يقوده مؤقّت لا الإصبع، ولا يُعاد الدخول إليه
 *    ولا يُسلَّح مرة ثانية وهو جارٍ. يخرج منه عند اكتمال التحديث أو فشله أو
 *    سقف [REFRESH_CEILING_MS]، فلا يبقى معلَّقاً أبداً.
 *  - [PullPhase.Settling] عودة القرص إلى مكانه ثم Idle.
 *
 * ولا يُستهلك السحب إلا والقائمة في أولها، فالسكرول العادي — وسكرول الكاروسيل
 * الأفقي — لا يُسلِّح التحديث.
 */
enum class PullPhase { Idle, Dragging, Armed, Refreshing, Settling }

@Composable
fun CinematixPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    atTop: () -> Boolean,
    modifier: Modifier = Modifier,
    topInset: androidx.compose.ui.unit.Dp = 72.dp,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp

    // مسافة التفعيل: سدس الشاشة تقريباً. ثلث الشاشة كان يعني أن السحب العادي
    // لا يبلغها أبداً، فيبقى المؤشر في منتصف طريقه بلا تحديث ولا رجوع
    val thresholdPx = with(density) {
        (screenHeightDp * 0.16f).coerceIn(80.dp, 140.dp).toPx()
    }
    // سحب مقيَّد: المسافة تُقارَن بالحدّ للتفعيل، لكن الحركة نفسها لا تبلغ
    // زر «شاهد الآن» أسفل الصفحة
    val maxPullPx = thresholdPx * 1.05f
    val showAfterPx = with(density) { 24.dp.toPx() }

    var phase by remember { mutableStateOf(PullPhase.Idle) }
    var pull by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    val currentAtTop by rememberUpdatedState(atTop)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentRefreshing by rememberUpdatedState(isRefreshing)

    fun startRefresh() {
        if (phase == PullPhase.Refreshing) return
        phase = PullPhase.Refreshing
        pull = 0f
        currentOnRefresh()
    }

    // الحالة تُقاد من الخارج: ما دام [isRefreshing] صحيحاً فالمؤشر في Refreshing،
    // وحين ينتهي يعود إلى Idle بعد Settling
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            phase = PullPhase.Refreshing
            pull = 0f
        } else if (phase == PullPhase.Refreshing) {
            phase = PullPhase.Settling
        }
    }

    // حرس السحب: إصبع يُرفع بلا نداء fling كان يترك المؤشر واقفاً في منتصف
    // طريقه إلى الأبد - وهو ما رآه. إذا مرّت لحظة بلا حركة والسحب ما زال
    // مفتوحاً، يُكمَل ما كان سيُكمَل عند الإفلات: تحديث إن بلغ المسافة، ورجوع إن لم يبلغ
    LaunchedEffect(phase, pull) {
        if (phase != PullPhase.Dragging && phase != PullPhase.Armed) return@LaunchedEffect
        kotlinx.coroutines.delay(320)
        if (phase == PullPhase.Dragging || phase == PullPhase.Armed) {
            if (pull >= thresholdPx) startRefresh() else phase = PullPhase.Settling
        }
    }

    // الدوران يقوده إطار العرض نفسه: الزاوية تُحسب من الزمن المنقضي، لا من
    // سلسلة animateTo كانت تتوقف في منتصف الدورة إذا تأخّر الإطار التالي
    // أثناء التحديث. الزاوية دالة في الزمن، فلا يمكن أن تجمد في منتصفها
    val spinAngle = remember { mutableFloatStateOf(0f) }
    val spinning = phase == PullPhase.Refreshing
    LaunchedEffect(spinning) {
        if (!spinning) {
            spinAngle.floatValue = 0f
            return@LaunchedEffect
        }
        var startNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (startNs == 0L) startNs = now
                val elapsedMs = (now - startNs) / 1_000_000f
                spinAngle.floatValue = (elapsedMs * (360f / 900f)) % 360f
                if (elapsedMs >= REFRESH_CEILING_MS) phase = PullPhase.Settling
            }
        }
    }

    // Settling: عودة قصيرة ثم Idle
    LaunchedEffect(phase) {
        if (phase != PullPhase.Settling) return@LaunchedEffect
        settle.snapTo(pull)
        pull = 0f
        settle.animateTo(0f, animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
        phase = PullPhase.Idle
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (phase == PullPhase.Refreshing || phase == PullPhase.Settling) return Offset.Zero
                // إصبع إلى أعلى: السحب يُغلق، والقائمة تتولى الباقي
                if (available.y < 0f && pull > 0f) {
                    val consumed = pull.coerceAtMost(-available.y)
                    pull -= consumed
                    phase = if (pull >= thresholdPx) PullPhase.Armed else PullPhase.Dragging
                    if (pull <= 0f) {
                        pull = 0f
                        phase = PullPhase.Idle
                    }
                    return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (phase == PullPhase.Refreshing || phase == PullPhase.Settling) return Offset.Zero
                // السحب المباشر فقط: قفلة (fling) وصلت إلى أعلى القائمة بعد
                // تمرير طويل من أسفلها كانت تُسلِّح التحديث — وهو ما فعله
                // المستخدم بلا قصد حين رجع إلى الأعلى بضربة واحدة
                val isDirectDrag = source == NestedScrollSource.UserInput
                if (available.y > 0f && currentAtTop() && isDirectDrag) {
                    pull = (pull + available.y).coerceAtMost(maxPullPx)
                    phase = when {
                        pull >= thresholdPx -> PullPhase.Armed
                        pull >= showAfterPx -> PullPhase.Dragging
                        else -> PullPhase.Idle
                    }
                    return Offset(0f, available.y)
                }
                // القائمة ليست في أولها: لا سحب
                if (pull > 0f && !currentAtTop()) {
                    pull = 0f
                    phase = PullPhase.Idle
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (phase == PullPhase.Refreshing) return Velocity.Zero
                if (phase == PullPhase.Armed && pull >= thresholdPx) {
                    startRefresh()
                } else if (pull > 0f || phase != PullPhase.Idle) {
                    // إفلات دون المسافة: المؤشر يعود بلا تحديث
                    phase = PullPhase.Settling
                }
                return Velocity.Zero
            }
        }
    }

    Box(modifier = modifier.nestedScroll(connection)) {
        content()

        val refreshing = phase == PullPhase.Refreshing
        val visible = refreshing || (phase == PullPhase.Dragging || phase == PullPhase.Armed)
        val progress = (pull / thresholdPx).coerceIn(0f, 1f)
        // المسافة المرئية محدودة: القرص يتبع الإصبع قليلاً ثم يقف، والقائمة
        // لا تُسحب إلى منتصف الشاشة
        val drop = if (refreshing) {
            with(density) { 12.dp.toPx() }
        } else {
            (pull * 0.5f).coerceAtMost(with(density) { 56.dp.toPx() })
        }

        val indicatorAlpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(durationMillis = 180),
            label = "pullIndicatorAlpha"
        )
        val exitRise by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (visible) 0.dp else (-8).dp,
            animationSpec = tween(durationMillis = 180),
            label = "pullIndicatorRise"
        )

        if (visible || indicatorAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = topInset + exitRise + with(density) { drop.toDp() })
                    .alpha(indicatorAlpha * if (refreshing) 1f else (0.35f + progress * 0.65f))
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.96f))
                    .padding(7.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(if (refreshing) spinAngle.floatValue else progress * 270f)
                ) {
                    val stroke = 2.5.dp.toPx()
                    // القوس في كل حالة كامل الشكل: لا نصف قوس في أي مسافة
                    val sweep = if (refreshing) 100f else 40f + progress * 230f
                    drawArc(
                        // قرص أبيض وقوس أسود في كل حالة، لا لون يتبدّل مع
                        // الحالة: الأخضر كان يظهر في بعض الحالات فقط فيبدو
                        // مؤشرين مختلفين
                        color = Color.Black,
                        startAngle = -90f,
                        sweepAngle = sweep,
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

/** سقف بقاء المؤشر في حالة التحديث: بعده يعود، ويُبلَّغ صاحب الشاشة بالفشل. */
private const val REFRESH_CEILING_MS = 8_000L

/** لا يظهر المؤشر قبل هذه المسافة، فلا تومض حركة عابرة مؤشراً. */
private val SHOW_AFTER_DP = 24.dp

/**
 * المضيف المشترك للسحب-للتحديث: واحد لكل الشاشات.
 *
 * منطق السحب كان مكتوباً داخل الرئيسية وحدها (سقف ثماني ثوانٍ، عمل على IO،
 * ونتيجة مرئية)، فأي شاشة ثانية كانت تحتاج نسخة. هنا مرة واحدة: الشاشة
 * تمرّر عملها فقط، والقواعد تُطبَّق عليها كلها بالشكل نفسه.
 */
@Composable
fun CinematixRefreshable(
    atTop: () -> Boolean,
    onRefreshWork: suspend () -> Unit,
    modifier: Modifier = Modifier,
    showResultToast: Boolean = false,
    onRefreshingChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }

    fun startRefresh() {
        if (isRefreshing) return
        isRefreshing = true
        onRefreshingChange(true)
        scope.launch {
            val startedAt = System.currentTimeMillis()
            // سقف: مؤشر لا ينطفئ أسوأ من تحديث لم يبدأ
            val finished = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        onRefreshWork()
                    }
                    true
                }
            }.getOrNull() == true
            val elapsed = System.currentTimeMillis() - startedAt
            if (elapsed < 400L) delay(400L - elapsed)
            isRefreshing = false
            onRefreshingChange(false)
            if (showResultToast) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(
                        if (finished) com.cinematixapp.app.R.string.home_refresh_done
                        else com.cinematixapp.app.R.string.home_refresh_failed
                    ),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    CinematixPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = { startRefresh() },
        atTop = atTop,
        modifier = modifier
    ) { content() }
}
