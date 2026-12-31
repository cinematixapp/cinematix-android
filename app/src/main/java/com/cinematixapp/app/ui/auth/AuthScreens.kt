package com.cinematixapp.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.num

/**
 * شاشة الدخول. الحقول في بطاقة واحدة، والخطأ داخلها، والإجراءات الثانوية
 * هادئة — فلا تبدو الشاشة استمارة.
 */
@Composable
fun LoginScreen(
    viewModel: AuthViewModel = viewModel(),
    onNavigateToSignup: () -> Unit,
    onLoginSuccess: () -> Unit,
    onBack: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val authState by viewModel.authState.collectAsState()
    val resetMessage by viewModel.resetMessage.collectAsState()
    val context = LocalContext.current

    // خرج الجهاز لأن جلسته أُنهيت من جهاز آخر: يُقال السبب مرة واحدة هنا،
    // بدل أن يجد نفسه على شاشة الدخول بلا تفسير
    var signedOutByRevoke by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        signedOutByRevoke = com.cinematixapp.app.data.SessionRegistry
            .takeSignedOutReason(context)
    }

    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            onLoginSuccess()
            viewModel.resetAuthState()
        }
    }

    AuthBackdrop {
        AuthColumn {
            AuthTopBar(onBack = onBack)

            Spacer(modifier = Modifier.height(24.dp))

            AuthEntrance {
                if (signedOutByRevoke) {
                    Text(
                        text = stringResource(R.string.sessions_signed_out_other),
                        color = Color(0xFFFFB4AB),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                    )
                }
                AuthWordmark(size = 30.sp)

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = stringResource(R.string.auth_welcome_back),
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.auth_login_subtitle),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                AuthCard {
                    AuthField(
                        value = email,
                        onValueChange = { email = it.trim() },
                        placeholder = stringResource(R.string.auth_email),
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = stringResource(R.string.auth_password),
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        isPassword = true
                    )

                    // سطر واحد يمنع الحلقة المفرغة: من دخل بكلمة مرور قبل
                    // الانتقال يقرأ أن كلمته لم تتغيّر، فيجرّب القديمة بدل أن
                    // يظنّ أن حسابه انتهى. يُعرض دائماً، لا مرة واحدة
                    Text(
                        text = stringResource(R.string.auth_password_old_hint),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        AuthInlineAction(
                            text = stringResource(R.string.auth_forgot),
                            onClick = { viewModel.sendPasswordReset(email) }
                        )
                    }

                    // الخطأ أحمر، ورسالة إعادة التعيين ليست خطأً فلا تُعرض حمراء
                    AuthErrorBanner(
                        message = authErrorText(authState)
                    )

                    resetMessage?.let { messageRes ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(messageRes),
                            color = CinematixCyan,
                            fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    AuthPrimaryButton(
                        text = stringResource(R.string.auth_login_button),
                        loading = authState is AuthState.Loading,
                        enabled = authState !is AuthState.Loading &&
                            email.isNotBlank() && password.isNotEmpty(),
                        onClick = {
                            viewModel.clearResetMessage()
                            viewModel.loginUser(context, email, password)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.auth_no_account),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                    AuthInlineAction(text = stringResource(R.string.auth_create_one), onClick = onNavigateToSignup)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * التسجيل: الخطوة الأولى من اثنتين. الحساب يُنشأ هنا، والملف في الخطوة
 * التالية — وإن فشلت الثانية فالحساب قائم وصفّ «أكمل إعداد ملفك» في شاشة
 * الحساب يعيده، فلا يبقى على «1 من 2» بلا مخرج.
 */
@Composable
fun SignupScreen(
    viewModel: AuthViewModel = viewModel(),
    onNavigateToLogin: () -> Unit,
    onSignupSuccess: () -> Unit,
    onBack: () -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val authState by viewModel.authState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(authState) {
        if (authState is AuthState.Success) {
            onSignupSuccess()
            viewModel.resetAuthState()
        }
    }

    // ما يفرضه التطبيق فعلاً: طول لا يقل عن حد Firebase، وتأكيد مطابق.
    // لا نضيف شرطاً لا يفرضه الخادم، ولا نُعلن شرطاً لا نفحصه
    val lengthOk = password.length >= MIN_PASSWORD
    val confirmOk = confirm.isNotEmpty() && confirm == password
    // نفس شرط اسم الملف: حرف واحد لا يصير ملفاً، والتحقق في المستودع كان
    // يُفشل إنشاء الملف الأساسي بعد إنشاء الحساب، فيبقى الحساب بلا ملف
    val firstNameOk = firstName.trim().length >= com.cinematixapp.app.data.ProfileRepository.MIN_NAME
    val canSubmit = firstNameOk && email.isNotBlank() && lengthOk && confirmOk

    AuthBackdrop {
        AuthColumn {
            AuthTopBar(onBack = onBack)

            Spacer(modifier = Modifier.height(8.dp))

            AuthEntrance {
                StepIndicator(step = 1, total = 2)

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.auth_signup_title),
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.auth_signup_subtitle),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                AuthCard {
                    // الاسم حقلان لا حقل واحد: الأول يُكتب به اسم الملف،
                    // والكامل يُحفظ اسم عرض للحساب
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AuthField(
                            value = firstName,
                            onValueChange = { firstName = it; localError = null },
                            placeholder = stringResource(R.string.auth_first_name),
                            imeAction = ImeAction.Next,
                            followScript = true,
                            modifier = Modifier.weight(1f)
                        )
                        AuthField(
                            value = lastName,
                            onValueChange = { lastName = it; localError = null },
                            placeholder = stringResource(R.string.auth_last_name),
                            imeAction = ImeAction.Next,
                            followScript = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthField(
                        value = email,
                        onValueChange = { email = it.trim(); localError = null },
                        placeholder = stringResource(R.string.auth_email),
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthField(
                        value = password,
                        onValueChange = { password = it; localError = null },
                        placeholder = stringResource(R.string.auth_password),
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                        isPassword = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ChecklistRow(
                        checked = lengthOk,
                        text = stringResource(R.string.auth_password_min, num(MIN_PASSWORD))
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthField(
                        value = confirm,
                        onValueChange = { confirm = it; localError = null },
                        placeholder = stringResource(R.string.auth_confirm_password),
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        isPassword = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    ChecklistRow(
                        checked = confirmOk,
                        text = stringResource(R.string.auth_confirm_match)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    AuthErrorBanner(
                        message = localError ?: authErrorText(authState)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // رسائل التحقق تُحسب قبل onClick: اللامبدا ليست @Composable
                    val errFirstName = stringResource(R.string.auth_err_first_name)
                    val errFirstNameShort = stringResource(R.string.auth_err_first_name_short)
                    val errEmail = stringResource(R.string.auth_err_email)
                    val errPasswordShort = stringResource(R.string.auth_err_password_short)
                    val errConfirm = stringResource(R.string.auth_err_confirm)
                    AuthPrimaryButton(
                        text = stringResource(R.string.auth_signup_button),
                        loading = authState is AuthState.Loading,
                        enabled = canSubmit && authState !is AuthState.Loading,
                        onClick = {
                            localError = null
                            when {
                                firstName.isBlank() -> localError = errFirstName
                                !firstNameOk -> localError = errFirstNameShort
                                !email.contains("@") -> localError = errEmail
                                !lengthOk -> localError = errPasswordShort
                                !confirmOk -> localError = errConfirm
                                else -> viewModel.signupUser(
                                    context = context,
                                    firstName = firstName,
                                    lastName = lastName,
                                    email = email,
                                    pass = password
                                )
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.auth_have_account),
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                    AuthInlineAction(text = stringResource(R.string.auth_login_button), onClick = onNavigateToLogin)
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * حد كلمة المرور الذي يفرضه Firebase فعلاً. لا يفرض التطبيق أي شرط إضافي،
 * ولا يُعرض في القائمة شرط لا يفحصه الكود.
 */
private const val MIN_PASSWORD = 6

@Composable
private fun AuthTopBar(onBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth()) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = CupIcons.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun StepIndicator(step: Int, total: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth()
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(width = if (index + 1 == step) 22.dp else 8.dp, height = 8.dp)
                    .background(
                        if (index + 1 == step) CinematixCyan
                        else Color.White.copy(alpha = 0.18f),
                        CircleShape
                    )
            )
        }
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.auth_step_of, num(step), num(total)),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ChecklistRow(checked: Boolean, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(
                    if (checked) CinematixGradientGreen.copy(alpha = 0.25f)
                    else Color.White.copy(alpha = 0.06f),
                    CircleShape
                )
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = text,
            color = if (checked) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.45f),
            fontSize = 12.sp
        )
    }
}

/**
 * نص خطأ المصادقة: الرسالة التقنية كما هي إن وُجدت، وإلا النص من الموارد.
 * الطبقة تحمل المعرّف لأنها لا تعرف لغة التطبيق.
 */
@Composable
private fun authErrorText(state: AuthState?): String? {
    val error = state as? AuthState.Error ?: return null
    if (error.message.isNotBlank()) return error.message
    return error.messageRes?.let { stringResource(it) } ?: ""
}
