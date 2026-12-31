package com.cinematixapp.app.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import com.cinematixapp.app.ui.components.BundledImage
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.R
import com.cinematixapp.app.util.num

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
    var errorMessage by remember { mutableStateOf("") }
    var errorMessageRes by remember { mutableStateOf<Int?>(null) }
    var errorMessageArg by remember { mutableStateOf<String?>(null) }
    // رُفضت قراءة ملفات الموقع؟ يُقال في سطر، لا يُتظاهر بأن الحساب بلا ملفات
    var siteUnreadable by remember { mutableStateOf(false) }

    // الإدارة من نفس الشاشة: تبديل، وإضافة، وتعديل، وحذف في مكان واحد
    var managing by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ViewingProfile?>(null) }
    var deletingProfile by remember { mutableStateOf<ViewingProfile?>(null) }
    // شريط النجاح الأخضر: يظهر بعد أن ينجح الحذف فعلاً، لا قبله
    var successMessage by remember { mutableStateOf("") }
    LaunchedEffect(successMessage) {
        if (successMessage.isNotEmpty()) {
            delay(2000)
            successMessage = ""
        }
    }

    // تبديل مؤجَّل: لا يُنفَّذ قبل التحقق من رمز الأبوين عند الخروج من ملف أطفال
    var pendingSwitch by remember { mutableStateOf<ViewingProfile?>(null) }
    var pinError by remember { mutableStateOf("") }

    // بوابة رمز ثانية: «إدارة» والحذف كانا زرّين حرّين، فالرمز يحمي تبديل
    // الملف ولا يحمي حذفه ولا إزالة الرمز من داخله. الإجراء المعلَّق يُنفَّذ
    // بعد الرمز فقط، ورمز الملف المستهدف يُقبل أيضاً
    var pinGate by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pinGateTarget by remember { mutableStateOf<String?>(null) }
    var pinGateError by remember { mutableStateOf("") }

    val activeProfile = profiles.firstOrNull { it.id == activeId }
    // الحدّ يُحرس في ProfileRepository أيضاً؛ هنا لإخفاء الزر وإعادة الرسم فقط
    val canAdd = profiles.size < ProfileRepository.MAX_PROFILES

    LaunchedEffect(Unit) {
        val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
        repository.refresh(context, uid)
        profiles = repository.cachedProfiles(prefs)
        activeId = repository.activeProfileId(prefs)
        siteUnreadable = prefs.siteProfilesUnreadableFlow.first()
    }

    // داخل كوروتين: النصوص تُقرأ هنا
    val onlyProfileMsg = stringResource(R.string.pp_only_profile)
    val switchFailedMsg = stringResource(R.string.pp_switch_failed)
    val pinWrongMsg = stringResource(R.string.parental_pin_wrong)
    val deletedMsg = stringResource(R.string.pp_deleted)
    val deleteFailedMsg = stringResource(R.string.pp_delete_failed)

    fun removeProfile(profile: ViewingProfile) {
        scope.launch {
            deletingProfile = null
            errorMessage = ""; errorMessageRes = null
            // الملف الوحيد لا يُحذف: الحساب بلا ملف يعود إلى شاشة لا مخرج منها
            if (profiles.size <= 1) {
                errorMessage = onlyProfileMsg
                return@launch
            }
            val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
            repository.delete(context, uid, profile.id).fold(
                onSuccess = {
                    profiles = repository.cachedProfiles(prefs)
                    activeId = repository.activeProfileId(prefs)
                    successMessage = deletedMsg
                },
                onFailure = {
                    val res = (it as? ProfileRepository.ProfileException)?.messageRes
                    if (res != null) {
                        errorMessage = ""
                        errorMessageRes = res
                        errorMessageArg = (it as? ProfileRepository.ProfileException)?.messageArg
                    } else { errorMessage = it.message ?: deleteFailedMsg; errorMessageRes = null; errorMessageArg = null }
                }
            )
        }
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
                onFailure = {
                    val res = (it as? ProfileRepository.ProfileException)?.messageRes
                    if (res != null) {
                        errorMessage = ""
                        errorMessageRes = res
                        errorMessageArg = (it as? ProfileRepository.ProfileException)?.messageArg
                    } else { errorMessage = it.message ?: switchFailedMsg; errorMessageRes = null; errorMessageArg = null }
                }
            )
        }
    }

    // إنشاء ملف من ملف أطفال مقفول يطلب الرمز أولاً: الإنشاء ينشّط الملف
    // الجديد، فكان هذا طريقاً ثالثاً للخروج من ملف الطفل بلا رمز
    fun requestCreate() {
        val locked = activeProfile?.let { it.isKids && prefs.hasProfileExitPin(it.id) } == true
        if (locked) {
            pinGateTarget = activeProfile?.id
            pinGateError = ""
            pinGate = { showCreate = true }
        } else {
            showCreate = true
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

            // العنوان في الشريط مع سهم الرجوع إلى يمينه، كما في اللقطات
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = CupIcons.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.profile_manage_title),
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                if (profiles.isNotEmpty()) {
                    TextButton(onClick = {
                        if (managing) {
                            managing = false
                        } else if (activeProfile?.isKids == true &&
                            prefs.hasProfileExitPin(activeProfile.id)
                        ) {
                            // الدخول إلى الإدارة من ملف أطفال مقفول يطلب رمزه
                            pinGateTarget = activeProfile.id
                            pinGateError = ""
                            pinGate = { managing = true }
                        } else {
                            managing = true
                        }
                    }) {
                        Text(
                            text = if (managing) stringResource(R.string.pp_done) else stringResource(R.string.pp_manage),
                            color = CinematixCyan,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (siteUnreadable) {
                Text(
                    text = stringResource(R.string.pp_site_unreadable),
                    color = Color(0xFFFFC857),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }

            if (profiles.isEmpty()) {
                EmptyProfilesState(
                    modifier = Modifier.weight(1f),
                    onCreate = { requestCreate() }
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    // الملفات القليلة تتوسّط الشاشة كما في اللقطات، والكثيرة تبدأ
                    // من الأعلى وتُمرَّر عادياً
                    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        ProfileTile(
                            profile = profile,
                            isActive = profile.id == activeId,
                            managing = managing,
                            onClick = {
                                if (managing) {
                                    editingProfile = profile
                                } else if (profile.id != activeId) {
                                    val leavingKids = activeProfile?.isKids == true && !profile.isKids
                                    // رمز ولي الأمر العام أو رمز هذا الملف، أيهما موجود
                                    val gated = prefs.hasParentalPin() ||
                                        (activeProfile != null && prefs.hasProfileExitPin(activeProfile.id))
                                    if (leavingKids && gated) {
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
                            AddProfileTile(onClick = { requestCreate() })
                        }
                    }
                }

                if (!canAdd) {
                    Text(
                        text = stringResource(R.string.pp_limit, num(ProfileRepository.MAX_PROFILES)),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    )
                }
            }

            if (errorMessage.isNotEmpty() || errorMessageRes != null) {
                Text(
                    text = errorMessage.ifBlank {
                        val res = errorMessageRes
                        val arg = errorMessageArg
                        when {
                            res == null -> ""
                            arg == null -> stringResource(res)
                            else -> stringResource(res, arg)
                        }
                    },
                    color = Color(0xFFFF6B6B),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
        }

        // شريط النجاح الأخضر في أسفل الشاشة، كما في اللقطات
        AnimatedVisibility(
            visible = successMessage.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF00C48C))
                    .navigationBarsPadding()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = successMessage,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // إنشاء ملف إضافي: صفحة كاملة كشاهد، الاسم والصورة في مكان واحد.
    // خطوات التفضيل لا تعود هنا: هي للملف الأول عند التسجيل وحده
    if (showCreate) {
        ProfileCreationFlow(
            mode = ProfileFlowMode.AddProfile,
            onCancel = { showCreate = false },
            onDone = {
                showCreate = false
                profiles = repository.cachedProfiles(prefs)
                activeId = repository.activeProfileId(prefs)
                errorMessage = ""; errorMessageRes = null
            }
        )
    }

    // تعديل ملف: نفس شاشة الاسم والصورة، على الملف المختار
    editingProfile?.let { target ->
        ProfileCreationFlow(
            mode = ProfileFlowMode.EditProfile,
            target = target,
            onDeleteRequested = {
                // الحذف من داخل شاشة الملف، والتأكيد في المنتقي لأنه صاحب
                // القائمة والحماية من حذف الملف الوحيد
                editingProfile = null
                deletingProfile = target
            },
            onCancel = { editingProfile = null },
            onDone = {
                editingProfile = null
                profiles = repository.cachedProfiles(prefs)
                activeId = repository.activeProfileId(prefs)
                errorMessage = ""; errorMessageRes = null
            }
        )
    }

    // حذف ملف: تأكيد صريح قبل الكتابة، والملف الوحيد محميّ
    deletingProfile?.let { target ->
        Dialog(
            onDismissRequest = { deletingProfile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF2B2F3A))
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.pp_delete_named, target.name),
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.profile_delete_confirm_body),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { deletingProfile = null }) {
                            Text(
                                text = stringResource(R.string.common_cancel),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(20.dp))
                        TextButton(onClick = {
                            if (prefs.hasProfileExitPin(target.id)) {
                                deletingProfile = null
                                pinGateTarget = target.id
                                pinGateError = ""
                                pinGate = { removeProfile(target) }
                            } else {
                                removeProfile(target)
                            }
                        }) {
                            Text(
                                text = stringResource(R.string.common_delete),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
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
                    title = stringResource(R.string.pp_pin_title),
                    subtitle = stringResource(R.string.pp_pin_subtitle, target.name),
                    onBack = { pendingSwitch = null; pinError = "" },
                    onPinComplete = { pin ->
                        val current = activeProfile
                        val ok = prefs.verifyParentalPin(pin) ||
                            (current != null && prefs.verifyProfileExitPin(current.id, pin))
                        if (ok) {
                            performSwitch(target)
                        } else {
                            pinError = pinWrongMsg
                        }
                    },
                    error = pinError,
                    onDigitInput = { pinError = "" }
                )
            }
        }
    }

    // رمز قبل الإدارة أو الحذف: رمز ولي الأمر العام، أو رمز الملف النشط،
    // أو رمز الملف المستهدف — أيهم أُدخل صحيحاً
    pinGate?.let { action ->
        Dialog(
            onDismissRequest = { pinGate = null; pinGateError = "" },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PremiumBackgroundGradient)
            ) {
                PinEntryScreen(
                    title = stringResource(R.string.pp_pin_title),
                    subtitle = stringResource(R.string.pp_pin_subtitle, activeProfile?.name ?: ""),
                    onBack = { pinGate = null; pinGateError = "" },
                    onPinComplete = { pin ->
                        val target = pinGateTarget
                        val ok = prefs.verifyParentalPin(pin) ||
                            (activeProfile != null && prefs.verifyProfileExitPin(activeProfile.id, pin)) ||
                            (target != null && prefs.verifyProfileExitPin(target, pin))
                        if (ok) {
                            val run = action
                            pinGate = null
                            pinGateTarget = null
                            pinGateError = ""
                            run()
                        } else {
                            pinGateError = pinWrongMsg
                        }
                    },
                    error = pinGateError,
                    onDigitInput = { pinGateError = "" }
                )
            }
        }
    }
}

@Composable
private fun ProfileTile(
    profile: ViewingProfile,
    isActive: Boolean,
    managing: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        // الصندوق الخارجي بلا قصّ: القلم يجلس فوق الدائرة، خارجها. كان
        // داخل الدائرة المقصوصة فظهر مقطوعاً في حافتها
        Box(contentAlignment = Alignment.Center) {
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
                    BundledImage(
                        value = profile.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .graphicsLayer(alpha = if (managing) 0.62f else 1f),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = CupIcons.Person,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(44.dp)
                    )
                }

            }

            // شارة القفل فوق الدائرة لا داخلها: كانت ابناً للصندوق المقصوص
            // فقصّتها الدائرة عند حافتها. تُرسم الآن في الصندوق الخارجي بلا
            // قصّ، مثل القلم تماماً
            if (profile.isKids) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF16243D))
                        .border(2.dp, Color(0xFF0B1220), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CupIcons.Lock,
                        contentDescription = stringResource(R.string.profile_kids_badge),
                        tint = CinematixGradientGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // في الإدارة: قلم فوق الصورة، والصورة باهتة تحته. الضغط يفتح
            // شاشة الملف، والحذف من داخلها
            if (managing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-10).dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(CinematixCyan)
                        .border(2.dp, Color(0xFF0B1220), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CupIcons.Edit,
                        contentDescription = stringResource(R.string.pp_edit_cd),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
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
                .background(Color(0xFF3D4046)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = CupIcons.Add,
                contentDescription = stringResource(R.string.profile_add_title),
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.profile_add_title),
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 15.sp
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
            imageVector = CupIcons.Person,
            contentDescription = null,
            tint = CinematixCyan.copy(alpha = 0.5f),
            modifier = Modifier.size(96.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.pp_empty_title),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.pp_empty_body),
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
                    text = stringResource(R.string.pp_create_profile),
                    color = Color.Black,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
