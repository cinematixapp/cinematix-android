package com.cinematixapp.app.ui.settings_and_info

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.R
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.util.appLayoutDirection

/**
 * «عن التطبيق» — صفحة المنتج، لا قائمة إعدادات.
 *
 * ثلاثة تغييرات عن النسخة السابقة:
 *  - الهالة صارت تدرّجاً شعاعياً ينتهي إلى الشفافية داخل حدوده. كانت صندوقاً
 *    بتأثير blur، وblur يُقصّ عند حدود الطبقة، فظهر حدّ رأسي في الخلفية.
 *  - الوصف انقسم إلى ثلاث جمل بعنوان لكل واحدة، بلا صناديق: المسافات
 *    والوزن الطباعي يحملانها.
 *  - الصفّان صارا بطاقتين زجاجيتين لهما أيقونة في مربع ملوّن وسهم في الطرف.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            packageInfo.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            // هالة علوية: تدرّج شعاعي، لا blur، فلا حدّ يُقصّ
            Box(
                modifier = Modifier
                    .size(520.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = (-220).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                CinematixCyan.copy(alpha = 0.16f),
                                CinematixCyan.copy(alpha = 0.05f),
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
                                stringResource(R.string.about_title),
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
                                    contentDescription = stringResource(R.string.common_back),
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
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(8.dp))

                    // البطل: الشعار كبير، ثم الشعار النصي بوزن العرض، ثم الإصدار كتفصيل هادئ
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(34.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.18f), Color.Transparent)
                                ),
                                RoundedCornerShape(34.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.mipmap.cinematix_logo_foreground),
                            contentDescription = "Cinematix Logo",
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(1.45f),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    // الشعار كلمة واحدة لا سطران: كان ينكسر قبل الحرف الأخير
                    // فيسقط «س» وحده بحجم ٤٠، وهو ما قُرئ هرجاً. يُقاس النص
                    // الفعلي ويُصغَّر ليلائم العرض، فلا ينكسر على أي جهاز ولا
                    // مع تكبير خط النظام
                    val wordmark = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White)) {
                            append(stringResource(R.string.brand_first))
                        }
                        withStyle(
                            SpanStyle(
                                brush = Brush.horizontalGradient(
                                    listOf(CinematixCyan, CinematixGradientGreen)
                                )
                            )
                        ) { append(stringResource(R.string.brand_second)) }
                    }
                    val measurer = rememberTextMeasurer()
                    val wordmarkStyle = TextStyle(
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp
                    )
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val measured = measurer.measure(
                            text = wordmark,
                            style = wordmarkStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                        val available = with(LocalDensity.current) { maxWidth.toPx() }
                        val fit = if (measured.size.width > available && measured.size.width > 0) {
                            (40f * available / measured.size.width).coerceAtLeast(18f)
                        } else {
                            40f
                        }
                        Text(
                            text = wordmark,
                            style = wordmarkStyle.copy(fontSize = fit.sp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.about_version, versionName),
                        color = Color.White.copy(alpha = 0.42f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    )

                    Spacer(Modifier.height(34.dp))

                    // ثلاث جمل، كل واحدة بعنوانها: بلا صناديق، المسافة هي الفاصل
                    AboutStatement(
                        title = stringResource(R.string.about_hero_1_title),
                        body = stringResource(R.string.about_hero_1_body)
                    )
                    Spacer(Modifier.height(22.dp))
                    AboutStatement(
                        title = stringResource(R.string.about_hero_2_title),
                        body = stringResource(R.string.about_hero_2_body)
                    )
                    Spacer(Modifier.height(22.dp))
                    AboutStatement(
                        title = stringResource(R.string.about_hero_3_title),
                        body = stringResource(R.string.about_hero_3_body)
                    )

                    Spacer(Modifier.height(34.dp))

                    AboutActionCard(
                        icon = CupIcons.Send,
                        title = stringResource(R.string.about_contact),
                        subtitle = stringResource(R.string.about_contact_sub),
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+S99o789SRZJmYmI0"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.about_cannot_open_link),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )

                    Spacer(Modifier.height(12.dp))

                    AboutActionCard(
                        icon = CupIcons.Star,
                        title = stringResource(R.string.about_rate),
                        subtitle = stringResource(R.string.about_rate_sub),
                        onClick = {
                            Toast.makeText(
                                context,
                                context.getString(R.string.hero_coming_soon),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )

                    Spacer(Modifier.height(36.dp))
                }
            }
        }
    }
}

/** سطر واحد من صفحة المنتج: عنوان بوزن واضح، وسطر تحته هادئ */
@Composable
private fun AboutStatement(title: String, body: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 26.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 14.sp,
            lineHeight = 23.sp
        )
    }
}

/** بطاقة إجراء: أيقونة في مربع ملوّن، عنوان وسطر، وسهم في الطرف */
@Composable
private fun AboutActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.Transparent)
                ),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CinematixCyan.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CinematixCyan,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp
            )
        }
        Icon(
            imageVector = CupIcons.KeyboardArrowLeft,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp)
        )
    }
}
