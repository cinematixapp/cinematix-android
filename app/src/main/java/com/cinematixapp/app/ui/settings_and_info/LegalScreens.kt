package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.R
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.utils.PremiumBackgroundGradient

/**
 * صفحتان منفصلتان، لا صفحة واحدة بتبويب مخفي.
 *
 * كانت السياسة والشروط شاشة واحدة بتبويبين، وبعد فصلهما بقي لكل بند تبويبٌ
 * مخفيّ عن الآخر — نفس الشكل مرتين. هنا لكل واحدة شكلها: الخصوصية بطاقات
 * مرقّمة تحت درع، والشروط خطّ زمني متصل تحت مستند. النصوص نفسها لم تُمسّ،
 * وهي التي كانت تُعرض قبل اليوم.
 */

private val PrivacyAccent = CinematixCyan
private val TermsAccent = CinematixGradientGreen

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        LegalScaffold(
            onBack = onBack,
            accent = PrivacyAccent,
            icon = { tint -> Icon(CupIcons.PrivacyTip, contentDescription = null, tint = tint, modifier = Modifier.size(34.dp)) },
            title = stringResource(R.string.privacy_title),
            subtitle = stringResource(R.string.privacy_hero_sub),
            updated = stringResource(R.string.privacy_updated)
        ) {
            PrivacyIntro()
            Spacer(modifier = Modifier.height(18.dp))
            PrivacySectionCard("1", stringResource(R.string.privacy_collect_title), stringResource(R.string.privacy_collect_body))
            PrivacySectionCard("2", stringResource(R.string.privacy_use_title), stringResource(R.string.privacy_use_body))
            PrivacySectionCard("3", stringResource(R.string.privacy_links_title), stringResource(R.string.privacy_links_body))
            PrivacySectionCard("4", stringResource(R.string.privacy_security_title), stringResource(R.string.privacy_security_body))
        }
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        LegalScaffold(
            onBack = onBack,
            accent = TermsAccent,
            icon = { tint -> Icon(CupIcons.Description, contentDescription = null, tint = tint, modifier = Modifier.size(34.dp)) },
            title = stringResource(R.string.terms_title),
            subtitle = stringResource(R.string.terms_hero_sub),
            updated = stringResource(R.string.terms_updated)
        ) {
            TermsIntro()
            Spacer(modifier = Modifier.height(18.dp))
            TermsTimelineRow("1", stringResource(R.string.terms_service_title), stringResource(R.string.terms_service_body), isLast = false)
            TermsTimelineRow("2", stringResource(R.string.terms_use_title), stringResource(R.string.terms_use_body), isLast = false)
            TermsTimelineRow("3", stringResource(R.string.terms_ip_title), stringResource(R.string.terms_ip_body), isLast = false)
            TermsTimelineRow("4", stringResource(R.string.terms_disclaimer_title), stringResource(R.string.terms_disclaimer_body), isLast = true)
        }
    }
}

@Composable
fun LegalScaffold(
    onBack: () -> Unit,
    accent: Color,
    icon: @Composable (Color) -> Unit,
    title: String,
    subtitle: String,
    // شاشات أخرى (عن التطبيق، مركز المساعدة) تستعمل نفس الهيكل بلا سطر
    // «آخر تحديث»: الحقل اختياري فلا يُرسم إلا حين يُمرَّر
    updated: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PremiumBackgroundGradient)
    ) {
        // هالة لونية واحدة بلون الصفحة: تفرّق الاثنتين بالنظرة لا بالنص
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopEnd)
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
        )

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Icon(
                        CupIcons.ArrowForward,
                        contentDescription = stringResource(R.string.legal_back),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) { icon(accent) }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (updated != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(text = updated, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                } else {
                    Spacer(modifier = Modifier.height(22.dp))
                }

                content()

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun PrivacyIntro() {
    Text(
        text = stringResource(R.string.privacy_intro),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp
    )
}

@Composable
private fun TermsIntro() {
    Text(
        text = stringResource(R.string.terms_intro),
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp
    )
}

/** بند خصوصية: بطاقة زجاجية مرقّمة، بلا خط زمني. */
@Composable
private fun PrivacySectionCard(number: String, title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(PrivacyAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(number, color = PrivacyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = body,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 14.sp,
            lineHeight = 23.sp,
            textAlign = TextAlign.Start
        )
    }
}

/** بند شروط: على خط واحد متصل، بنقطة لكل بند، شكل مختلف عن بطاقات الخصوصية. */
@Composable
private fun TermsTimelineRow(number: String, title: String, body: String, isLast: Boolean) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(28.dp)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(TermsAccent)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(72.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 4.dp, bottom = if (isLast) 8.dp else 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = number,
                    color = TermsAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = body,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Start
            )
        }
    }
}
