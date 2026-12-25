package com.cinematixapp.app.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.cinematixapp.app.ui.auth.AuthGlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * التوجيه بعد التسجيل: تأكيد اسم الملف وصورته، أو تخطّيه.
 *
 * التخطي يُكمل الإعداد أيضاً (سلوك الموقع)، ويبقى في شاشة الحساب صفّ «أكمل
 * إعداد ملفك» لمن خرج من التطبيق قبل أن يصل — فيكون التوجيه قابلاً للاستئناف
 * بلا أن يُحتجز المستخدم في شاشة لا مخرج منها.
 */
@Composable
fun ProfileOnboardingScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit = onDone
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val repository = remember { ProfileRepository.getInstance() }
    val scope = rememberCoroutineScope()

    val active = remember { repository.activeProfile(prefs) }
    var name by remember { mutableStateOf(active?.name ?: "") }
    var avatarUrl by remember { mutableStateOf(active?.avatarUrl ?: "") }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun finish(profile: ViewingProfile?) {
        scope.launch {
            saving = true
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (profile != null) {
                repository.update(context, uid, profile)
            }
            if (!uid.isNullOrEmpty()) {
                repository.markSetupCompleted(uid)
            }
            saving = false
            onDone()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PremiumBackgroundGradient)
    ) {
        AuthGlow()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "ملفك جاهز تقريباً",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "هذا الاسم والصورة التي ستظهر لك. يمكنك تغييرهما في أي وقت من الحساب.",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable { showAvatarSheet = true },
                contentAlignment = Alignment.Center
            ) {
                if (avatarUrl.isNotEmpty()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "اختيار صورة",
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = { showAvatarSheet = true }) {
                Text("اختيار صورة", color = CinematixCyan, fontSize = 13.sp)
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(ViewingProfile.MAX_NAME)
                    errorMessage = ""
                },
                placeholder = { Text("اسم الملف", color = Color.Gray) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = CinematixCyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF6B6B),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = "اكتب اسماً للملف"
                    } else {
                        finish(
                            active?.copy(
                                name = name.trim(),
                                avatarUrl = avatarUrl
                            )
                        )
                    }
                },
                enabled = !saving,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(CinematixCyan, CinematixGradientGreen)),
                            RoundedCornerShape(28.dp)
                        )
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (saving) "جارٍ الحفظ…" else "تم",
                        color = Color.Black,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(onClick = { finish(null) }, enabled = !saving) {
                Text(
                    text = "تخطّي الآن",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp
                )
            }
        }
    }

    if (showAvatarSheet) {
        AvatarSelectionSheet(
            selectedUrl = avatarUrl,
            onAvatarSelect = { url ->
                avatarUrl = url
                showAvatarSheet = false
            },
            onDismiss = { showAvatarSheet = false }
        )
    }
}
