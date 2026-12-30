package com.cinematixapp.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.style.TextDirection
import com.cinematixapp.app.ui.components.followsRtl
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import com.cinematixapp.app.ui.components.CupIcons

/**
 * هوية واحدة لشاشات الحساب: الخلفية المتدرّجة القائمة، وهالتان سماويتان
 * خفيفتان تعطيان العمق، بلا أصل صورة وبلا لون خارج الـtokens.
 *
 * الغرض أن تبدو الشاشات الثلاث شاشة منتج واحدة لا نموذجاً، وأن تُستخدم نفس
 * المكوّنات في المنتقي والتوجيه فتبقى الهوية واحدة.
 */
@Composable
fun AuthBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PremiumBackgroundGradient)
    ) {
        AuthGlow()
        content()
    }
}

/**
 * هالتا الهوية: تُضاف كطفل أول في أي شاشة حساب قائمة، فتبقى الشاشات كلها
 * بهوية واحدة بلا إعادة بناء.
 */
@Composable
fun AuthGlow() {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .size(340.dp)
                .offset(x = 150.dp, y = (-110).dp)
                .background(
                    Brush.radialGradient(
                        listOf(CinematixCyan.copy(alpha = 0.16f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(300.dp)
                .offset(x = (-120).dp, y = 520.dp)
                .background(
                    Brush.radialGradient(
                        listOf(CinematixGradientGreen.copy(alpha = 0.07f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
    }
}

/** الشعار كما هو في التطبيق: «سينما» أبيض و«تيكس» بتدرّج العلامة. */
@Composable
fun AuthWordmark(modifier: Modifier = Modifier, size: TextUnit = 34.sp) {
    val brandFirst = stringResource(R.string.brand_first)
    val brandSecond = stringResource(R.string.brand_second)
    Text(
        text = buildAnnotatedString {
            withStyle(style = SpanStyle(color = Color.White)) { append(brandFirst) }
            withStyle(
                style = SpanStyle(
                    brush = Brush.horizontalGradient(
                        listOf(CinematixCyan, CinematixGradientGreen)
                    )
                )
            ) { append(brandSecond) }
        },
        fontSize = size,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

/** عمود الشاشة: يبدأ من الأعلى، ويتمرّر حين لا يكفي الطول. */
@Composable
fun AuthColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            // لوحة المفاتيح تدفع المحتوى: زر التسجيل أسفل أربعة حقول، وبلا هذا
            // يختفي تحت اللوحة على شاشة 360dp
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

/** ظهور ناعم مرة واحدة عند الدخول إلى الشاشة: 220ms، انزلاق 12dp. */
@Composable
fun AuthEntrance(content: @Composable () -> Unit) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    AnimatedVisibility(
        visible = appeared,
        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 20 }
    ) {
        // AnimatedVisibility يضع أبناءه فوق بعضهم: المحتوى يُغلَّف في عمود
        // واحد، وإلا تراكبت عناصر الشاشة على بعضها عند الظهور
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            content()
        }
    }
}

/** بطاقة زجاجية واحدة تحمل الحقول، فلا تبدو الشاشة استمارة. */
@Composable
fun AuthCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassMorphism(RoundedCornerShape(24.dp), baseAlpha = 0.10f)
            .padding(horizontal = 18.dp, vertical = 20.dp),
        content = content
    )
}

/**
 * حقل واحد لكل الشاشات: بلا خط سفلي، وخلفية شفافة، وحدّ يتلوّن عند التركيز.
 * `isPassword` يضيف زر الإظهار/الإخفاء — كان غائباً في شاشة الدخول.
 */
@Composable
fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    isPassword: Boolean = false,
    isError: Boolean = false,
    followScript: Boolean = false,
    modifier: Modifier = Modifier
) {
    var revealed by remember { mutableStateOf(false) }
    // اتجاه الحقل يتبع ما يُكتب فيه لا اتجاه التطبيق: اسم إنجليزي يُكتب من
    // اليسار داخل واجهة عربية، واسم عربي يُكتب من اليمين. followsScript=false
    // يبقي السلوك القديم (اتجاه التطبيق) لبقية الحقول
    val rtl = followScript && followsRtl(value)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = Color.White.copy(alpha = 0.45f)) },
        singleLine = true,
        isError = isError,
        visualTransformation = if (isPassword && !revealed) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        textStyle = if (followScript) {
            LocalTextStyle.current.copy(
                textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
                textAlign = if (rtl) TextAlign.Right else TextAlign.Left
            )
        } else {
            LocalTextStyle.current
        },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { revealed = !revealed }) {
                    Icon(
                        imageVector = if (revealed) CupIcons.VisibilityOff else CupIcons.Visibility,
                        contentDescription = if (revealed) stringResource(R.string.auth_hide_password) else stringResource(R.string.auth_show_password),
                        tint = Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        } else {
            null
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedContainerColor = Color.White.copy(alpha = 0.04f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
            focusedBorderColor = CinematixCyan,
            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
            errorBorderColor = Color(0xFFFF6B6B)
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** الزر الأساسي: كبسولة بتدرّج العلامة، تنضغط قليلاً عند اللمس. */
@Composable
fun AuthPrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(120),
        label = "auth-button-scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .scale(scale)
            .clip(RoundedCornerShape(27.dp))
            .background(
                if (enabled) {
                    Brush.horizontalGradient(listOf(CinematixCyan, CinematixGradientGreen))
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.White.copy(alpha = 0.10f)
                        )
                    )
                }
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.Black,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(text, color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Text(
                text = text,
                color = if (enabled) Color.Black else Color.White.copy(alpha = 0.45f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** خطأ واحد مقروء داخل البطاقة، لا toast ولا رسالة Firebase خام. */
@Composable
fun AuthErrorBanner(message: String?) {
    if (message.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x33FF6B6B))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = CupIcons.ErrorOutline,
            contentDescription = null,
            tint = Color(0xFFFF8A8A),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = message,
            color = Color(0xFFFFC9C9),
            fontSize = 13.sp,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** إجراء هادئ: لا يبدو زراً ثانياً ينافس الأساسي. */
@Composable
fun AuthQuietAction(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = text, color = Color.White.copy(alpha = 0.62f), fontSize = 14.sp)
    }
}

@Composable
fun AuthInlineAction(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = text, color = CinematixCyan, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
