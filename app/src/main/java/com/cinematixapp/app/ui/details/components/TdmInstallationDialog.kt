package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinematixapp.app.ui.player.TdmAction
import com.cinematixapp.app.ui.theme.CinematixCyan

/**
 * نافذة تثبيت TDM (النسخة المضغوطة Compact UI)
 * تم تقليل الارتفاع والمسافات لضمان عدم تغطية الشاشة بالكامل ورؤية الخلفية بوضوح.
 */
@Composable
fun TdmInstallationDialog(
    action: TdmAction,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    val isDownload = action == TdmAction.DOWNLOAD

    val badgeText = if (isDownload) "تحميل أسرع" else "مشاهدة أفضل"
    val titleText = if (isDownload) "تثبيت تطبيق TDM" else "تثبيت مشغل TDM"
    val subtitleText = if (isDownload) {
        "لأقصى سرعة تحميل واستكمال التنزيلات في أي وقت."
    } else {
        "لأفضل تجربة مشاهدة بدون تقطيع وبأعلى جودة وسرعة."
    }

    val mainIcon = if (isDownload) Icons.Default.Download else Icons.Default.PlayArrow

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.86f) // تقليل العرض قليلاً لترك مساحة جانبية لرؤية الخلفية
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(24.dp)
                ),
            color = Color(0xFF0F172A).copy(alpha = 0.96f), // إضافة شفافية بسيطة جداً للخلفية
            tonalElevation = 10.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // 1. زر الإغلاق (X) في الزاوية العلوية مباشرة دون أخذ مساحة (Row) خاصة
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(32.dp)
                        .background(Color.White.copy(alpha = 0.08f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 2. الأيقونة التعبيرية (تم تصغير الحجم من 100 إلى 64 لتقليل الارتفاع)
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        CinematixCyan.copy(alpha = 0.35f),
                                        Color(0xFF1E293B)
                                    )
                                )
                            )
                            .border(1.5.dp, CinematixCyan.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = mainIcon,
                            contentDescription = null,
                            tint = CinematixCyan,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. شارة التجربة (Badge مضغوط)
                    Surface(
                        color = CinematixCyan.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, CinematixCyan.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = CinematixCyan,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = badgeText,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4. العنوان الرئيسي والفرعي (نصوص موجزة وبمسافات أقل)
                    Text(
                        text = titleText,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = subtitleText,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 5. قائمة المميزات (تم ضغط البادينج العمودي من 12 إلى 8 لتقليل الارتفاع)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactFeatureItem(
                            icon = Icons.Default.FlashOn,
                            title = if (isDownload) "سرعة تحميل فائقة" else "أداء سريع وسلس",
                            subtitle = if (isDownload) "تحميل بأقصى سرعة بدون تقييد." else "مشاهدة بدون تقطيع أو تهنيج."
                        )
                        CompactFeatureItem(
                            icon = Icons.Default.HighQuality,
                            title = "جودة عالية حتى 4K",
                            subtitle = "دعم تشغيل جميع جودات الفيديو."
                        )
                        CompactFeatureItem(
                            icon = Icons.Default.Security,
                            title = "آمن 100% وبدون إعلانات",
                            subtitle = "حماية كاملة للخصوصية وتنزيل مباشر."
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // 6. زر التثبيت الرئيسي (ارتفاع 48 بدلاً من 54)
                    Button(
                        onClick = onInstall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinematixCyan,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDownload) "تثبيت التطبيق الآن" else "تثبيت المشغل الآن",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 7. زر الإغلاق (تمت إزالة جملة الأمان المكررة لتوفير المساحة)
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                    ) {
                        Text(
                            text = "إغلاق",
                            color = Color.White.copy(alpha = 0.45f),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * بطاقة مميزات مصغرة (Compact Feature Item) لتوفير المساحة الرأسية
 */
@Composable
fun CompactFeatureItem(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp), // تقليل البادينج لضغط الارتفاع
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CinematixCyan.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CinematixCyan,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}