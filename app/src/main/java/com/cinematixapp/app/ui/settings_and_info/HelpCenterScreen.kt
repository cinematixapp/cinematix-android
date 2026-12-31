package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.animation.*
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpCenterScreen(
    onBack: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            // Background artistic glow
            Box(
                modifier = Modifier
                    .size(350.dp)
                    .align(Alignment.CenterEnd)
                    .offset(x = 100.dp, y = (-150).dp)
                    .blur(120.dp)
                    .background(CinematixCyan.copy(alpha = 0.08f), CircleShape)
            )

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.help_center_title),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(0.1f))
                            ) {
                                Icon(
                                    CupIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Header Subtitle
                    Column {
                        Text(
                            text = stringResource(R.string.help_center_title),
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.help_center_q),
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.help_faq),
                        color = CinematixCyan,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // FAQ Items
                    FaqItem(
                        question = stringResource(R.string.help_q1),
                        answer = stringResource(R.string.help_a1)
                    )

                    FaqItem(
                        question = stringResource(R.string.help_q2),
                        answer = stringResource(R.string.help_a2)
                    )

                    FaqItem(
                        question = stringResource(R.string.help_q3),
                        answer = stringResource(R.string.help_a3)
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Contact Section
                    ContactSection()
                }
            }
        }
    }
}

@Composable
fun FaqItem(question: String, answer: String) {
    var isExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                ),
                RoundedCornerShape(24.dp)
            )
            .clickable { isExpanded = !isExpanded }
            .padding(20.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = question,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (isExpanded) CupIcons.KeyboardArrowDown else CupIcons.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = CinematixCyan
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = answer,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ContactSection() {
    val context = LocalContext.current

    // مفتاحا اللوحة: شارة تلغرام ورابط القناة. كانا يُقرآن في نموذج الإعدادات
    // ولا يقرأهما أي مكان في التطبيق، فالرابط كان ثابتاً والمفتاح بلا أثر
    val repository = remember { com.cinematixapp.app.data.DataSource.get() }
    var telegramVisible by remember { mutableStateOf(true) }
    var telegramUrl by remember { mutableStateOf("https://t.me/+S99o789SRZJmYmI0") }
    LaunchedEffect(Unit) {
        repository.getSiteSettingsFlow().collect { settings ->
            val config = settings?.appConfig
            telegramVisible = config?.showTelegramBadge ?: true
            val remote = config?.telegramChannelUrl.orEmpty().trim()
            if (remote.isNotEmpty()) telegramUrl = remote
        }
    }

    // داخل لامبدات: النصوص تُقرأ هنا
    val soonToast = stringResource(R.string.help_soon)
    val cannotOpenLink = stringResource(R.string.account_cannot_open_link)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                1.dp,
                Color.White.copy(alpha = 0.15f),
                RoundedCornerShape(28.dp)
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.help_not_found),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ContactButton(
                icon = CupIcons.Email,
                text = stringResource(R.string.help_contact),
                modifier = Modifier.weight(1f),
                onClick = {
                    Toast.makeText(context, soonToast, Toast.LENGTH_SHORT).show()
                }
            )
            if (telegramVisible) {
                ContactButton(
                    icon = CupIcons.Send,
                    text = stringResource(R.string.help_telegram),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(telegramUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, cannotOpenLink, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ContactButton(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = Color.White.copy(alpha = 0.1f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = CinematixCyan, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
