package com.cinematixapp.app.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.ui.auth.AuthGlow
import com.cinematixapp.app.ui.auth.AuthPrimaryButton
import com.cinematixapp.app.ui.components.BundledImage
import com.cinematixapp.app.ui.components.BundledImages
import com.cinematixapp.app.ui.components.followsRtl
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/** من أين جاء المستخدم إلى شاشة إنشاء الملف. */
enum class ProfileFlowMode {
    /** أول حساب جديد: الملف الأساسي + خطوات التفضيل. */
    FirstRun,

    /** ملف إضافي من «من يشاهد؟»: الاسم والصورة فقط، بلا خطوات. */
    AddProfile
}

private enum class CreationStep { Identity, Demographics, Series, Films }

private data class GenreOption(val name: String, val imageUrl: String)

private const val MAX_GENRES = 5

/**
 * خطوات إنشاء الملف الشخصي، على شاشات شاهد التي أرسلها صاحب الحساب:
 * صفحة واحدة لكل سؤال، شعار في الأعلى، مساحة فارغة واسعة، نقاط تقدّم، وزر
 * عريض مثبّت في الأسفل، وخطوات التفضيل تحمل «تخطي وابدأ المشاهدة».
 *
 * الترتيب: الملف (اسم وصورة) ← العمر والجنس والأطفال ← المسلسلات ← الأفلام
 * والبرامج. أربع خطوات، أربع نقاط. واختيار الصورة شاشة مستقلة بخطوة رجوع،
 * كما في الشاشة الثانية: شبكة أربعة أعمدة والمختار بحلقة بيضاء وعلامة صح.
 *
 * الألوان ألوان التطبيق (السماوي والتدرّج الأخضر) لا ألوان MBC.
 */
