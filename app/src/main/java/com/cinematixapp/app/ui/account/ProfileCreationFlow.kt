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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.ui.auth.AuthGlow
import com.cinematixapp.app.ui.auth.AuthPrimaryButton
import com.cinematixapp.app.ui.components.followsRtl
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection

/** من أين جاء المستخدم إلى شاشة إنشاء الملف. */
enum class ProfileFlowMode {
    /** أول حساب جديد: الملف الأساسي + خطوات التفضيل. */
    FirstRun,

    /** ملف إضافي من «من يشاهد؟»: الاسم والصورة فقط، بلا خطوات. */
    AddProfile
}

private enum class CreationStep { Identity, Age, Gender, Series, Films }

private data class GenreOption(val name: String, val imageUrl: String)

/**
 * خطوات إنشاء الملف الشخصي، على طريقة شاهد: صفحة كاملة، صورة كبيرة،
 * اختيار الصورة داخل نفس الصفحة، وخطوات قصيرة بعده.
 *
 * الأساس الذي بُني عليه (تفصيله في ملف التغييرات):
 * - شاهد يصف الملف بأنه كيان مستقل له قائمته ولغته واقتراحاته، ويسمح بخمسة
 *   ملفات (ملفان افتراضيان + ثلاثة إضافيين)، والصورة الرمزية جزء من الملف
 *   لا من الحساب — فالصورة هنا داخل صفحة الإنشاء نفسها، لا في ورقة منفصلة.
 * - صور الملفات هي صور شاهد نفسها (avatar-v3)، ذكر/أنثى، تُعرض في صفّين
 *   أفقيين دائريين، والمختارة لها حلقة سماوية وعلامة صح.
 * - خطوات التفضيل قصيرة كل واحدة سؤال واحد، مع «تخطي» ظاهر: شاهد يسمح
 *   بتجاوز التخصيص ولا يحتجز المستخدم في شاشة لا مخرج منها.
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
    var name by remember { mutableStateOf(initialName.ifBlank { active?.name.orEmpty() }) }
    var avatarUrl by remember {
        mutableStateOf(active?.avatarUrl?.takeIf { it.isNotBlank() } ?: ProfileAvatars.default)
    }
    var isKids by remember { mutableStateOf(active?.isKids ?: false) }
    var gender by remember { mutableStateOf<String?>(null) }
    var ageRange by remember { mutableStateOf<String?>(null) }
    var series by remember { mutableStateOf<Set<String>>(emptySet()) }
    var films by remember { mutableStateOf<Set<String>>(emptySet()) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val personalisation = mode == ProfileFlowMode.FirstRun
    val steps = if (personalisation) {
        listOf(
            CreationStep.Identity,
            CreationStep.Age,
            CreationStep.Gender,
            CreationStep.Series,
            CreationStep.Films
        )
    } else {
        listOf(CreationStep.Identity)
    }
    val stepIndex = steps.indexOf(step)

    fun finish(skipping: Boolean) {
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
            // لا يُكتب من هنا أصلاً: يبقى كما هو في مكانه، وتُحفظ التفضيلات
            // على الجهاز. وملف إضافي من المنتقي يُنشأ دائماً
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

            if (personalisation && !skipping) {
                gender?.let { prefs.saveUserGender(it) }
                ageRange?.let { prefs.saveUserAgeRange(it) }
                prefs.saveSeriesGenres(series.toList())
                prefs.saveFilmGenres(films.toList())
            }
            // التوجيه ينتهي هنا سواء أُكملت الخطوات أو تُخطّيت: لا يُحتجز
            // المستخدم في شاشة إعداد، ويبقى في الحساب صفّ لاستئنافها
            if (!uid.isNullOrEmpty()) repository.markSetupCompleted(uid)

            saving = false
            onDone()
        }
    }

    BackHandler(enabled = true) {
        if (stepIndex > 0) step = steps[stepIndex - 1] else onCancel()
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
                IconButton(onClick = {
                    if (stepIndex > 0) step = steps[stepIndex - 1] else onCancel()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "رجوع",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (personalisation) "إعداد ملفك" else "ملف جديد",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.weight(1f))
                if (personalisation && step != CreationStep.Identity) {
                    TextButton(onClick = { finish(skipping = true) }, enabled = !saving) {
                        Text(
                            text = "تخطي",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 14.sp
                        )
                    }
                }
            }

            if (personalisation) {
                StepProgress(
                    current = stepIndex,
                    total = steps.size,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                )
            }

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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    when (current) {
                        CreationStep.Identity -> IdentityStep(
                            name = name,
                            onNameChange = { name = it; errorMessage = "" },
                            avatarUrl = avatarUrl,
                            onAvatarChange = { avatarUrl = it },
                            isKids = isKids,
                            onKidsChange = { isKids = it },
                            showKidsToggle = true
                        )
                        CreationStep.Age -> ChoiceStep(
                            title = "كم عمرك؟",
                            subtitle = "نقترح عليك ما يناسب عمرك أكثر.",
                            options = ageOptions,
                            selected = ageRange,
                            onSelect = { ageRange = it }
                        )
                        CreationStep.Gender -> ChoiceStep(
                            title = "ما هو جنسك؟",
                            subtitle = "يساعدنا في ترتيب الاقتراحات لك.",
                            options = genderOptions,
                            selected = gender,
                            onSelect = { gender = it }
                        )
                        CreationStep.Series -> GenreStep(
                            title = "أي مسلسلات تميل إليها؟",
                            subtitle = "اختر حتى خمسة، أو تخطَّ هذه الخطوة.",
                            options = seriesGenres,
                            selected = series,
                            onToggle = { series = toggle(series, it, MAX_GENRES) }
                        )
                        CreationStep.Films -> GenreStep(
                            title = "وأي أفلام تحب؟",
                            subtitle = "اختر حتى خمسة، أو تخطَّ هذه الخطوة.",
                            options = filmGenres,
                            selected = films,
                            onToggle = { films = toggle(films, it, MAX_GENRES) }
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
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
                val enabled = !saving && when (step) {
                    CreationStep.Identity -> name.isNotBlank()
                    CreationStep.Age -> ageRange != null
                    CreationStep.Gender -> gender != null
                    else -> true
                }
                AuthPrimaryButton(
                    text = when {
                        step == CreationStep.Identity && !personalisation -> "إنشاء الملف"
                        step == CreationStep.Films -> "ابدأ المشاهدة"
                        else -> "متابعة"
                    },
                    loading = saving,
                    enabled = enabled,
                    onClick = {
                        if (stepIndex == steps.lastIndex) {
                            finish(skipping = false)
                        } else {
                            step = steps[stepIndex + 1]
                        }
                    }
                )
            }
        }
    }
}

private const val MAX_GENRES = 5

private fun toggle(current: Set<String>, value: String, limit: Int): Set<String> =
    when {
        current.contains(value) -> current - value
        current.size < limit -> current + value
        else -> current
    }

private val ageOptions = listOf("أقل من 18", "18-24", "25-34", "35-44", "45+")

private val genderOptions = listOf("ذكر", "أنثى", "أفضل عدم القول")

private fun genre(name: String, id: String) = GenreOption(
    name = name,
    // نفس صور شاهد، بصيغة png: avif لا يُفكّ في مكتبة العرض في التطبيق
    imageUrl = "https://shahid.mbc.net/mediaObject/$id?height=240&width=240&version=1&type=png&q=80"
)

private val seriesGenres = listOf(
    genre("مسلسلات تركية", "982a0f09-8e13-4334-b2c7-10c470667964"),
    genre("مسلسلات مصرية", "7e4265bf-dc72-4d5c-a68c-368bafc388a7"),
    genre("مسلسلات أجنبية", "5c412598-1555-4dec-ab9a-aa6737d3c575"),
    genre("مسلسلات خليجية", "d37f35d3-ac91-473e-a621-55f8ff8b6b67")
)

private val filmGenres = listOf(
    genre("أفلام عربية", "1b602d47-8d03-4891-903d-af20aa5c0fc0"),
    genre("أفلام أجنبية", "07058ba8-5a90-4421-9cca-181ba9a83edf")
)

/** شريط تقدّم رفيع: ما تبقّى يُرى بنظرة، بلا أرقام. */
@Composable
private fun StepProgress(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (index <= current) CinematixCyan
                        else Color.White.copy(alpha = 0.14f)
                    )
            )
        }
    }
}

