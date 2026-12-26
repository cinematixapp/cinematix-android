package com.cinematixapp.app.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.cinematixapp.app.ui.auth.AuthGlow
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
 * منتقي «من يشاهد؟»: يعرض ملفات الحساب من النسخة المحلية، فيعمل بلا شبكة،
 * والتبديل كتابة مفتاح واحد لا رحلة إلى Firestore.
 *
 * الشاشة لا تفترض وجود ملف: بلا ملفات تعرض دعوة صريحة لإنشاء الأول، وهو ما
 * طلبه التدقيق — لا حالة يصل إليها المستخدم بلا شاشة.
 */
@Composable
fun ProfilePickerScreen(
    onBack: () -> Unit,
    onSelected: (ViewingProfile) -> Unit = {},
    onCreateRequested: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val repository = remember { ProfileRepository.getInstance() }
    val scope = rememberCoroutineScope()

    var profiles by remember { mutableStateOf(repository.cachedProfiles(prefs)) }
    var activeId by remember { mutableStateOf(repository.activeProfileId(prefs)) }
    var showCreate by remember { mutableStateOf(false) }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var avatarDraft by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }

    // تبديل مؤجَّل: لا يُنفَّذ قبل التحقق من رمز الأبوين عند الخروج من ملف أطفال
    var pendingSwitch by remember { mutableStateOf<ViewingProfile?>(null) }
    var pinError by remember { mutableStateOf("") }

    val activeProfile = profiles.firstOrNull { it.id == activeId }
    // الحدّ يُحرس في ProfileRepository أيضاً؛ هنا لإخفاء الزر وإعادة الرسم فقط
    val canAdd = profiles.size < ProfileRepository.MAX_PROFILES

    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        repository.refresh(context, uid)
        profiles = repository.cachedProfiles(prefs)
        activeId = repository.activeProfileId(prefs)
    }

    fun performSwitch(profile: ViewingProfile) {
        scope.launch {
            repository.switchTo(context, profile.id).fold(
                onSuccess = {
                    activeId = profile.id
                    pendingSwitch = null
                    pinError = ""
                    onSelected(it)
                },
                onFailure = { errorMessage = it.message ?: "تعذّر تبديل الملف" }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PremiumBackgroundGradient)
    ) {
        AuthGlow()
        Column(modifier = Modifier.fillMaxSize()) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "من يشاهد؟",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (profiles.isEmpty()) {
                EmptyProfilesState(
                    modifier = Modifier.weight(1f),
                    onCreate = { showCreate = true }
                )
            } else {
                Text(
                    text = "لكل ملف قائمته ومتابعته ورمز الأبوين الخاص به",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        ProfileTile(
                            profile = profile,
                            isActive = profile.id == activeId,
                            onClick = {
                                if (profile.id != activeId) {
                                    val leavingKids = activeProfile?.isKids == true && !profile.isKids
                                    if (leavingKids && prefs.hasParentalPin()) {
                                        pendingSwitch = profile
                                    } else {
                                        performSwitch(profile)
                                    }
                                }
                            }
                        )
                    }

                    if (canAdd) {
                        item {
                            AddProfileTile(onClick = { showCreate = true })
                        }
                    }
                }

                if (!canAdd) {
                    Text(
                        text = "وصلت للحد الأقصى: ${ProfileRepository.MAX_PROFILES} ملفات لكل حساب",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    )
                }
            }

            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF6B6B),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
        }
    }

    if (showCreate) {
        NewProfileDialog(
            avatarUrl = avatarDraft,
            onDismiss = { showCreate = false },
            onPickAvatar = { showAvatarSheet = true },
            onCreate = { name, isKids ->
                scope.launch {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid
                    repository.create(
                        context = context,
                        uid = uid,
                        name = name,
                        avatarUrl = avatarDraft,
                        gender = "",
                        birthYear = "",
                        birthMonth = "",
                        isKids = isKids
                    ).fold(
                        onSuccess = {
                            profiles = repository.cachedProfiles(prefs)
                            activeId = repository.activeProfileId(prefs)
                            showCreate = false
                            avatarDraft = ""
                            errorMessage = ""
                        },
                        onFailure = { errorMessage = it.message ?: "تعذّر إنشاء الملف" }
                    )
                }
            }
        )
    }

    if (showAvatarSheet) {
        AvatarSelectionSheet(
            selectedUrl = avatarDraft,
            onAvatarSelect = { url ->
                avatarDraft = url
                showAvatarSheet = false
            },
            onDismiss = { showAvatarSheet = false }
        )
    }

    // الخروج من ملف أطفال يحتاج رمز ولي الأمر: الدخول لا يحتاج رمزاً
    pendingSwitch?.let { target ->
        Dialog(
            onDismissRequest = { pendingSwitch = null; pinError = "" },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PremiumBackgroundGradient)
            ) {
                PinEntryScreen(
                    title = "رمز ولي الأمر",
                    subtitle = "أدخل الرمز للخروج من ملف الأطفال إلى «${target.name}»",
                    onBack = { pendingSwitch = null; pinError = "" },
                    onPinComplete = { pin ->
                        if (prefs.verifyParentalPin(pin)) {
                            performSwitch(target)
                        } else {
                            pinError = "رمز خاطئ"
                        }
                    },
                    error = pinError,
                    onDigitInput = { pinError = "" }
                )
            }
        }
    }
}

