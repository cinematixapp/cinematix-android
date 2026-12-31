package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.CinematixBackground

@Composable
fun NoInternetScreen(
    onRetry: () -> Unit,
    // مدخل التنزيلات: يظهر فقط إن كان على الجهاز شيء يُشاهد. رابط إلى صفحة
    // فارغة أسوأ من لا رابط
    downloadedCount: Int = 0,
    onOpenDownloads: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinematixBackground)
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.no_internet_title),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.no_internet_body),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp
            )

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Text(
                    text = stringResource(R.string.common_retry),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // مخرج التنزيلات ظاهر دائماً: من قطع بياناته ليتفرّج على ما حمّله
            // يحتاج طريقاً إلى الصفحة، لا زر «أعد المحاولة» وحده. الرقم يظهر
            // حين يكون هناك ما يُشاهد فعلاً
            if (onOpenDownloads != null) {
                Spacer(modifier = Modifier.height(28.dp))
                if (downloadedCount > 0) {
                    Text(
                        text = stringResource(R.string.no_internet_offline_lead),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                // زر ثانٍ بلا إطار ثقيل: الأساس هنا هو «أعد المحاولة»، وهذا مخرج
                Button(
                    onClick = onOpenDownloads,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.10f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(32.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = if (downloadedCount > 0)
                            stringResource(R.string.no_internet_offline_button, com.cinematixapp.app.util.num(downloadedCount))
                        else stringResource(R.string.no_internet_downloads_button),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
