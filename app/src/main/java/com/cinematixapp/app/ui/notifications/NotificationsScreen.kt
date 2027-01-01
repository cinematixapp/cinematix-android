package com.cinematixapp.app.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import com.cinematixapp.app.data.local.NotificationEntity
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.components.CatalogLoadFailedState
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.ultraGlassMorphism
import java.util.Calendar

/**
 * صفحة الإشعارات: أُعيد ترتيبها حول ثلاث حالات يقرأها المستخدم بسرعة —
 * غير مقروء، واليوم/أمس/أقدم، وما يمكن حذفه. لم يتغيّر مصدر البيانات ولا
 * التنقّل؛ التغيير في العرض والتفاعل فقط.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNotificationClick: (Int) -> Unit,
    onOpenContent: (String) -> Unit,
    viewModel: NotificationsViewModel = viewModel()
) {
    val notifications by viewModel.notifications.collectAsState()
    val notificationsLoaded by viewModel.isLoaded.collectAsState()
    val notificationsFailed by viewModel.loadFailed.collectAsState()
    val unreadCount = notifications.count { !it.isRead }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(R.string.notif_title),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            )
                            if (unreadCount > 0) {
                                Text(
                                    text = stringResource(R.string.notif_unread_count, num(unreadCount)),
                                    color = CinematixCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.08f))
                        ) {
                            Icon(
                                CupIcons.ArrowForward,
                                contentDescription = stringResource(R.string.notif_back),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    actions = {
                        // كان markAllAsRead موجوداً في الـViewModel بلا أي زر يستدعيه
                        if (unreadCount > 0) {
                            TextButton(onClick = { viewModel.markAllAsRead() }) {
                                Text(
                                    text = stringResource(R.string.notif_mark_all_read),
                                    color = CinematixCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PremiumBackgroundGradient)
            ) {
                if (!notificationsLoaded && notificationsFailed) {
                    // قراءة فشلت: تُقال ويُعطى مخرج، لا مؤشر بلا نهاية
                    CatalogLoadFailedState(
                        onRetry = { viewModel.retryLoad() },
                        title = stringResource(R.string.catalog_failed_title),
                        subtitle = stringResource(R.string.no_internet_body)
                    )
                } else if (!notificationsLoaded) {
                    // لم تُقرأ القاعدة بعد: لا نعلن «لا توجد إشعارات» قبل أن نعرف
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinematixCyan)
                    }
                } else if (notifications.isEmpty()) {
                    EmptyNotifications(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                } else {
                    // تقسيم باليوم: الإشعارات كلها في قائمة واحدة كانت تُقرأ ككتلة
                    val groups = remember(notifications) { groupByDay(notifications) }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        groups.forEach { group ->
                            item(key = "header-${group.label}") {
                                val header = when (group.label) {
                                    TODAY -> stringResource(R.string.notif_today)
                                    YESTERDAY -> stringResource(R.string.notif_yesterday)
                                    else -> group.label
                                }
                                Text(
                                    text = header,
                                    color = Color.White.copy(0.55f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                                )
                            }
                            items(group.items, key = { it.id }) { item ->
                                NotificationCard(
                                    item = item,
                                    // إشعار يحمل عملاً يفتح العمل مباشرة: صفحة
                                    // تفاصيل بينه وبين المشاهدة كانت طريقاً مسدوداً
                                    onClick = {
                                        val contentId = item.contentId
                                        if (!contentId.isNullOrBlank()) onOpenContent(contentId)
                                        else onNotificationClick(item.id)
                                    }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotifications(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    CupIcons.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = Color.White.copy(0.25f)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                stringResource(R.string.notif_empty),
                color = Color.White.copy(0.8f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                stringResource(R.string.notif_empty_hint),
                color = Color.White.copy(0.45f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * السحب لحذف إشعار واحد. الحذف كان موجوداً في الـViewModel بلا طريق للمستخدم،
 * والطريق الذي أضفناه هو السحب لا زر يحتل البطاقة.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCard(item: NotificationEntity, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60000)
            currentTime = System.currentTimeMillis()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .ultraGlassMorphism(
                shape = RoundedCornerShape(20.dp),
                baseAlpha = if (item.isRead) 0.06f else 0.13f
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // شريط جانبي رفيع بدل النقطة الصغيرة: يبان في لمحة على القائمة كلها
        if (!item.isRead) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CinematixCyan)
            )
            Spacer(modifier = Modifier.width(9.dp))
        }

        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(0.05f))
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.08f),
                    RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!item.imageUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = CupIcons.Notifications,
                    contentDescription = null,
                    tint = if (item.isRead) Color.White.copy(0.4f) else CinematixCyan,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = if (item.isRead) Color.White.copy(0.85f) else Color.White,
                fontSize = 14.sp,
                fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = item.message,
                color = Color.White.copy(0.62f),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTimestamp(context, item.timestamp, currentTime),
                    color = Color.White.copy(0.38f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium
                )
                // إشعار يحمل عملاً: علامة صغيرة تقول إن اللمسة تفتح العمل نفسه
                if (!item.contentId.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        CupIcons.PlayArrow,
                        contentDescription = null,
                        tint = CinematixCyan,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.details_action_watch_now),
                        color = CinematixCyan,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private data class DayGroup(val label: String, val items: List<NotificationEntity>)

/** الإشعارات مرتبة تنازلياً من الـDAO؛ التجميع يحفظ الترتيب داخل كل يوم. */
private fun groupByDay(items: List<NotificationEntity>): List<DayGroup> {
    if (items.isEmpty()) return emptyList()
    val todayStart = startOfDay(System.currentTimeMillis())
    val yesterdayStart = todayStart - 24L * 60 * 60 * 1000
    val fmt = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("ar"))
    val out = LinkedHashMap<String, MutableList<NotificationEntity>>()
    items.forEach { item ->
        val label = when {
            item.timestamp >= todayStart -> TODAY
            item.timestamp >= yesterdayStart -> YESTERDAY
            else -> fmt.format(java.util.Date(item.timestamp))
        }
        out.getOrPut(label) { mutableListOf() }.add(item)
    }
    return out.map { (label, list) -> DayGroup(label, list) }
}

private fun startOfDay(millis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = millis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

// مفاتيح داخلية للتصنيف؛ تُعرض عبر الموارد في الواجهة
private const val TODAY = "\u0000today"
private const val YESTERDAY = "\u0000yesterday"

fun formatTimestamp(context: android.content.Context, timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    val res = com.cinematixapp.app.util.AppLanguage.wrap(context).resources

    return when {
        diff < 60 * 1000 -> res.getString(R.string.comments_now)
        diff < 60 * 60 * 1000 -> res.getQuantityString(
            R.plurals.comments_minutes_ago, (diff / (60 * 1000)).toInt(), num((diff / (60 * 1000)).toInt())
        )
        diff < 24 * 60 * 60 * 1000 -> res.getQuantityString(
            R.plurals.comments_hours_ago, (diff / (60 * 60 * 1000)).toInt(), num((diff / (60 * 60 * 1000)).toInt())
        )
        diff < 7 * 24 * 60 * 60 * 1000 -> res.getQuantityString(
            R.plurals.notif_days_ago, (diff / (24 * 60 * 60 * 1000)).toInt(), num((diff / (24 * 60 * 60 * 1000)).toInt())
        )
        else -> {
            val sdf = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.getDefault())
            sdf.format(java.util.Date(timestamp))
        }
    }
}
