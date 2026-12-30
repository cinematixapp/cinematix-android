package com.cinematixapp.app.ui.settings_and_info

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.utils.PremiumBackgroundGradient

/**
 * إخلاء المسؤولية: صفحة تحذير، فشكلها تحذيري.
 *
 * كانت بطاقة واحدة فيها كل الفقرات متتابعة بلا فواصل، فتُقرأ ككتلة واحدة
 * ويتخطاها القارئ. هنا عنوان يقود، ثم فقرات مفصولة بخطوط رقيقة وعلامة صفراء
 * على كل واحدة، والتوقيع في نهاية الصفحة. النصوص نفسها لم تتغيّر.
 */
private val DisclaimerAccent = Color(0xFFFFB020)

@Composable
fun DisclaimerScreen(onBack: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            Box(
                modifier = Modifier
                    .size(300.dp)
                    .align(Alignment.TopStart)
                    .offset(x = (-90).dp, y = (-60).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(DisclaimerAccent.copy(alpha = 0.16f), Color.Transparent)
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
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.disc_title),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.size(40.dp))
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(DisclaimerAccent.copy(alpha = 0.14f))
                                .border(1.dp, DisclaimerAccent.copy(alpha = 0.3f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                CupIcons.Warning,
                                contentDescription = null,
                                tint = DisclaimerAccent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = stringResource(R.string.disc_alert),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        DisclaimerRow(stringResource(R.string.disc_p1))
                        DisclaimerDivider()
                        DisclaimerRow(stringResource(R.string.disc_p2))
                        DisclaimerDivider()
                        DisclaimerRow(stringResource(R.string.disc_p3))
                        DisclaimerDivider()
                        DisclaimerRow(stringResource(R.string.disc_p4), last = true)
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.disc_team),
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(36.dp))
                }
            }
        }
    }
}

@Composable
private fun DisclaimerRow(text: String, last: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .width(14.dp)
                .height(2.dp)
                .background(DisclaimerAccent.copy(alpha = 0.8f), RoundedCornerShape(1.dp))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.82f),
            fontSize = 14.5.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DisclaimerDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.06f), thickness = 0.6.dp)
}
