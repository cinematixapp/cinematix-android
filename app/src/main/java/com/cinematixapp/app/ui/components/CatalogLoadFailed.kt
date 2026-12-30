package com.cinematixapp.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.data.Diagnostics
import com.cinematixapp.app.ui.theme.CinematixCyan

/**
 * لا محتوى ولا نسخة على الجهاز: رسالة صريحة وزر يعيد المحاولة فعلاً.
 *
 * كان الهيكل العظمي يُعرض بلا نهاية حين يفشل الطلب ولا يوجد كاش، فيبدو
 * التطبيق كأنه يحمّل شيئاً لا يأتي. الهيكل حالةُ طلبٍ جارٍ فقط.
 *
 * السطر الثاني هو سبب الفشل بجملة واحدة من طبقة البيانات
 * (`Diagnostics.catalogProblem`)، مثل «لا يوجد اتصال بالإنترنت». يُعرض بدل
 * النص العام حين يوجد، فيعرف المستخدم ما يجري قبل أن يضغط الزر.
 */
@Composable
fun CatalogLoadFailedState(
    onRetry: () -> Unit,
    // الافتراضي null لا نصاً: قيمة المعامل الافتراضية ليست @Composable،
    // فاستدعاء stringResource فيها لا يُصرَّف. النص يُحلّ داخل الجسم
    title: String? = null,
    subtitle: String? = null
) {
    val problem by Diagnostics.catalogProblem.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 420.dp)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title ?: stringResource(R.string.catalog_failed_title),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = problem?.let { stringResource(it) }
                ?: subtitle ?: stringResource(R.string.catalog_failed_subtitle),
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(CinematixCyan)
                .clickable { onRetry() }
                .padding(horizontal = 28.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.common_retry),
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
