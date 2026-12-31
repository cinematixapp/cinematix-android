package com.cinematixapp.app.ui.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinematixapp.app.R
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.util.appLayoutDirection

/**
 * تفاصيل الإشعار — نفس لغة «عن التطبيق» و«التنزيلات»: خلفية واحدة، هالة،
 * وبطاقة زجاجية.
 *
 * وأهم من الشكل: الإشعار الذي يعلن حلقة جديدة يجب أن يوصل إليها. الصفحة كانت
 * تنتهي عند النص، فلا زر ولا مسار للعمل الذي جاء الإشعار من أجله. الآن الصورة
 * نفسها تُفتح، وتحتها زر «شاهد الآن» حين يحمل الإشعار معرّف عمل.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationDetailScreen(
    notificationId: Int,
    onBack: () -> Unit,
    onOpenContent: (String) -> Unit,
    viewModel: NotificationsViewModel = viewModel()
) {
    val context = LocalContext.current
    val selectedNotification by viewModel.selectedNotification.collectAsState()

    LaunchedEffect(notificationId) {
        viewModel.selectNotification(notificationId)
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            Box(
                modifier = Modifier
                    .size(520.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = (-240).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                CinematixCyan.copy(alpha = 0.14f),
                                CinematixCyan.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.notif_detail_title),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.1f))
                            ) {
                                Icon(
                                    CupIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back),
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
                val item = selectedNotification
                if (item == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinematixCyan, strokeWidth = 2.dp)
                    }
                } else {
                    val contentId = item.contentId?.takeIf { it.isNotBlank() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        // الصورة: بطاقة زجاجية بحدّ متدرّج، وتُفتح إن كان هناك عمل
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)
                                    ),
                                    RoundedCornerShape(24.dp)
                                )
                                .then(
                                    if (contentId != null) Modifier.clickable { onOpenContent(contentId) }
                                    else Modifier
                                )
                        ) {
                            if (!item.imageUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = item.imageUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(230.dp),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        CupIcons.Notifications,
                                        contentDescription = null,
                                        tint = CinematixCyan,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // وقت الإشعار كشريحة صغيرة، لا سطراً باهتاً في الطرف
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.07f))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = formatTimestamp(context, item.timestamp),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 32.sp
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = item.message,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 15.sp,
                            lineHeight = 26.sp,
                            textAlign = TextAlign.Start
                        )

                        if (contentId != null) {
                            Spacer(Modifier.height(24.dp))
                            // الزر هو سبب الصفحة: إشعار بحلقة جديدة بلا طريق
                            // إليها أسوأ من ألا تكون هناك صفحة أصلاً
                            Button(
                                onClick = { onOpenContent(contentId) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinematixCyan,
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(
                                    CupIcons.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.details_action_watch_now),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}
