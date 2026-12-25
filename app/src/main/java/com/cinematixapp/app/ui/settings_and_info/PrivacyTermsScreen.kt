package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
fun PrivacyTermsScreen(
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Privacy, 1: Terms

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            // Background glow effect
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 100.dp, y = 100.dp)
                    .blur(120.dp)
                    .background(CinematixCyan.copy(alpha = 0.1f), CircleShape)
            )

            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                "السياسات والشروط",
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
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    // iOS 26 Tab Switcher
                    GlassTabSwitcher(
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Content Container
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color.White.copy(alpha = 0.03f))
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(0.12f), Color.Transparent)
                                ),
                                RoundedCornerShape(28.dp)
                            )
                            .blur(if (false) 40.dp else 0.dp) // Real blur would be on background
                    ) {
                        // Blurred background inside the card for that "iOS" feel
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(0.02f))
                        )

                        Crossfade(
                            targetState = selectedTab,
                            animationSpec = tween(500),
                            label = "ContentFade"
                        ) { tab ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp)
                            ) {
                                if (tab == 0) {
                                    PrivacyContent()
                                } else {
                                    TermsContent()
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun GlassTabSwitcher(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
            .padding(4.dp)
    ) {
        // Selection Indicator
        val offset by animateDpAsState(
            targetValue = if (selectedTab == 0) 0.dp else (LocalConfiguration().screenWidthDp / 2 - 24).dp, // Approximation
            animationSpec = tween(300),
            label = "IndicatorSlide"
        )
        
        // Dynamic Indicator based on weight instead of offset for better RTL/LTR support
        Row(modifier = Modifier.fillMaxSize()) {
            TabItem(
                text = "سياسة الخصوصية",
                isSelected = selectedTab == 0,
                onClick = { onTabSelected(0) },
                modifier = Modifier.weight(1f)
            )
            TabItem(
                text = "الشروط والأحكام",
                isSelected = selectedTab == 1,
                onClick = { onTabSelected(1) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun RowScope.TabItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .then(if (isSelected) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f),
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun PrivacyContent() {
    Text(
        text = "مرحباً بك في سياسة خصوصية تطبيق Cinematix. نحن نولي أهمية كبرى لحماية بياناتك الشخصية.",
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 24.sp
    )
    Spacer(modifier = Modifier.height(24.dp))
    PolicySection(
        number = "1",
        title = "جمع المعلومات",
        body = "التطبيق لا يقوم بجمع بيانات شخصية حساسة. قد نقوم بجمع بيانات استخدام مجهولة الهوية لتحسين تجربة المستخدم وأداء التطبيق."
    )
    PolicySection(
        number = "2",
        title = "استخدام البيانات",
        body = "تُستخدم البيانات المحفوظة محلياً (مثل 'قائمتي' وسجل المشاهدة) لتحسين تجربتك داخل التطبيق فقط، ولا يتم بيعها أو مشاركتها مع جهات خارجية."
    )
    PolicySection(
        number = "3",
        title = "الروابط الخارجية",
        body = "يقوم التطبيق بجلب روابط من خوادم خارجية. نحن غير مسؤولين عن ممارسات الخصوصية الخاصة بتلك المواقع أو الخوادم التي يتم تشغيل المحتوى منها."
    )
    PolicySection(
        number = "4",
        title = "أمن البيانات",
        body = "نحن نتخذ كافة التدابير التقنية لحماية معلوماتك، ولكن يرجى العلم أنه لا توجد وسيلة نقل عبر الإنترنت آمنة بنسبة 100%."
    )
}

@Composable
fun TermsContent() {
    Text(
        text = "باستخدامك لتطبيق Cinematix، فإنك توافق على الشروط والأحكام التالية:",
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 24.sp
    )
    Spacer(modifier = Modifier.height(24.dp))
    PolicySection(
        number = "1",
        title = "طبيعة الخدمة",
        body = "يعمل Cinematix كمحرك بحث ودليل لفهرسة الروابط المتاحة للعموم على شبكة الإنترنت. التطبيق لا يستضيف أي محتوى مرئي أو ملفات وسائط على خوادمه الخاصة."
    )
    PolicySection(
        number = "2",
        title = "الاستخدام المقبول",
        body = "يُمنع استخدام التطبيق لأي أغراض غير قانونية أو التلاعب بالبرمجيات الخاصة به. أنت توافق على استخدام الخدمة على مسؤوليتك الشخصية."
    )
    PolicySection(
        number = "3",
        title = "الملكية الفكرية",
        body = "جميع العلامات التجارية، والشعارات، وحقوق الطبع والنشر للمحتوى المعروض تنتمي لأصحابها الشرعيين. التطبيق لا يدعي امتلاك أي من المواد التي يتم فهرستها."
    )
    PolicySection(
        number = "4",
        title = "إخلاء المسؤولية",
        body = "التطبيق يُقدم 'كما هو' دون أي ضمانات صريحة أو ضمنية. نحن لا نضمن استمرارية توفر الروابط الخارجية أو خلوها من الأخطاء."
    )
}

@Composable
fun PolicySection(number: String, title: String, body: String) {
    Column(modifier = Modifier.padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(CinematixCyan.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(number, color = CinematixCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 15.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Justify
        )
    }
}

// Extension to get configuration inside Composable
@Composable
fun LocalConfiguration() = androidx.compose.ui.platform.LocalConfiguration.current
