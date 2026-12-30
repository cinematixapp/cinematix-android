package com.cinematixapp.app.ui.notifications

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinematixapp.app.data.local.NotificationEntity
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.ultraGlassMorphism
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onNotificationClick: (Int) -> Unit,
    viewModel: NotificationsViewModel = viewModel()
) {
    val notifications by viewModel.notifications.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { 
                        Text(
                            stringResource(R.string.notif_title), 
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(0.08f))
                        ) {
                            Icon(
                                CupIcons.ArrowForward, 
                                contentDescription = "Back", 
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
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
                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                CupIcons.Notifications, 
                                contentDescription = null, 
                                modifier = Modifier.size(100.dp), 
                                tint = Color.White.copy(0.1f)
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Text(
                                stringResource(R.string.notif_empty), 
                                color = Color.White.copy(0.5f), 
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(notifications, key = { it.id }) { item ->
                            NotificationCard(item, onClick = { onNotificationClick(item.id) })
                        }
                        
                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCard(item: NotificationEntity, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    // Live timestamp state
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    
    // Update current time every minute to refresh relative strings
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60000) // 1 minute
            currentTime = System.currentTimeMillis()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp) // Fixed height for consistency
            .ultraGlassMorphism(
                shape = RoundedCornerShape(20.dp),
                baseAlpha = if (item.isRead) 0.08f else 0.15f
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize()
        ) {
            // Right Side Image (taking 1/4 of the width)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(0.25f)
                    .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
            ) {
                if (!item.imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (item.isRead) Color.White.copy(0.05f) 
                                else CinematixCyan.copy(0.15f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CupIcons.Notifications,
                            contentDescription = null,
                            tint = if (item.isRead) Color.White.copy(0.4f) else CinematixCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // Text Content
            Column(
                modifier = Modifier
                    .weight(0.75f)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        
                        if (!item.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CinematixCyan)
                                    .padding(start = 8.dp)
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    Text(
                        text = item.message,
                        color = Color.White.copy(0.7f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                Text(
                    text = formatTimestamp(context, item.timestamp, currentTime),
                    color = Color.White.copy(0.4f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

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
