package com.cinematixapp.app.ui.details.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.data.Server
import com.cinematixapp.app.ui.theme.CairoFontFamily
import com.cinematixapp.app.ui.theme.CinematixCyan

/**
 * نافذة سفلية لاختيار جودة المشاهدة، مصممة لتطابق التصميم الجديد بالكامل.
 * تفتح بحجم المحتوى بالكامل مباشرة (بدون سحب) وبمساحات مدمجة.
 * تم إضافة دعم للجودة المحددة (Selected) لتمييزها بإطار أزرق.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualitySelectionBottomSheet(
    servers: List<Server>,
    selectedServer: Server? = null, // تمرير السيرفر المحدد حالياً
    onDismiss: () -> Unit,
    onServerSelect: (Server) -> Unit,
    primaryColor: Color? = null,
    secondaryColor: Color? = null,
    darkColor: Color? = null
) {
    val sheetBackgroundColor = darkColor ?: Color(0xFF0F172A) // لون خلفية يطابق الصورة بدقة أكبر

    // تم تغيير skipPartiallyExpanded إلى true لتفتح النافذة بالكامل دون الحاجة للسحب
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sheetBackground = if (primaryColor != null && secondaryColor != null && darkColor != null) {
        Brush.verticalGradient(
            colors = listOf(
                primaryColor,
                secondaryColor,
                darkColor
            )
        )
    } else {
        Brush.linearGradient(listOf(sheetBackgroundColor, sheetBackgroundColor))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBackgroundColor,
        scrimColor = Color.Black.copy(alpha = 0.75f),
        dragHandle = null
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .background(sheetBackground)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.25f))
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "اختر الجودة",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CairoFontFamily,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "اختر الجودة المناسبة لك واستمتع بالمشاهدة",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        fontFamily = CairoFontFamily,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )

                    // تقليل المسافات البينية لتوفير المساحة وعرض العناصر بشكل متناسق
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        servers.forEach { server ->
                            QualityItem(
                                server = server,
                                // التحقق مما إذا كان السيرفر هو نفسه المحدد حالياً (يمكن المتاجرة بالـ url أو الـ id إذا توفر)
                                isSelected = selectedServer?.name == server.name,
                                onClick = { onServerSelect(server) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = CinematixCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "جميع الجودات متاحة للاستمتاع بتجربة مشاهدة سلسة",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            fontFamily = CairoFontFamily
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityItem(
    server: Server,
    isSelected: Boolean = false, // خاصية جديدة لتحديد ما إذا كان العنصر مختاراً
    onClick: () -> Unit
) {
    val name = server.name.lowercase()

    // تحديد ألوان النصوص والشارات بناءً على الجودة
    val (badgeText, badgeColor, label, usePlayIcon) = when {
        name.contains("1080") -> Quad("HD", Color(0xFF0091FF), server.name, false)
        name.contains("720") -> Quad("HD", Color(0xFF8A2BE2), server.name, false)
        name.contains("480") -> Quad("SD", Color(0xFF00E676), server.name, false)
        name.contains("360") -> Quad("SD", Color(0xFFFFC107), server.name, false)
        else -> Quad("", Color.Gray, server.name.ifEmpty { "سيرفر مشاهدة" }, true)
    }

    // إذا كان العنصر محدداً يكون الإطار أزرق (مثل الصورة)، غير ذلك يكون رمادي شفاف
    val borderColor = if (isSelected) {
        Color(0xFF0091FF) // اللون الأزرق للعنصر المختار
    } else {
        Color(0xFF334155).copy(alpha = 0.5f) // إطار رمادي موحد للباقي
    }

    val subtitle = when {
        name.contains("1080") -> "جودة عالية"
        name.contains("720") -> "جودة متوسطة"
        name.contains("480") -> "جودة منخفضة"
        name.contains("360") -> "جودة أقل"
        else -> "مشاهدة مباشرة"
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp), // تقليل الارتفاع ليكون مدمجاً وأنيقاً
        color = Color(0xFF1E293B),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // معلومات الجودة (على اليمين في وضع RTL)
            Column(
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CairoFontFamily
                )
                Text(
                    text = subtitle,
                    color = Color.Gray.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontFamily = CairoFontFamily
                )
            }

            // شارة الجودة أو أيقونة التشغيل (على اليسار في وضع RTL)
            if (usePlayIcon) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = CinematixCyan,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, badgeColor),
                    modifier = Modifier.size(width = 38.dp, height = 24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CairoFontFamily
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Preview(showBackground = true, backgroundColor = 0xFF0F172A)
@Composable
fun QualitySelectionContentPreview() {
    val mockServers = listOf(
        Server(name = "1080p"),
        Server(name = "720p"),
        Server(name = "480p"),
        Server(name = "360p"),
        Server(name = "سيرفر خاص")
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0F172A))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "اختر الجودة",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CairoFontFamily,
                textAlign = TextAlign.Center
            )

            Text(
                text = "اختر الجودة المناسبة لك واستمتع بالمشاهدة",
                color = Color.Gray,
                fontSize = 12.sp,
                fontFamily = CairoFontFamily,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                mockServers.forEachIndexed { index, server ->
                    QualityItem(
                        server = server,
                        isSelected = index == 0, // جعل العنصر الأول (1080p) مختاراً كمثال في الـ Preview
                        onClick = {}
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = CinematixCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "جميع الجودات متاحة للاستمتاع بتجربة مشاهدة سلسة",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontFamily = CairoFontFamily
                )
            }
        }
    }
}