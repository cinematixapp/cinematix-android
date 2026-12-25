package com.cinematixapp.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.utils.glassMorphism
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * البوابة: أول شاشة يراها من يفتح «حسابي» بلا حساب وبلا ملف.
 *
 * ثلاث نقاط تقول ما يقدّمه الحساب، ثم قراران واضحان: إنشاء حساب، أو دخول.
 * و«المتابعة بدون حساب» إجراء هادئ ثالث لا بديل مُخفى — الضيف يستطيع التصفح
 * كاملاً كما في الموقع، وهذا اختيار منتج لا احتياط.
 */
@Composable
fun AccountGateScreen(
    onSignUp: () -> Unit,
    onSignIn: () -> Unit,
    onContinueWithoutAccount: () -> Unit
) {
    AuthBackdrop {
        AuthColumn {
            Spacer(modifier = Modifier.height(28.dp))

            AuthEntrance {
                AuthWordmark(size = 34.sp)

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "أفلام ومسلسلات، وقائمتك معك أينما ذهبت",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                AuthCard {
                    BenefitRow(
                        icon = { Icon(Icons.Default.DownloadDone, null, tint = CinematixCyan, modifier = Modifier.size(20.dp)) },
                        title = "شاهد بجودتك",
                        subtitle = "اختر الجودة مرة، وتبقى لك"
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    BenefitRow(
                        icon = { Icon(Icons.Default.Lock, null, tint = CinematixCyan, modifier = Modifier.size(20.dp)) },
                        title = "قائمتك ومتابعتك محفوظة",
                        subtitle = "على كل أجهزتك، ومن حيث توقفت"
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    BenefitRow(
                        icon = { Icon(Icons.Default.People, null, tint = CinematixCyan, modifier = Modifier.size(20.dp)) },
                        title = "حتى خمسة ملفات لكل حساب",
                        subtitle = "لكل ملف قائمته ورمز الأبوين"
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                AuthPrimaryButton(text = "إنشاء حساب", onClick = onSignUp)

                Spacer(modifier = Modifier.height(10.dp))

                AuthSecondaryButton(text = "لدي حساب — تسجيل الدخول", onClick = onSignIn)

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    AuthQuietAction(
                        text = "المتابعة بدون حساب",
                        onClick = onContinueWithoutAccount
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun BenefitRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(Color.White.copy(alpha = 0.06f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(modifier = Modifier.size(12.dp))
        androidx.compose.foundation.layout.Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp
            )
        }
    }
}

/** الزر الثانوي: حدّ رقيق بلا تعبئة، فلا ينافس الأساسي. */
@Composable
fun AuthSecondaryButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .glassMorphism(RoundedCornerShape(26.dp), baseAlpha = 0.06f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
