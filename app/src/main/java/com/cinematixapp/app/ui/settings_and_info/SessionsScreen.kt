package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.R
import com.cinematixapp.app.data.SessionRegistry
import com.cinematixapp.app.ui.components.CupIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import kotlinx.coroutines.launch

/**
 * الأجهزة والجلسات: قائمة الأجهزة المفتوحة على الحساب، مع إنهاء أي جهاز آخر.
 *
 * الحالات الأربع صريحة: تحميل، قائمة، فراغ، فشل. الفشل لا يُعرض «لا توجد
 * أجهزة»: ذلك جواب لا يصحّ قبل أن يُقرأ شيء.
 */
@Composable
fun SessionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<SessionRegistry.Session>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        loading = true
        failed = false
        val rows = SessionRegistry.list(context)
        sessions = rows
        failed = rows == null
        loading = false
    }

    LaunchedEffect(Unit) {
        notice = SessionRegistry.takeEvictedDeviceName(context)
        reload()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinematixBackground)
            // نفس هامش شريط الحالة الذي تحمله بقية الشاشات: كانت الشاشة
            // الوحيدة التي يلتصق عنوانها بالشريط
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(CupIcons.ArrowBack, contentDescription = null, tint = Color.White)
            }
            Text(
                text = stringResource(R.string.sessions_title),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        when {
            loading -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) { CircularProgressIndicator(color = CinematixCyan) }

            failed -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.sessions_failed),
                    color = Color.White.copy(alpha = 0.7f)
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { scope.launch { reload() } },
                    colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan)
                ) { Text(stringResource(R.string.retry)) }
            }

            else -> {
                val rows = sessions.orEmpty()
                notice?.let { name ->
                    // سطر واحد كان يُقصّ في منتصف الاسم على هاتف عادي، فصار
                    // بطاقة بسطرين كحد أقصى وهامش مثل بطاقات الأجهزة.
                    // وبلا اسم صالح تُقال الجملة عامة بدل «على null»
                    Text(
                        text = if (name.isBlank()) stringResource(R.string.sessions_evicted_unnamed)
                        else stringResource(R.string.sessions_evicted, name),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
                if (rows.isEmpty()) {
                    Text(
                        text = stringResource(R.string.sessions_empty),
                        color = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(rows, key = { it.id }) { session ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.label,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        text = if (session.current) {
                                            stringResource(R.string.sessions_this_device)
                                        } else {
                                            stringResource(R.string.sessions_last_active, session.lastActiveAt.take(16).replace('T', ' '))
                                        },
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp
                                    )
                                }
                                if (!session.current) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val ended = SessionRegistry.end(context, session.id)
                                                // فشل الإنهاء لا يُترك صامتاً: زر يبدو
                                                // ميتاً أسوأ من رسالة تقول لم يحدث شيء
                                                notice = if (ended) null else context.getString(R.string.sessions_end_failed)
                                                if (ended) reload()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sessions_end),
                                            color = CinematixCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
