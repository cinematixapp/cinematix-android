package com.cinematixapp.app.ui.system

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.cinematixapp.app.R
import com.cinematixapp.app.ui.components.CinematixProgressLine
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen

/**
 * شاشة تحديث التطبيق.
 *
 * الرقم المعروض يأتي من صفّ `app_release` في سوبابيز: رقم بناء يُقارَن رقماً،
 * واسم إصدار يُعرض كما كتبه صاحب التطبيق. الشكل واحد على كل الأجهزة: هالة
 * علوية، علامة التطبيق، ثم الحالة — إما زر تحديث، أو شريط تحميل حقيقي يبدأ
 * فارغاً ويمتلئ من جهة واحدة، أو تثبيت بعد اكتمال الملف.
 */
@Composable
fun UpdateScreen(
    onUpdateClick: () -> Unit,
    isDownloading: Boolean = false,
    isComplete: Boolean = false,
    progress: Float = 0f,
    sizeInfo: String = "",
    errorMessage: String? = null,
    versionName: String = "",
    /** تحديث إجباري: لا زر إغلاق. والاختياري يُغلق ويبقى التطبيق صالحاً */
    isForced: Boolean = false,
    onDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val surfaceDark = Color(0xFF12161F)
    val backgroundDark = Color(0xFF080B11)

    // طفو خفيف للعلامة: حركة بطيئة لا ترتجف
    val float = rememberInfiniteTransition(label = "mark_float")
    val markOffset by float.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mark_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .background(backgroundDark)
    ) {
        // هالة علوية بدل صندوق مصمت: تدرّج واحد ينتهي إلى الشفافية
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(CinematixCyan.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // علامة التطبيق: إطار متدرّج حول مربّع داكن
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(y = markOffset.dp)
                    .size(112.dp)
                    .background(
                        brush = Brush.linearGradient(listOf(CinematixCyan, CinematixGradientGreen)),
                        shape = RoundedCornerShape(30.dp)
                    )
                    .padding(2.dp)
                    .background(color = surfaceDark, shape = RoundedCornerShape(28.dp))
            ) {
                Icon(
                    imageVector = CupIcons.RocketLaunch,
                    contentDescription = stringResource(R.string.update_icon_desc),
                    modifier = Modifier.size(50.dp),
                    tint = CinematixCyan
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            Text(
                text = stringResource(R.string.update_available_title),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            if (versionName.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.update_version_chip, versionName),
                    color = CinematixCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CinematixCyan.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.update_available_body),
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.62f),
                textAlign = TextAlign.Center,
                lineHeight = 24.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF6B6B),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFF6B6B).copy(alpha = 0.10f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (isDownloading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.update_downloading),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            color = CinematixCyan,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    CinematixProgressLine(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth(),
                        height = 8.dp,
                        color = CinematixCyan,
                        trackColor = Color.White.copy(alpha = 0.10f)
                    )
                    if (sizeInfo.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = sizeInfo,
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                Button(
                    onClick = onUpdateClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(listOf(CinematixCyan, CinematixGradientGreen)),
                                RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isComplete) CupIcons.SystemUpdate else CupIcons.Download,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(
                                    if (isComplete) R.string.update_install_now else R.string.update_app
                                ),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            if (!isForced) {
                Spacer(modifier = Modifier.height(10.dp))
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.update_later),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.update_problem),
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 13.sp
            )
            TextButton(
                onClick = {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, "https://t.me/Cinematics_notices_bot".toUri())
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, context.getString(R.string.about_cannot_open_link), Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text(
                    text = stringResource(R.string.update_contact_telegram),
                    color = CinematixCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
