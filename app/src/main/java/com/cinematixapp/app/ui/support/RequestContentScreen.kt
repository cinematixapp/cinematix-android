package com.cinematixapp.app.ui.support

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinematixapp.app.ui.theme.CinematixBackground
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.appLayoutDirection
import com.cinematixapp.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestContentScreen(
    onBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    viewModel: RequestContentViewModel = viewModel(),
) {
    var contentName by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("فيلم") } // "فيلم" or "مسلسل"
    var notes by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }

    val submissionState by viewModel.submissionState.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // داخل لامبدات: النصوص تُقرأ هنا
    val sentToast = stringResource(R.string.request_sent_toast)
    val nameRequiredToast = stringResource(R.string.request_name_required_toast)

    LaunchedEffect(submissionState) {
        when (submissionState) {
            is SubmissionState.Success -> {
                Toast.makeText(context, sentToast, Toast.LENGTH_LONG).show()
                onBack()
                viewModel.resetState()
            }
            is SubmissionState.ProfileRequired -> {
                showProfileDialog = true
                viewModel.resetState()
            }
            is SubmissionState.Error -> {
                val err = submissionState as SubmissionState.Error
                Toast.makeText(
                    context,
                    err.messageArg?.let { context.getString(err.messageRes, it) }
                        ?: context.getString(err.messageRes),
                    Toast.LENGTH_LONG
                ).show()
                viewModel.resetState()
            }
            else -> {}
        }
    }

    if (showProfileDialog) {
        Dialog(onDismissRequest = { showProfileDialog = false }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF1A1D24))
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.15f), Color.Transparent)
                        ),
                        RoundedCornerShape(28.dp)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(150.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 40.dp, y = (-40).dp)
                        .blur(60.dp)
                        .background(CinematixCyan.copy(alpha = 0.15f), CircleShape)
                )

                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(CinematixCyan.copy(alpha = 0.1f))
                            .border(1.dp, CinematixCyan.copy(alpha = 0.3f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CupIcons.Person,
                            contentDescription = null,
                            tint = CinematixCyan,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.request_profile_incomplete_title),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.request_profile_incomplete_body),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                showProfileDialog = false
                                onNavigateToProfile()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan)
                        ) {
                            Text(
                                stringResource(R.string.request_go_to_profile),
                                color = Color.Black,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(
                            onClick = { showProfileDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(R.string.common_cancel),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides appLayoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CinematixBackground)
        ) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.request_title),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                Icon(
                                    CupIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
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
                        .verticalScroll(scrollState) // التمرير للشاشة عند الحاجة
                        .imePadding(), // إزاحة المحتوى للأعلى عند ظهور لوحة المفاتيح
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    // Header Text
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = buildAnnotatedString {
                                append(stringResource(R.string.request_title) + " ")
                                withStyle(
                                    style = SpanStyle(
                                        brush = Brush.linearGradient(
                                            colors = listOf(CinematixCyan, CinematixGradientGreen)
                                        )
                                    )
                                ) {
                                    append(stringResource(R.string.request_unavailable))
                                }
                            },
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.request_subtitle),
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // الرسم من داخل التطبيق، لا من رابط: كان يُجلب من خادم
                    // خارجي فيظهر فراغاً حين يُحجب الرابط أو يتغيّر مساره،
                    // كما حدث مع صور الواجهة الأخرى قبل حزمها
                    Image(
                        painter = painterResource(R.drawable.request_content),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .height(150.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Form Container
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(
                                1.dp,
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f))
                                ),
                                RoundedCornerShape(24.dp)
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Content Name Input
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.request_name_label),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextField(
                                value = contentName,
                                onValueChange = { contentName = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(stringResource(R.string.request_name_placeholder), color = Color.White.copy(alpha = 0.3f), fontSize = 13.sp) },
                                trailingIcon = {
                                    Icon(
                                        CupIcons.Search,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.3f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF252A36),
                                    unfocusedContainerColor = Color(0xFF252A36),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }

                        // Content Type Selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                stringResource(R.string.request_type_label),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TypeSelectButton(
                                    text = stringResource(R.string.request_type_movie),
                                    icon = CupIcons.Movie,
                                    isSelected = selectedType == "فيلم",
                                    onClick = { selectedType = "فيلم" },
                                    modifier = Modifier.weight(1f)
                                )
                                TypeSelectButton(
                                    text = stringResource(R.string.request_type_series),
                                    icon = CupIcons.Tv,
                                    isSelected = selectedType == "مسلسل",
                                    onClick = { selectedType = "مسلسل" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Notes Input (تم تقليل الارتفاع إلى 110.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.request_notes_label),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${notes.length}/300",
                                    color = Color.White.copy(alpha = 0.4f),
                                    fontSize = 12.sp
                                )
                            }

                            TextField(
                                value = notes,
                                onValueChange = { if (it.length <= 300) notes = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp), // تقليل الارتفاع لترك مساحة لزر الإرسال
                                singleLine = false,
                                maxLines = Int.MAX_VALUE, // التمرير الداخلي عند زيادة النص
                                placeholder = {
                                    Text(
                                        stringResource(R.string.request_notes_placeholder),
                                        color = Color.White.copy(alpha = 0.3f),
                                        fontSize = 13.sp
                                    )
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF252A36),
                                    unfocusedContainerColor = Color(0xFF252A36),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Submit Button (سيكون الآن ظاهرًا بوضوح دون تمرير)
                    Button(
                        onClick = {
                            if (contentName.isBlank()) {
                                Toast.makeText(context, nameRequiredToast, Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.checkProfileAndSubmit(contentName, selectedType, notes)
                            }
                        },
                        enabled = submissionState !is SubmissionState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(CinematixGradientGreen, Color(0xFF00A7F8), Color(0xFF0066FF))
                                )
                            ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            disabledContainerColor = Color.Gray.copy(alpha = 0.3f)
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (submissionState is SubmissionState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    stringResource(R.string.request_submit),
                                    color = Color.Black,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    CupIcons.Send,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Footer
                    Row(
                        modifier = Modifier.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = CupIcons.VerifiedUser,
                            contentDescription = null,
                            tint = Color(0xFF00FFB0).copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.request_footer),
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
fun TypeSelectButton(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF252A36),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) CinematixGradientGreen else Color.Transparent
        ),
        modifier = modifier.height(52.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                color = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.5f),
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}