@Composable
fun ProfileCreationFlow(
    mode: ProfileFlowMode,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    initialName: String = ""
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val repository = remember { ProfileRepository.getInstance() }
    val scope = rememberCoroutineScope()

    val active = remember { repository.activeProfile(prefs) }

    var step by remember { mutableStateOf(CreationStep.Identity) }
    var pickingAvatar by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(initialName.ifBlank { active?.name.orEmpty() }) }
    var avatarUrl by remember {
        mutableStateOf(active?.avatarUrl?.takeIf { it.isNotBlank() } ?: ProfileAvatars.default)
    }
    var isKids by remember { mutableStateOf(active?.isKids ?: false) }
    var gender by remember { mutableStateOf<String?>(null) }
    var ageRange by remember { mutableStateOf<String?>(null) }
    var hasChildren by remember { mutableStateOf<Boolean?>(null) }
    var series by remember { mutableStateOf<Set<String>>(emptySet()) }
    var films by remember { mutableStateOf<Set<String>>(emptySet()) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val personalisation = mode == ProfileFlowMode.FirstRun
    val steps = if (personalisation) {
        listOf(
            CreationStep.Identity,
            CreationStep.Demographics,
            CreationStep.Series,
            CreationStep.Films
        )
    } else {
        listOf(CreationStep.Identity)
    }
    val stepIndex = steps.indexOf(step)

    fun finish() {
        if (saving) return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            errorMessage = "اكتب اسماً للملف"
            return
        }
        scope.launch {
            saving = true
            errorMessage = ""
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            val chosenAvatar = avatarUrl.ifBlank { ProfileAvatars.default }
            // الملف الأول (بعد التسجيل) يُعدَّل لا يُنشأ ثانياً. وملف الموقع
            // لا يُكتب من هنا: يبقى كما هو، وتُحفظ التفضيلات على الجهاز.
            // وملف إضافي من المنتقي يُنشأ دائماً
            val editsExisting = personalisation && active != null &&
                active.id.isNotEmpty() && !active.isSiteProfile
            val result: Result<Unit> = when {
                editsExisting && active != null -> repository.update(
                    context,
                    uid,
                    active.copy(
                        name = trimmed,
                        avatarUrl = chosenAvatar,
                        gender = gender ?: active.gender,
                        isKids = isKids
                    )
                ).map { Unit }

                personalisation && active != null && active.isSiteProfile -> Result.success(Unit)

                else -> repository.create(
                    context = context,
                    uid = uid,
                    name = trimmed,
                    avatarUrl = chosenAvatar,
                    gender = gender.orEmpty(),
                    birthYear = "",
                    birthMonth = "",
                    isKids = isKids
                ).map { Unit }
            }

            if (result.isFailure) {
                saving = false
                errorMessage = result.exceptionOrNull()?.message ?: "تعذّر حفظ الملف"
                return@launch
            }

            // ما اختاره يُحفظ حتى لو خرج بـ«تخطي»: لا يضيع اختيار اختاره
            if (personalisation) {
                gender?.let { prefs.saveUserGender(it) }
                ageRange?.let { prefs.saveUserAgeRange(it) }
                hasChildren?.let { prefs.saveHasChildren(it) }
                prefs.saveSeriesGenres(series.toList())
                prefs.saveFilmGenres(films.toList())
            }
            // التوجيه ينتهي هنا: لا يُحتجز المستخدم في شاشة إعداد، ويبقى في
            // الحساب صفّ «أكمل إعداد ملفك» لمن خرج قبل أن يتمّه
            if (!uid.isNullOrEmpty()) repository.markSetupCompleted(uid)

            saving = false
            onDone()
        }
    }

    fun goBack() {
        when {
            pickingAvatar -> pickingAvatar = false
            stepIndex > 0 -> step = steps[stepIndex - 1]
            else -> onCancel()
        }
    }

    BackHandler(enabled = true) { goBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(PremiumBackgroundGradient)
    ) {
        AuthGlow()

        Column(modifier = Modifier.fillMaxSize()) {

            // شريط علوي: الشعار في الوسط، والرجوع في الطرف. شاهد يضع الشعار
            // نفسه في كل شاشات هذه المجموعة
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp)
            ) {
                BrandMark(modifier = Modifier.align(Alignment.Center))
                if (pickingAvatar || stepIndex > 0 || !personalisation) {
                    IconButton(
                        onClick = { goBack() },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = Color.White
                        )
                    }
                }
            }

            if (pickingAvatar) {
                AvatarPickerStep(
                    selected = avatarUrl,
                    onSelect = {
                        avatarUrl = it
                        pickingAvatar = false
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (steps.indexOf(targetState) > steps.indexOf(initialState)) {
                            slideInHorizontally { it } + fadeIn() togetherWith
                                slideOutHorizontally { -it } + fadeOut()
                        } else {
                            slideInHorizontally { -it } + fadeIn() togetherWith
                                slideOutHorizontally { it } + fadeOut()
                        }
                    },
                    label = "profile_step",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { current ->
                    when (current) {
                        CreationStep.Identity -> IdentityStep(
                            name = name,
                            onNameChange = { name = it; errorMessage = "" },
                            avatarUrl = avatarUrl,
                            onPickAvatar = { pickingAvatar = true },
                            isKids = isKids,
                            onKidsChange = { isKids = it }
                        )
                        CreationStep.Demographics -> DemographicsStep(
                            gender = gender,
                            onGender = { gender = it },
                            ageRange = ageRange,
                            onAgeRange = { ageRange = it },
                            hasChildren = hasChildren,
                            onHasChildren = { hasChildren = it }
                        )
                        CreationStep.Series -> GenreStep(
                            title = "اختر الفئة المفضلة لديك",
                            options = seriesGenres,
                            selected = series,
                            circular = true,
                            onToggle = { series = toggle(series, it) }
                        )
                        CreationStep.Films -> GenreStep(
                            title = "اختر البرامج والأفلام المفضلة لديك",
                            options = filmGenres,
                            selected = films,
                            circular = false,
                            onToggle = { films = toggle(films, it) }
                        )
                    }
                }
            }

            if (!pickingAvatar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 8.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (errorMessage.isNotEmpty()) {
                        Text(
                            text = errorMessage,
                            color = Color(0xFFFF6B6B),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        )
                    }

                    if (personalisation) {
                        StepDots(current = stepIndex, total = steps.size)
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    val enabled = !saving && when (step) {
                        CreationStep.Identity -> name.isNotBlank()
                        // الشاشة تتيح المتابعة بعد أول اختيار، كما في اللقطات
                        CreationStep.Demographics ->
                            gender != null || ageRange != null || hasChildren != null
                        CreationStep.Series -> series.isNotEmpty()
                        CreationStep.Films -> films.isNotEmpty()
                    }

                    AuthPrimaryButton(
                        text = when {
                            step == CreationStep.Identity && !personalisation -> "إنشاء الملف"
                            step == CreationStep.Demographics -> "أرسل وابدأ المشاهدة"
                            step == CreationStep.Films -> "متابعة"
                            else -> "متابعة"
                        },
                        loading = saving,
                        enabled = enabled,
                        onClick = {
                            if (stepIndex == steps.lastIndex) finish() else step = steps[stepIndex + 1]
                        }
                    )

                    if (personalisation && step != CreationStep.Identity) {
                        TextButton(
                            onClick = { finish() },
                            enabled = !saving,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = "تخطي وابدأ المشاهدة",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun toggle(current: Set<String>, value: String): Set<String> =
    when {
        current.contains(value) -> current - value
        current.size < MAX_GENRES -> current + value
        else -> current
    }

private val ageOptions = listOf("23 وأصغر", "24-34", "35-44", "45-55", "55 وأكبر")

private val genderOptions = listOf("ذكر", "أنثى", "أفضل عدم القول")

private fun genre(name: String, bundled: String) = GenreOption(
    name = name,
    // الصورة محزومة في التطبيق لا على خادم شاهد
    imageUrl = BundledImages.token(bundled)
)

private val seriesGenres = listOf(
    genre("مسلسلات تركية", "genre_series_turkish"),
    genre("مسلسلات مصرية", "genre_series_egyptian"),
    genre("مسلسلات أجنبية", "genre_series_foreign"),
    genre("مسلسلات خليجية", "genre_series_gulf")
)

private val filmGenres = listOf(
    genre("أفلام عربية", "genre_films_arabic"),
    genre("أفلام أجنبية", "genre_films_foreign"),
    genre("برامج", "discover_programs")
)

/** الشعار: نفس كلمة العلامة المستخدمة في شاشة الحساب. */
@Composable
private fun BrandMark(modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            withStyle(style = SpanStyle(color = Color.White)) { append("سينما") }
            withStyle(
                style = SpanStyle(
                    brush = Brush.horizontalGradient(
                        listOf(CinematixCyan, CinematixGradientGreen)
                    )
                )
            ) { append("تيكس") }
        },
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

/** نقاط التقدّم: نقطة لكل خطوة، والمتحرّكة بلون العلامة. */
@Composable
private fun StepDots(current: Int, total: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == current) 9.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) CinematixCyan
                        else Color.White.copy(alpha = 0.25f)
                    )
            )
        }
    }
}

