package com.cinematixapp.app.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.util.num
import com.cinematixapp.app.R

@Composable
fun AccountManagementScreen(
    onBackClick: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val context = LocalContext.current
    
    // Load initial data
    LaunchedEffect(Unit) {
        viewModel.loadProfileData(context)
    }
    
    // Bind to ViewModel
    val storedFirstName by viewModel.userName.collectAsState()
    val storedLastName by viewModel.userLastName.collectAsState()
    val storedGender by viewModel.userGender.collectAsState()
    val storedYear by viewModel.userBirthYear.collectAsState()
    val storedMonth by viewModel.userBirthMonth.collectAsState()
    val storedEmail by viewModel.userEmail.collectAsState()

    // Local Edit State
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    // Sync local state when stored data changes (initial load)
    LaunchedEffect(storedFirstName, storedLastName) { 
        firstName = storedFirstName ?: ""
        lastName = storedLastName ?: ""
    }
    LaunchedEffect(storedGender) { gender = storedGender ?: "" }
    LaunchedEffect(storedYear) { year = storedYear ?: "" }
    LaunchedEffect(storedMonth) { month = storedMonth ?: "" }
    LaunchedEffect(storedEmail) { email = storedEmail ?: "" }

    // القيمة المحفوظة تبقى عربية، والتسمية من الموارد
    val genderOptions = listOf(
        "ذكر" to stringResource(R.string.gender_male),
        "أنثى" to stringResource(R.string.gender_female)
    )
    val monthOptions = listOf(
        "يناير" to stringResource(R.string.month_january),
        "فبراير" to stringResource(R.string.month_february),
        "مارس" to stringResource(R.string.month_march),
        "أبريل" to stringResource(R.string.month_april),
        "مايو" to stringResource(R.string.month_may),
        "يونيو" to stringResource(R.string.month_june),
        "يوليو" to stringResource(R.string.month_july),
        "أغسطس" to stringResource(R.string.month_august),
        "سبتمبر" to stringResource(R.string.month_september),
        "أكتوبر" to stringResource(R.string.month_october),
        "نوفمبر" to stringResource(R.string.month_november),
        "ديسمبر" to stringResource(R.string.month_december)
    )
    val yearOptions = (1990..2024).map { it.toString() }.reversed()

    val hasChanges = firstName != (storedFirstName ?: "") ||
        lastName != (storedLastName ?: "") ||
        gender != (storedGender ?: "") ||
        year != (storedYear ?: "") ||
        month != (storedMonth ?: "") ||
        email != (storedEmail ?: "")

    // نسبة الاكتمال: المستخدم يرى فوراً ما ينقصه بدل أن يكتشفه بالحفظ
    val filledFields = listOf(firstName, lastName, gender, year, month, email).count { it.isNotBlank() }
    val totalFields = 6

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            Scaffold(
                topBar = {
                    AccountManagementTopBar(onBackClick)
                },
                bottomBar = {
                    // زر الحفظ ثابت أسفل الشاشة: كان يتحرك مع التمرير فيضيع
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PremiumBackgroundGradient)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        SaveProfileButton(
                            hasChanges = hasChanges,
                            onClick = {
                                viewModel.saveProfileData(context, firstName, lastName, gender, year, month, email)
                            }
                        )
                    }
                },
                containerColor = Color.Transparent
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.am_title),
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.am_subtitle),
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.am_completion, num(filledFields), num(totalFields)),
                        color = if (filledFields == totalFields) CinematixCyan else Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(filledFields.toFloat() / totalFields)
                                .fillMaxHeight()
                                .background(CinematixCyan)
                        )
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    AmSection(title = stringResource(R.string.am_section_basic)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            EditableProfileInputField(
                                label = stringResource(R.string.am_first_name),
                                value = firstName,
                                onValueChange = { firstName = it },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            EditableProfileInputField(
                                label = stringResource(R.string.am_last_name),
                                value = lastName,
                                onValueChange = { lastName = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        ProfileDropdownField(
                            label = stringResource(R.string.demographics_gender),
                            value = gender,
                            options = genderOptions,
                            onValueChange = { gender = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    AmSection(title = stringResource(R.string.am_section_birth)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            EditableProfileInputField(
                                label = stringResource(R.string.am_birth_year),
                                value = year,
                                onValueChange = { year = it },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            ProfileDropdownField(
                                label = stringResource(R.string.am_birth_month),
                                value = month,
                                options = monthOptions,
                                onValueChange = { month = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    AmSection(title = stringResource(R.string.am_section_contact)) {
                        EditableProfileInputField(
                            label = stringResource(R.string.am_email),
                            value = email,
                            onValueChange = { email = it }
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

/** مجموعة حقول في بطاقة زجاجية واحدة بعنوان، مثل مجموعات صفحة حسابي. */
@Composable
private fun AmSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassMorphism(RoundedCornerShape(18.dp), baseAlpha = 0.15f)
                .padding(14.dp)
        ) { content() }
    }
}

@Composable
private fun SaveProfileButton(hasChanges: Boolean, onClick: () -> Unit) {
    val saveButtonBrush = if (hasChanges) {
        Brush.linearGradient(colors = listOf(Color(0xFF007AFF), Color(0xFF00C7FF)))
    } else {
        SolidColor(Color.White.copy(alpha = 0.1f))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                if (hasChanges) {
                    Modifier.glassMorphism(RoundedCornerShape(26.dp), baseAlpha = 0.4f)
                        .background(saveButtonBrush, RoundedCornerShape(26.dp))
                } else {
                    Modifier.background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(26.dp))
                }
            )
            .clickable(enabled = hasChanges) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.am_save),
            color = if (hasChanges) Color.White else Color.White.copy(alpha = 0.5f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun AccountManagementTopBar(onBackClick: () -> Unit) {
    val brandFirst = stringResource(R.string.brand_first)
    val brandSecond = stringResource(R.string.brand_second)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(style = SpanStyle(color = Color.White)) {
                    append(brandFirst)
                }
                withStyle(
                    style = SpanStyle(
                        brush = Brush.horizontalGradient(
                            colors = listOf(CinematixCyan, CinematixGradientGreen)
                        )
                    )
                ) {
                    append(brandSecond)
                }
            },
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.Center)
        )

        IconButton(
            onClick = onBackClick,
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Icon(
                imageVector = CupIcons.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun EditableProfileInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        label = {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = if (readOnly) Color.White.copy(alpha = 0.6f) else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textDirection = androidx.compose.ui.text.style.TextDirection.Content
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp), // Fixed Height for all inputs
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = CinematixCyan,
            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
            focusedLabelColor = CinematixCyan,
            unfocusedLabelColor = Color.White.copy(alpha = 0.5f),
            cursorColor = CinematixCyan,
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.05f)
        )
    )
}

@Composable
fun ReadOnlyProfileInputField(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .glassMorphism(RoundedCornerShape(16.dp), baseAlpha = 0.08f)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun ProfileDropdownField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: value,
            onValueChange = {},
            readOnly = true,
            label = {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textDirection = androidx.compose.ui.text.style.TextDirection.Content
            ),
            trailingIcon = {
                Icon(
                    imageVector = CupIcons.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(22.dp)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp) // Same fixed height
                .clickable { expanded = true },
            enabled = false, // We use Box clickable instead
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = Color.White,
                disabledBorderColor = Color.White.copy(alpha = 0.2f),
                disabledLabelColor = Color.White.copy(alpha = 0.5f),
                disabledContainerColor = Color.White.copy(alpha = 0.05f)
            )
        )

        // Actual clickable overlay
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expanded = true }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(Color(0xFF1B232D))
                .heightIn(max = 250.dp)
        ) {
            options.forEach { (option, optionLabel) ->
                DropdownMenuItem(
                    text = { Text(text = optionLabel, color = Color.White) },
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