@Composable
private fun ProfileTile(
    profile: ViewingProfile,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
                .then(
                    if (isActive) Modifier.border(2.dp, CinematixCyan, CircleShape)
                    else Modifier.border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (profile.avatarUrl.isNotEmpty()) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp)
                )
            }

            if (profile.isKids) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF16243D)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "ملف أطفال",
                        tint = CinematixGradientGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = profile.name,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddProfileTile(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "إضافة ملف",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "إضافة ملف",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp
        )
    }
}

@Composable
private fun EmptyProfilesState(modifier: Modifier = Modifier, onCreate: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            tint = CinematixCyan.copy(alpha = 0.5f),
            modifier = Modifier.size(96.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "لا يوجد ملف بعد",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "أنشئ ملفك الأول لتبدأ المشاهدة، وتُحفظ قائمتك ومتابعتك في هذا الملف",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onCreate,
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
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "إنشاء ملف",
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** سطح النوافذ المنبثقة: معتم تماماً، فلا يظهر ما خلفها من خلالها */
private val DialogSurface = Color(0xFF1F2937)

@Composable
private fun NewProfileDialog(
    avatarUrl: String,
    onDismiss: () -> Unit,
    onPickAvatar: () -> Unit,
    onCreate: (name: String, isKids: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isKids by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    // نافذة حقيقية: سطح معتم تماماً، وعرض محدود، والمحتوى يقيس ارتفاعه بنفسه
    // ثم يتمرّر إن تجاوز الشاشة. الشفافية كانت تُظهر نص الشاشة خلفها، والارتفاع
    // غير المحسوب كان يجعل النصوص تتراكب حين يلتف النص العربي على سطرين
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // حجاب خلف البطاقة: النقر عليه يُغلق النافذة كما يتوقع. الهامش حول
            // البطاقة يتركه مكشوفاً للضغط، والبطاقة نفسها تلتقط لمسها فلا تُغلق
            // عند الضغط داخلها
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp)
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(DialogSurface)
                    .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ملف جديد",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable { onPickAvatar() },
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
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onPickAvatar) {
                    Text("اختيار صورة", color = CinematixCyan, fontSize = 13.sp)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(ViewingProfile.MAX_NAME)
                        error = ""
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

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ملف أطفال", color = Color.White, fontSize = 14.sp)
                        Text(
                            "خروجه يحتاج رمز ولي الأمر",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = isKids,
                        onCheckedChange = { isKids = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = CinematixGradientGreen
                        )
                    )
                }

                if (error.isNotEmpty()) {
                    Text(
                        text = error,
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (name.isBlank()) {
                            error = "اكتب اسماً للملف"
                        } else {
                            onCreate(name.trim(), isKids)
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CinematixCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("إنشاء", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) {
                    Text("إلغاء", color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}