@Composable
private fun IdentityStep(
    name: String,
    onNameChange: (String) -> Unit,
    avatarUrl: String,
    onPickAvatar: () -> Unit,
    isKids: Boolean,
    onKidsChange: (Boolean) -> Unit
) {
    val rtl = followsRtl(name)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "أنشئ ملف شخصي",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
        ) {
            BundledImage(
                value = avatarUrl,
                contentDescription = "صورة الملف",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF1F2937))
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(onClick = onPickAvatar) {
            Text(
                text = "تغيير صورة الملف الشخصي",
                color = Color.White,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            placeholder = {
                Text(
                    "اسم الملف الشخصي",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 15.sp
                )
            },
            singleLine = true,
            // اسم الملف قد يكون عربياً أو إنجليزياً: الاتجاه يتبع ما يُكتب
            textStyle = TextStyle(
                textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
                textAlign = if (rtl) TextAlign.Right else TextAlign.Left,
                color = Color.White
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = CinematixCyan,
                focusedContainerColor = Color(0xFF1B2839),
                unfocusedContainerColor = Color(0xFF1B2839),
                focusedBorderColor = Color.White.copy(alpha = 0.6f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // مفتاح ملف الأطفال: ليس في لقطات شاهد، وبقاؤه ضروري لأن التطبيق
        // يعرف ملفات الأطفال ورمز ولي الأمر، وحذفه كان سيُلغي قدرة قائمة
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .clickable { onKidsChange(!isKids) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ملف أطفال",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "محتوى آمن، ويُقفل برمز ولي الأمر للخروج منه",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isKids) CinematixCyan else Color.Transparent)
                    .border(
                        1.5.dp,
                        if (isKids) CinematixCyan else Color.White.copy(alpha = 0.35f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isKids) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AvatarPickerStep(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "اختر صورة الملف الشخصي",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(ProfileAvatars.all) { url ->
                val isSelected = url == selected
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.border(2.dp, Color.White, CircleShape)
                            else Modifier
                        )
                        .padding(if (isSelected) 3.dp else 0.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(url) },
                    contentAlignment = Alignment.Center
                ) {
                    BundledImage(
                        value = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF1F2937))
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color(0xFF111827),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DemographicsStep(
    gender: String?,
    onGender: (String) -> Unit,
    ageRange: String?,
    onAgeRange: (String) -> Unit,
    hasChildren: Boolean?,
    onHasChildren: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "متحمسون للتعرف عليك أكثر",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "شاركنا بعض التفاصيل حتى نتمكن من تقديم خدمة مصممة خصيصاً لك",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(36.dp))

        ChipGroup(
            title = "الجنس",
            options = genderOptions,
            isSelected = { gender == it },
            onSelect = onGender
        )

        Spacer(modifier = Modifier.height(32.dp))

        ChipGroup(
            title = "الفئة العمرية",
            options = ageOptions,
            isSelected = { ageRange == it },
            onSelect = onAgeRange
        )

        Spacer(modifier = Modifier.height(32.dp))

        ChipGroup(
            title = "هل لديك أطفال دون سن ال 13؟",
            options = listOf("نعم", "لا"),
            isSelected = { option ->
                hasChildren != null && hasChildren == (option == "نعم")
            },
            onSelect = { onHasChildren(it == "نعم") }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGroup(
    title: String,
    options: List<String>,
    isSelected: (String) -> Boolean,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { option ->
                val selected = isSelected(option)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) Color.White else Color.White.copy(alpha = 0.10f)
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = option,
                        color = if (selected) Color(0xFF111827) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreStep(
    title: String,
    options: List<GenreOption>,
    selected: Set<String>,
    circular: Boolean,
    onToggle: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "الحد الأقصى 5 فقط",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            options.chunked(3).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    row.forEach { option ->
                        GenreItem(
                            option = option,
                            isSelected = selected.contains(option.name),
                            circular = circular,
                            onClick = { onToggle(option.name) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun GenreItem(
    option: GenreOption,
    isSelected: Boolean,
    circular: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = if (circular) CircleShape else RoundedCornerShape(10.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (circular) Modifier.aspectRatio(1f) else Modifier.aspectRatio(0.66f))
                .clip(shape)
                .then(
                    if (isSelected) Modifier.border(2.dp, Color.White, shape) else Modifier
                )
                .padding(if (isSelected) 3.dp else 0.dp)
                .clip(shape)
                .background(Color(0xFF1F2937)),
            contentAlignment = Alignment.Center
        ) {
            BundledImage(
                value = option.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(if (circular) 30.dp else 34.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFF111827),
                        modifier = Modifier.size(if (circular) 18.dp else 20.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = option.name,
            color = Color.White,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