@Composable
private fun StepHeading(title: String, subtitle: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 24.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(28.dp))
}

@Composable
private fun IdentityStep(
    name: String,
    onNameChange: (String) -> Unit,
    avatarUrl: String,
    onAvatarChange: (String) -> Unit,
    isKids: Boolean,
    onKidsChange: (Boolean) -> Unit,
    showKidsToggle: Boolean
) {
    val rtl = followsRtl(name)

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        StepHeading(
            title = "من يشاهد؟",
            subtitle = "اختر صورة واكتب اسماً. كل ملف له قائمته واقتراحاته."
        )

        Box(contentAlignment = Alignment.BottomEnd) {
            AsyncImage(
                model = ProfileAvatars.displayable(avatarUrl),
                contentDescription = "صورة الملف",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(2.dp, CinematixCyan.copy(alpha = 0.7f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CinematixCyan),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            placeholder = { Text("اسم الملف", color = Color.White.copy(alpha = 0.45f)) },
            singleLine = true,
            // اسم الملف قد يكون عربياً أو إنجليزياً: الاتجاه يتبع ما يُكتب
            textStyle = TextStyle(
                textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
                textAlign = if (rtl) TextAlign.Right else TextAlign.Left,
                color = Color.White
            ),
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = CinematixCyan,
                focusedContainerColor = Color.White.copy(alpha = 0.04f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                focusedBorderColor = CinematixCyan,
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${name.length}/30",
            color = Color.White.copy(alpha = 0.35f),
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = if (rtl) TextAlign.Left else TextAlign.Right
        )

        Spacer(modifier = Modifier.height(20.dp))

        AvatarRow(
            title = "شباب",
            avatars = ProfileAvatars.male,
            selected = avatarUrl,
            onSelect = onAvatarChange
        )
        Spacer(modifier = Modifier.height(16.dp))
        AvatarRow(
            title = "بنات",
            avatars = ProfileAvatars.female,
            selected = avatarUrl,
            onSelect = onAvatarChange
        )

        if (showKidsToggle) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ملف أطفال",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "محتوى آمن، ويُقفل برمز ولي الأمر للخروج منه",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = isKids,
                    onCheckedChange = onKidsChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = CinematixCyan,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                    )
                )
            }
        }
    }
}

@Composable
private fun AvatarRow(
    title: String,
    avatars: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(avatars) { url ->
                val isSelected = ProfileAvatars.displayable(selected) == ProfileAvatars.displayable(url)
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) CinematixCyan else Color.Transparent)
                        .padding(if (isSelected) 3.dp else 0.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(url) }
                ) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color(0xFF1F2937))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceStep(
    title: String,
    subtitle: String,
    options: List<String>,
    selected: String?,
    onSelect: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        StepHeading(title = title, subtitle = subtitle)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { option ->
                val isSelected = selected == option
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = option,
                        color = if (isSelected) Color.Black else Color.White,
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreStep(
    title: String,
    subtitle: String,
    options: List<GenreOption>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        StepHeading(title = title, subtitle = subtitle)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    row.forEach { option ->
                        GenreCard(
                            option = option,
                            isSelected = selected.contains(option.name),
                            onClick = { onToggle(option.name) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun GenreCard(
    option: GenreOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1F2937))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) CinematixCyan else Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = option.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                    )
                )
        )
        Text(
            text = option.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(CinematixCyan),
                contentAlignment = Alignment.Center
            ) {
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
