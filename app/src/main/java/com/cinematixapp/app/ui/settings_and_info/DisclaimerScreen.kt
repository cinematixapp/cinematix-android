package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisclaimerScreen(
    onBack: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            // Background decorative element to make the glass effect visible
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .offset(x = (-50).dp, y = 100.dp)
                    .blur(100.dp)
                    .background(CinematixCyan.copy(alpha = 0.15f), CircleShape)
            )

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                "إخلاء المسؤولية",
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
                                    Icons.AutoMirrored.Filled.ArrowBack,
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
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Glassmorphism Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.08f),
                                        Color.White.copy(alpha = 0.02f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.15f),
                                        Color.Transparent
                                    )
                                ),
                                shape = RoundedCornerShape(24.dp)
                            )
                            .padding(24.dp)
                    ) {
                        Column {
                            Text(
                                text = "تنبيه قانوني هام",
                                color = CinematixCyan,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Right,
                                modifier = Modifier.fillMaxWidth()
                            )
                            
                            Spacer(modifier = Modifier.height(20.dp))
                            
                            DisclaimerParagraph(
                                text = "تطبيق Cinematix لا يقوم باستضافة، أو رفع، أو تخزين أي ملفات فيديو، أو أفلام، أو مسلسلات، أو أي وسائط إعلامية على خوادمه الخاصة بأي شكل من الأشكال."
                            )
                            
                            DisclaimerParagraph(
                                text = "يعمل هذا التطبيق كمجرد دليل أو محرك بحث، حيث يقوم بجمع وفهرسة الروابط المتاحة للعموم والمرفوعة مسبقاً على مواقع وخوادم تابعة لجهات خارجية على شبكة الإنترنت."
                            )
                            
                            DisclaimerParagraph(
                                text = "جميع حقوق الطبع والنشر، والعلامات التجارية، والملكيات الفكرية تخص أصحابها الأصليين. التطبيق لا يتحمل أي مسؤولية قانونية عن المحتوى المعروض، حيث أننا لا نملك أي سيطرة على الخوادم الخارجية التي تستضيف هذه الملفات."
                            )
                            
                            DisclaimerParagraph(
                                text = "إذا كنت تعتقد أن هناك محتوى معروض ينتهك حقوق الطبع والنشر الخاصة بك، يرجى توجيه طلبات الإزالة (DMCA) أو الشكاوى القانونية مباشرة إلى منصات الاستضافة الخارجية التي تستضيف الملف الفعلية. إزالة الرابط من تطبيقنا لا يعني إزالة المحتوى من شبكة الإنترنت."
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(40.dp))
                    
                    Text(
                        text = "فريق دعم سينماتيكس",
                        color = Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun DisclaimerParagraph(text: String) {
    Text(
        text = text,
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 15.sp,
        lineHeight = 26.sp,
        textAlign = TextAlign.Justify,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    )
}
