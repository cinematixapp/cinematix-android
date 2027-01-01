package com.cinematixapp.app.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.cinematixapp.app.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.Content
import com.cinematixapp.app.data.ContentRepository
import coil.compose.AsyncImage
import com.cinematixapp.app.data.ProfileRepository
import com.cinematixapp.app.data.ViewingProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import com.cinematixapp.app.ui.components.BundledImage
import com.cinematixapp.app.ui.components.CinematixPrimaryButton
import com.cinematixapp.app.ui.components.BundledImages
import com.cinematixapp.app.ui.components.followsRtl
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import com.cinematixapp.app.ui.components.CupIcons
import com.cinematixapp.app.util.num

/** من أين جاء المستخدم إلى شاشة إنشاء الملف. */
enum class ProfileFlowMode {
    /** أول حساب جديد: الملف الأساسي + خطوات التفضيل. */
    FirstRun,

    /** ملف إضافي من «من يشاهد؟»: الاسم والصورة فقط، بلا خطوات. */
    AddProfile,

    /** تعديل ملف قائم من الإدارة: الاسم والصورة والنوع، بلا خطوات. */
    EditProfile
}

private enum class CreationStep { Identity, Demographics, Categories, Films }

private data class GenreOption(
    val name: String,
    val imageUrl: String,
    /** معرّف النص المعروض: الاسم العربي يبقى مفتاح الاختيار المحفوظ */
    val labelRes: Int? = null,
    /** ما يُعرض تحت الدائرة. الاسم نفسه يبقى مفتاح الاختيار المحفوظ. */
    val label: String = name
)

// سقف واحد للفئات: ١٠، كما طلبه صاحب الحساب (كان ٦). والنص تحت الشاشة يُشتق من
// هذا الرقم وحده — لا من طول القائمة المعروضة — فلا يتناقض معه كما حدث حين كان
// مكتوباً بيد في اللقطة القديمة (٥ فقط وأمامها ست بطاقات).
private const val MAX_GENRES = 10

// ---------------------------------------------------------------------------
// الألوان والقياسات مأخوذة من لقطات شاهد التي أرسلها صاحب الحساب، بالبكسل:
// الخلفية تدرّج رأسي #162636 ← #172128 ← #1B2F35، حقل الاسم #2F3945 بإطار
// فاتح، الشريحة #2F3849 ونصّها #E6EDFD، المختارة #F7F5F6 ونصّها داكن، الزر
// المعطّل #42546C ونصّه #8797B0، الزر المفعّل أبيض ونصّه #2D3035، النقاط
// الفعّالة بيضاء والخامدة #3E4A58. القياسات: الزر 42dp عرض الشاشة ناقص 32dp،
// الحقل 53dp، الشريحة 30dp بنصف قطر 6dp، الصورة الرمزية 120dp.
// الاستبدالان الوحيدان المصرّح بهما: الشعار (سينماتيكس) والصور (كتالوجنا).
// ---------------------------------------------------------------------------
private val BgTop = Color(0xFF162636)
private val BgMid = Color(0xFF172128)
private val BgBottom = Color(0xFF1B2F35)
private val FieldFill = Color(0xFF2F3945)
private val FieldBorder = Color(0xFFC9D4DE)
private val ChipFill = Color(0xFF2F3849)
private val ChipText = Color(0xFFE6EDFD)
private val ChipSelectedFill = Color(0xFFF7F5F6)
private val ChipSelectedText = Color(0xFF232A33)
private val ButtonDisabledFill = Color(0xFF42546C)
private val ButtonDisabledText = Color(0xFF8797B0)
private val ButtonEnabledText = Color(0xFF2D3035)
private val DotActive = Color(0xFFFFFFFF)
private val DotInactive = Color(0xFF3E4A58)
private val TitleText = Color(0xFFF7FFFF)
// اللقطات المرجعية لشاشة الملف: بطاقات #272B33 بإطار #7C838F رقيق، زر رمادي
// داكن #333947، ونافذة حذف #2B2F3A، وشريط نجاح أخضر #00C48C
private val RefCardFill = Color(0xFF272B33)
private val RefCardBorder = Color(0x667C838F)
private val RefLabelText = Color(0xFFB9C1CC)
private val SlateButtonFill = Color(0xFF333947)
private val SlateButtonFillDisabled = Color(0xFF2B303B)
private val DialogFill = Color(0xFF2B2F3A)
private val SuccessGreen = Color(0xFF00C48C)
private val SubtitleText = Color(0xFFD8E0E8)
private val SkipText = Color(0xFFC8D2DC)

private val FlowBackground = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to BgTop,
        0.55f to BgMid,
        1.0f to BgBottom
    )
)

/** مجموعة الأسماء المختارة تُحفظ كنص في الحزمة: Set ليست نوعاً يحفظه النظام. */
private val StringSetSaver = Saver<Set<String>, ArrayList<String>>(
    save = { ArrayList(it) },
    restore = { it.toSet() }
)

/**
 * خطوات إنشاء الملف الشخصي: نسخة مطابقة لشاشات شاهد التسع التي أرسلها صاحب
 * الحساب — نفس الخطوات، نفس المسافات، نفس الكلمات، نفس شكل الشريحة والنجمة
 * والحلقة البيضاء، ونفس الزر الرمادي ثم الأبيض.
 *
 * الترتيب: الملف (اسم وصورة) ← العمر والجنس والأطفال ← المسلسلات ← الأفلام
 * والبرامج. أربع خطوات، أربع نقاط. واختيار الصورة شاشة مستقلة بخطوة رجوع.
 *
 * الحالة كلها تحت `rememberSaveable`: الدوران أو موت العملية لا يُعيده إلى
 * الخطوة الأولى ولا يُضيّع اختياراته.
 */
@Composable
fun ProfileCreationFlow(
    mode: ProfileFlowMode,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    initialName: String = "",
    target: ViewingProfile? = null,
    // حذف الملف من شاشة التعديل نفسها كما في اللقطات: الشاشة تطلب، والمنتقي
    // ينفّذ الحذف لأنه صاحب القائمة والحماية من حذف الملف الوحيد
    onDeleteRequested: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager.getInstance(context) }
    val repository = remember { ProfileRepository.getInstance() }
    val scope = rememberCoroutineScope()

    // الملف الذي يُعدَّل: هو المطلوب من الإدارة، وإلا النشط كما كان
    // رمز الخروج من ملف طفل: حالة الحوار، ونص الخطأ، وعدّاد يُعيد رسم الصف
    // بعد الضبط أو الإزالة حتى يتغيّر نصه فوراً
    var showExitPin by remember { mutableStateOf(false) }
    // إزالة الرمز تطلب الرمز أولاً: كانت ضغطة واحدة تُزيل الحماية
    var askExitPinToClear by remember { mutableStateOf(false) }
    // داخل lambda لا يمكن نداء stringResource، فتُقرأ هنا
    val exitPinWrongMsg = stringResource(R.string.parental_pin_wrong)
    var exitPinError by remember { mutableStateOf("") }
    var exitPinState by remember { mutableIntStateOf(0) }
    // الملف النشط ملف أطفال مقفول؟ الإنشاء حينها لا ينشّط الملف الجديد:
    // الرمز يُطلب قبل الإدارة، وهذه حماية ثانية لو كانت الشاشة مفتوحة قبلها
    val activeLockedKids = remember(mode) {
        val activeId = repository.activeProfileId(prefs)
        activeId != null && repository.cachedProfiles(prefs).any {
            it.id == activeId && it.isKids && prefs.hasProfileExitPin(it.id)
        }
    }
    val editing = remember(mode, target) {
        if (mode == ProfileFlowMode.EditProfile) target ?: repository.activeProfile(prefs)
        else null
    }
    val active = remember { editing ?: repository.activeProfile(prefs) }

    /**
     * «ملف أطفال» لا يظهر في إنشاء أول ملف لحساب جديد.
     *
     * الرمز يفتح وضعاً مقيّداً، وهذا قرار ولي أمر لا خيار أول خطوة بعد التسجيل.
     * الحكم بعدد الملفات المحفوظة لا بالمسار وحده: الملف الأول دائماً بلا خيار
     * الأطفال، ومن الثاني فصاعداً يظهر — سواء أُنشئ من المنتقي أو من الإدارة.
     */
    val allowKidsProfile = remember(mode) {
        mode != ProfileFlowMode.FirstRun && repository.cachedProfiles(prefs).isNotEmpty()
    }

    val personalisation = mode == ProfileFlowMode.FirstRun
    // ما يُملأ به النموذج: الملف المعدَّل، أو ملف الجهاز في التوجيه الأول.
    // «إضافة ملف» يبدأ فارغاً: كان يُملأ من آخر ملف مستخدم فيظهر اسمه في
    // حقل ملف جديد، ويُقرأ كأن الملف موجود بالفعل
    val prefill = if (personalisation) active else editing
    val steps = remember(personalisation) {
        if (personalisation) {
            // Order as he asked for it: the two taste steps first, then age and gender last.
            // The age step is the one that decides what the rest of the app may show, and it
            // reads better as the closing question than as the first gate.
            listOf(
                CreationStep.Identity,
                CreationStep.Categories,
                CreationStep.Films,
                CreationStep.Demographics
            )
        } else {
            listOf(CreationStep.Identity)
        }
    }

    // ارتفاع شريط الأسفل يُقاس لا يُخمَّن: الشريط يطفو فوق المحتوى، فآخر صف
    // في خطوة الفئات أو الأفلام كان يمرّ تحته ويُغطّى. يُقاس مرة ويُمرَّر
    // حشواً سفلياً إلى حاوية التمرير، فيتوقف المحتوى فوقه.
    var bandHeightPx by remember { mutableIntStateOf(0) }
    val bandInset = with(androidx.compose.ui.platform.LocalDensity.current) {
        bandHeightPx.toDp() + 12.dp
    }

    var stepOrdinal by rememberSaveable { mutableIntStateOf(0) }
    val stepIndex = stepOrdinal.coerceIn(0, steps.lastIndex)
    val step = steps[stepIndex]

    var pickingAvatar by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable {
        mutableStateOf(initialName.ifBlank { prefill?.name.orEmpty() })
    }
    var avatarUrl by rememberSaveable {
        mutableStateOf(prefill?.avatarUrl?.takeIf { it.isNotBlank() } ?: ProfileAvatars.default)
    }
    var isKids by rememberSaveable { mutableStateOf(prefill?.isKids ?: false) }
    // الاختيارات تبدأ من الملف المفتوح، لا فارغة. كانت فارغة، فمن يفتح «تعديل
    // الملف» ليغيّر الاسم فقط كان يحفظ اختيارات فارغة مكان اختياراته — وهذا هو
    // سبب اختفاء favouriteWorks عند التعديل، وهو فقدُ بيانات لا مجرد عرض خاطئ.
    var gender by rememberSaveable { mutableStateOf(prefill?.gender?.takeIf { it.isNotBlank() }) }
    var ageRange by rememberSaveable { mutableStateOf(prefill?.ageRange?.takeIf { it.isNotBlank() }) }
    var hasChildren by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var series by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(prefill?.seriesGenres?.toSet() ?: emptySet())
    }
    var films by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(prefill?.filmGenres?.toSet() ?: emptySet())
    }
    // اختيار الخطوة الرابعة: معرّفات أعمال من الكتالوج، لا أسماء فئات
    var chosenWorks by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(prefill?.favouriteWorks?.toSet() ?: emptySet())
    }
    // الكتالوج كما يقرأه التطبيق: الملصقات العشرون تُبنى منه لا من قائمة ثابتة
    val contentRepository = remember { ContentRepository.getInstance() }
    var catalogue by remember { mutableStateOf<List<Content>>(emptyList()) }
    LaunchedEffect(Unit) {
        contentRepository.getAllActiveContentFlow().collect { result ->
            if (result.data.isNotEmpty()) catalogue = result.data
        }
    }
    // العشرون: الأعمال المطابقة لأكثر اختيارات من الخطوة الثالثة أولاً، ثم
    // الأعلى مشاهدة، فيبقى العدد عشرين دائماً ما دام الكتالوج يحمل عشرين
    val filmWorks20 = remember(catalogue, series, films) {
        pickTwentyWorks(catalogue, series + films)
    }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf("") }
    // معرّف نص الخطأ حين يأتي من الطبقة التي لا تعرف اللغة
    var errorMessageRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var errorMessageArg by rememberSaveable { mutableStateOf<String?>(null) }
    // شريط النجاح الأخضر في أسفل الشاشة: يظهر بعد نجاح الكتابة لا قبلها
    var successMessage by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    // النصوص التي تُقرأ داخل finish(): لامبدا وليست @Composable
    val msgNameTooShort = stringResource(R.string.profile_name_too_short)
    val msgSaveFailed = stringResource(R.string.profile_save_failed)
    val msgSaved = stringResource(R.string.profile_saved_toast)
    val msgCreated = stringResource(R.string.profile_created_toast)

    fun finish() {
        if (saving || successMessage.isNotEmpty()) return
        val trimmed = name.trim()
        // حرف واحد اسمٌ يقبله الموقع ويرفضه التطبيق: ملف «b» كان يُنشأ بلا اعتراض
        if (trimmed.length < ProfileRepository.MIN_NAME) {
            errorMessage = msgNameTooShort
            return
        }
        scope.launch {
            saving = true
            errorMessage = ""; errorMessageRes = null
            var saved = false
            try {
            val uid = com.cinematixapp.app.data.AccountSession.cachedUid()
            val chosenAvatar = avatarUrl.ifBlank { ProfileAvatars.default }
            val chosenGender = gender.orEmpty()
            val chosenAge = ageRange.orEmpty()
            val chosenSeries = series.toList()
            val chosenFilms = films.toList()

            // الملف الأول (بعد التسجيل) يُعدَّل لا يُنشأ ثانياً. وملف الموقع
            // لا يُكتب من هنا: يبقى كما هو في مكانه. وملف إضافي من المنتقي
            // يُنشأ دائماً
            val editsExisting = personalisation && active != null &&
                active.id.isNotEmpty() && !active.isSiteProfile
            val result: Result<Unit> = when {
                // كل حقل تحمله الشاشة يُكتب، لا الاسم والصورة وحدهما: الحفظ هنا
                // يستبدل الصفّ، فما لا يُرسل يُفقد. والقيم تبدأ من الملف نفسه،
                // فمن لم يغيّر شيئاً يحفظ ما كان.
                mode == ProfileFlowMode.EditProfile && editing != null -> repository.update(
                    context,
                    uid,
                    editing.copy(
                        name = trimmed,
                        avatarUrl = chosenAvatar,
                        isKids = isKids,
                        gender = chosenGender.ifEmpty { editing.gender },
                        ageRange = chosenAge,
                        seriesGenres = chosenSeries,
                        filmGenres = chosenFilms,
                        favouriteWorks = chosenWorks.toList()
                    )
                ).map { Unit }

                editsExisting && active != null -> repository.update(
                    context,
                    uid,
                    active.copy(
                        name = trimmed,
                        avatarUrl = chosenAvatar,
                        gender = chosenGender.ifEmpty { active.gender },
                        isKids = isKids,
                        ageRange = chosenAge,
                        seriesGenres = chosenSeries,
                        filmGenres = chosenFilms,
                        favouriteWorks = chosenWorks.toList(),
                    )
                ).map { Unit }

                personalisation && active != null && active.isSiteProfile -> Result.success(Unit)

                else -> repository.create(
                    context = context,
                    uid = uid,
                    name = trimmed,
                    avatarUrl = chosenAvatar,
                    gender = chosenGender,
                    birthYear = "",
                    birthMonth = "",
                    isKids = isKids,
                    activateProfile = !activeLockedKids,
                    ageRange = chosenAge,
                    seriesGenres = chosenSeries,
                    filmGenres = chosenFilms,
                    favouriteWorks = chosenWorks.toList(),
                ).map { Unit }
            }

            if (result.isFailure) {
                val failure = result.exceptionOrNull()
                val failureRes = (failure as? ProfileRepository.ProfileException)?.messageRes
                if (failureRes != null) {
                    errorMessage = ""
                    errorMessageRes = failureRes
                    errorMessageArg = (failure as? ProfileRepository.ProfileException)?.messageArg
                } else {
                    // جملة مكتوبة: نص الاستثناء لا يُعرض على الشاشة
                    errorMessage = msgSaveFailed
                    errorMessageRes = null
                }
                return@launch
            }

            // نسخة محلية أيضاً: الشاشات تقرأ من الجهاز، فلا تنتظر الشبكة
            if (personalisation) {
                if (chosenGender.isNotEmpty()) prefs.saveUserGender(chosenGender)
                if (chosenAge.isNotEmpty()) prefs.saveUserAgeRange(chosenAge)
                hasChildren?.let { prefs.saveHasChildren(it) }
                prefs.saveSeriesGenres(chosenSeries)
                prefs.saveFilmGenres(chosenFilms)
            }
            // التوجيه ينتهي هنا: لا يُحتجز المستخدم في شاشة إعداد، ويبقى في
            // الحساب صفّ «أكمل إعداد ملفك» لمن خرج قبل أن يتمّه. وفشل هذا
            // الختم لا يُحوّل ملفاً أُنشئ فعلاً إلى رسالة خطأ
            if (!uid.isNullOrEmpty()) {
                try {
                    repository.markSetupCompleted(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("ProfileCreationFlow", "setupCompleted not saved: ${e.message}")
                }
            }
            saved = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val caughtRes = (e as? ProfileRepository.ProfileException)?.messageRes
                if (caughtRes != null) {
                    errorMessage = ""
                    errorMessageRes = caughtRes
                    errorMessageArg = (e as? ProfileRepository.ProfileException)?.messageArg
                } else {
                    errorMessage = msgSaveFailed
                    errorMessageRes = null
                }
            } finally {
                // الزر يرجع لحالته في كل الحالات: نجاحاً وفشلاً واستثناءً.
                // بقاؤه معلّقاً بعد نجاح العملية هو ما رآه في اللقطات
                saving = false
            }
            if (saved) {
                successMessage = if (mode == ProfileFlowMode.EditProfile) {
                    msgSaved
                } else {
                    msgCreated
                }
            }
        }
    }

    // الشريط يبقى لحظة ثم تُغلق الشاشة: نجاح الكتابة لا يختفي في ومضة
    // رسالة الخطأ تخصّ الخطوة التي حدثت فيها. كانت rememberSaveable وتُعرض في
    // تذييل كل خطوة، فتبقى بعد الانتقال وتُقرأ كأنها فشل جديد في خطوة لم تُكتب
    // فيها أي كتابة — وهو ما جعل الخطأ يظهر «في الخطوة التي بعد الاسم»
    LaunchedEffect(stepIndex) { errorMessage = ""; errorMessageRes = null }

    LaunchedEffect(successMessage) {
        if (successMessage.isNotEmpty()) {
            delay(1100)
            onDone()
        }
    }

    fun goBack() {
        when {
            pickingAvatar -> pickingAvatar = false
            stepIndex > 0 -> stepOrdinal = stepIndex - 1
            else -> onCancel()
        }
    }

    BackHandler(enabled = true) { goBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(FlowBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            if (personalisation) {
                // الشعار في الوسط، والرجوع في طرف البداية (يمين في العربية)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 4.dp)
                ) {
                    BrandMark(modifier = Modifier.align(Alignment.Center))
                    if (pickingAvatar || stepIndex > 0) {
                        IconButton(
                            onClick = { goBack() },
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(
                                imageVector = CupIcons.ArrowBack,
                                contentDescription = stringResource(R.string.common_back),
                                tint = Color.White
                            )
                        }
                    }
                }
            } else {
                // إضافة أو تعديل: عنوان الشاشة في الشريط مع سهم الرجوع إلى يمينه،
                // كما في اللقطات المرجعية — لا شعار ولا عنوان في وسط الجسم
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { goBack() }) {
                        Icon(
                            imageVector = CupIcons.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (mode == ProfileFlowMode.EditProfile) stringResource(R.string.profile_manage_title) else stringResource(R.string.profile_add_title),
                        color = TitleText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.weight(1f))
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
                        CreationStep.Identity -> if (personalisation) {
                            IdentityStep(
                                bottomInset = bandInset,
                                title = stringResource(R.string.profile_create_title),
                                name = name,
                                onNameChange = { name = it; errorMessage = ""; errorMessageRes = null },
                                nameTooShort = name.isNotBlank() &&
                                    name.trim().length < ProfileRepository.MIN_NAME,
                                avatarUrl = avatarUrl,
                                onPickAvatar = { pickingAvatar = true },
                                isKids = isKids,
                                onKidsChange = { isKids = it }
                            )
                        } else {
                            ReferenceIdentityStep(
                                bottomInset = bandInset,
                                name = name,
                                onNameChange = { name = it; errorMessage = ""; errorMessageRes = null },
                                nameTooShort = name.isNotBlank() &&
                                    name.trim().length < ProfileRepository.MIN_NAME,
                                avatarUrl = avatarUrl,
                                onPickAvatar = { pickingAvatar = true },
                                isKids = isKids,
                                onKidsChange = { isKids = it },
                                allowKids = allowKidsProfile
                            )
                        }
                        CreationStep.Demographics -> DemographicsStep(
                            bottomInset = bandInset,
                            gender = gender,
                            onGender = { gender = it },
                            ageRange = ageRange,
                            onAgeRange = { ageRange = it },
                            hasChildren = hasChildren,
                            onHasChildren = { hasChildren = it }
                        )
                        // خطوة الفئة: كل الفئات في شبكة واحدة، كما كانت قبل
                        // إضافة خطوة البرامج والأفلام. الاختيار يبقى مقسوماً على
                        // الحقلين series و films، والسقف على مجموعهما
                        CreationStep.Categories -> CategoriesGrid(
                            bottomInset = bandInset,
                            seriesOptions = seriesGenres,
                            filmOptions = filmGenres,
                            selected = series + films,
                            onToggle = { name, inSeries ->
                                val chosen = series + films
                                when {
                                    chosen.contains(name) ->
                                        if (inSeries) series = series - name else films = films - name
                                    chosen.size < MAX_GENRES ->
                                        if (inSeries) series = series + name else films = films + name
                                }
                            }
                        )
                        // خطوة البرامج والأفلام: ملصقات بلا نص تحتها. السقف واحد
                        // للمجموعتين معاً كما في الخطوة السابقة، فلا يمكن أن يحمل
                        // الملف ٦ + ٦ والنص يقول ٦
                        CreationStep.Films -> FilmPicksStep(
                            bottomInset = bandInset,
                            works = filmWorks20,
                            selected = chosenWorks,
                            onToggle = { id ->
                                chosenWorks = when {
                                    chosenWorks.contains(id) -> chosenWorks - id
                                    chosenWorks.size < MAX_FILM_PICKS -> chosenWorks + id
                                    else -> chosenWorks
                                }
                            }
                        )
                    }
                }
            }


        }

            if (!pickingAvatar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bandHeightPx = it.height }
                        // A band in the page's own colour behind the controls. The grid used to
                        // run straight under متابعة / تخطي / the dots, and on a busy row of
                        // posters they read as part of the artwork rather than as controls.
                        // The gradient starts transparent so the grid still shows through above
                        // them, and turns solid under them where it has to.
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.30f to BgBottom.copy(alpha = 0.94f),
                                1f to BgBottom
                            )
                        )
                        .padding(horizontal = 16.dp)
                        .padding(top = 24.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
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
                                .padding(bottom = 8.dp)
                        )
                    }

                    if (personalisation) {
                        StepDots(current = stepIndex, total = steps.size)
                        Spacer(modifier = Modifier.height(18.dp))
                    } else {
                        // زر عريض واحد وزر حذف نصّي تحته، كما في اللقطات
                        SlateWideButton(
                            text = if (mode == ProfileFlowMode.EditProfile) stringResource(R.string.profile_save) else stringResource(R.string.profile_create_button),
                            enabled = name.trim().length >= ProfileRepository.MIN_NAME &&
                                !saving && successMessage.isEmpty(),
                            loading = saving,
                            onClick = { finish() }
                        )
                        // رمز الخروج: لملف طفل فقط، واختياري. يُضبط من هنا
                        // ويُطلب فقط عند مغادرة الملف
                        if (mode == ProfileFlowMode.EditProfile && editing?.isKids == true) {
                            Spacer(modifier = Modifier.height(16.dp))
                            // يُقرأ داخل التركيب ومع رمز الحالة: بدونه لا يُعاد رسم
                            // الصف بعد الضبط أو الإزالة، فيبقى نصه على حاله
                            val hasPin = remember(exitPinState, editing.id) {
                                prefs.hasProfileExitPin(editing.id)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !saving && successMessage.isEmpty()) {
                                        if (hasPin) {
                                            askExitPinToClear = true
                                            exitPinError = ""
                                        } else {
                                            showExitPin = true
                                            exitPinError = ""
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = CupIcons.Lock,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        if (hasPin) R.string.profile_exit_pin_clear
                                        else R.string.profile_exit_pin_set
                                    ),
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (mode == ProfileFlowMode.EditProfile && onDeleteRequested != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !saving && successMessage.isEmpty()) {
                                        confirmDelete = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = CupIcons.Delete,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.profile_delete_action),
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 14.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        return@Column
                    }

                    val enabled = !saving && when (step) {
                        CreationStep.Identity ->
                            name.trim().length >= ProfileRepository.MIN_NAME
                        // الشاشة تتيح المتابعة بعد أول اختيار، كما في اللقطات
                        CreationStep.Demographics ->
                            gender != null || ageRange != null || hasChildren != null
                        // خطوة الفئة صارت تشمل فئات الأفلام أيضاً بعد إرجاع الشبكة
                        // الكاملة، فشرط التفعيل هو مجموعهما لا series وحدها
                        CreationStep.Categories -> series.isNotEmpty() || films.isNotEmpty()
                        // من اختار مسلسلات فقط في الخطوة السابقة لا يُحبَس هنا:
                        // البوابة على المجموع، والخطوة اختيارية بعد أول اختيار
                        // الخطوة الرابعة اختيارية: لا شيء محدد سلفاً، ومن لا
                        // يريد شيئاً يمرّ منها بزر المتابعة
                        CreationStep.Films -> true
                    }

                    FlowButton(
                        text = when {
                            mode == ProfileFlowMode.EditProfile -> stringResource(R.string.profile_save)
                            step == CreationStep.Identity && !personalisation -> stringResource(R.string.profile_create_button)
                            step == CreationStep.Demographics -> stringResource(R.string.profile_submit_and_watch)
                            else -> stringResource(R.string.profile_continue)
                        },
                        enabled = enabled,
                        loading = saving,
                        onClick = {
                            if (stepIndex == steps.lastIndex) finish() else stepOrdinal = stepIndex + 1
                        }
                    )

                    if (personalisation && step != CreationStep.Identity) {
                        TextButton(
                            onClick = { finish() },
                            enabled = !saving,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profile_skip_and_watch),
                                color = SkipText,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

        // شريط النجاح: أخضر بعرض الشاشة في أسفلها، كما في اللقطات
        AnimatedVisibility(
            visible = successMessage.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SuccessGreen)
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

    // تأكيد الحذف: نافذة في الوسط، والاسم في السؤال نفسه
    if (askExitPinToClear) {
        val current = editing
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { askExitPinToClear = false; exitPinError = "" },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.cinematixapp.app.utils.PremiumBackgroundGradient)
            ) {
                PinEntryScreen(
                    title = stringResource(R.string.profile_exit_pin_clear),
                    subtitle = stringResource(R.string.pp_pin_title),
                    onBack = { askExitPinToClear = false; exitPinError = "" },
                    onPinComplete = { pin ->
                        // نفس مجموعة البوابات الأخرى: رمز ولي الأمر، أو رمز
                        // الملف النشط، أو رمز هذا الملف
                        val activeId = repository.activeProfileId(prefs)
                        val ok = current != null && (
                            prefs.verifyParentalPin(pin) ||
                                prefs.verifyProfileExitPin(current.id, pin) ||
                                (activeId != null && prefs.verifyProfileExitPin(activeId, pin))
                            )
                        if (ok && current != null) {
                            prefs.clearProfileExitPin(current.id)
                            exitPinState = exitPinState + 1
                            askExitPinToClear = false
                            exitPinError = ""
                        } else {
                            exitPinError = exitPinWrongMsg
                        }
                    },
                    error = exitPinError,
                    onDigitInput = { exitPinError = "" }
                )
            }
        }
    }

    if (showExitPin) {
        val current = editing
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showExitPin = false; exitPinError = "" },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.cinematixapp.app.utils.PremiumBackgroundGradient)
            ) {
                PinEntryScreen(
                    title = stringResource(R.string.profile_exit_pin_set),
                    subtitle = stringResource(R.string.pp_pin_title),
                    onBack = { showExitPin = false; exitPinError = "" },
                    onPinComplete = { pin ->
                        if (current != null && pin.length >= 4) {
                            prefs.saveProfileExitPin(current.id, pin)
                            exitPinState = exitPinState + 1
                            showExitPin = false
                            exitPinError = ""
                        } else {
                            exitPinError = ""
                        }
                    },
                    error = exitPinError,
                    onDigitInput = { exitPinError = "" }
                )
            }
        }
    }

    if (confirmDelete) {
        Dialog(
            onDismissRequest = { confirmDelete = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { confirmDelete = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(DialogFill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { }
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.profile_delete_confirm_title),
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
                        TextButton(onClick = { confirmDelete = false }) {
                            Text(
                                text = stringResource(R.string.common_cancel),
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(20.dp))
                        TextButton(onClick = {
                            confirmDelete = false
                            onDeleteRequested?.invoke()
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
}

/**
 * شاشة الاسم والصورة لملف يُضاف أو يُعدَّل، بشكل اللقطات المرجعية:
 * صورة كبيرة وشارة تعديل في وسطها السفلي، حقل اسم بعنوان عائم، سطر اللغة،
 * مفتاح «حساب أطفال». الزر والحذف والشريط خارج هذا الجسم.
 */
@Composable
private fun ReferenceIdentityStep(
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    name: String,
    onNameChange: (String) -> Unit,
    nameTooShort: Boolean,
    avatarUrl: String,
    onPickAvatar: () -> Unit,
    isKids: Boolean,
    onKidsChange: (Boolean) -> Unit,
    /** خيار «ملف أطفال» يظهر من الملف الثاني فصاعداً فقط */
    allowKids: Boolean = true
) {
    val rtl = followsRtl(name)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = bottomInset)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Box(modifier = Modifier.size(128.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF2A2E36))
            ) {
                BundledImage(
                    value = avatarUrl,
                    contentDescription = stringResource(R.string.profile_avatar_cd),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            // الشارة في وسط أسفل الدائرة، لا في طرفها
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 2.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { onPickAvatar() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CupIcons.Edit,
                    contentDescription = stringResource(R.string.profile_change_avatar),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            label = {
                Text(text = stringResource(R.string.profile_name_label), color = RefLabelText, fontSize = 12.sp)
            },
            singleLine = true,
            // اسم الملف قد يكون عربياً أو إنجليزياً: الاتجاه يتبع ما يُكتب
            textStyle = TextStyle(
                textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr,
                textAlign = if (rtl) TextAlign.Right else TextAlign.Left,
                color = Color.White,
                fontSize = 16.sp
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color.White,
                focusedContainerColor = RefCardFill,
                unfocusedContainerColor = RefCardFill,
                focusedBorderColor = RefCardBorder,
                unfocusedBorderColor = RefCardBorder,
                focusedLabelColor = RefLabelText,
                unfocusedLabelColor = RefLabelText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
        )

        // السبب يُقال تحت الحقل: زر رمادي بلا كلمة يبدو عطلاً لا شرطاً
        if (nameTooShort) {
            Text(
                text = stringResource(R.string.profile_name_too_short),
                color = Color(0xFFFF6B6B),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // سطر اللغة: عرض فقط. لا لغة لكل ملف في التطبيق، والتطبيق عربي
        // بالكامل — فالسطر يُعرض بقيمة اللغة الفعلية ولا يفتح شيئاً
        ReferenceCardRow {
            Text(text = stringResource(R.string.profile_language_label), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.weight(1f))
            Text(text = stringResource(R.string.profile_language_arabic), color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
        }

        if (allowKids) {
            Spacer(modifier = Modifier.height(16.dp))

            ReferenceCardRow(onClick = { onKidsChange(!isKids) }) {
            Text(text = stringResource(R.string.profile_kids_account), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.weight(1f))
            Switch(
                checked = isKids,
                onCheckedChange = onKidsChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = CinematixCyan,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFF3A404B),
                    uncheckedBorderColor = Color.Transparent
                )
            )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

/** سطر داخل بطاقة مستديرة كما في اللقطات: خلفية داكنة وإطار رقيق. */
@Composable
private fun ReferenceCardRow(
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(RefCardFill)
            .border(1.dp, RefCardBorder, RoundedCornerShape(12.dp))
            .then(
                if (onClick != null) {
                    val handler = onClick
                    Modifier.clickable { handler() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * الزر العريض: مفعّلاً هو زر التطبيق الأساسي نفسه — أبيض ونصّ أسود، نفس
 * [CinematixPrimaryButton] بلا نسخة ثانية تفترق عنه — ومعطّلاً حبّة رمادية
 * داكنة. المقاس واحد في الحالتين فلا يقفز الزر لحظة امتلاء الاسم.
 */
@Composable
private fun SlateWideButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    if (enabled && !loading) {
        CinematixPrimaryButton(
            text = text,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth()
        )
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(50.dp))
            .background(if (loading) SlateButtonFill else SlateButtonFillDisabled)
            .clickable(enabled = false, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = text,
                color = Color(0xFF8A90A0),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/** الزر كما في اللقطات: عريض، رمادي معطّل، أبيض مفعّل، ونصّ داكن. */
@Composable
private fun FlowButton(
    text: String,
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(if (enabled) Color.White else ButtonDisabledFill)
            .clickable(enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) ButtonEnabledText else ButtonDisabledText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// القيم المحفوظة والمرسلة إلى الخادم: معرّفات لا نصوص عرض. النص يأتي من الموارد
private const val AGE_UNDER_24 = "23 وأصغر"
private const val AGE_OVER_55 = "55 وأكبر"
private const val GENDER_MALE = "ذكر"
private const val GENDER_FEMALE = "أنثى"
private const val GENDER_UNDISCLOSED = "أفضل عدم القول"

private val ageOptions = listOf(AGE_UNDER_24, "24-34", "35-44", "45-55", AGE_OVER_55)

private val genderOptions = listOf(GENDER_MALE, GENDER_FEMALE, GENDER_UNDISCLOSED)

private fun genre(
    name: String,
    bundled: String,
    label: String? = null,
    labelRes: Int? = null
) = GenreOption(
    name = name,
    // الصورة محزومة في التطبيق لا على خادم شاهد
    imageUrl = BundledImages.token(bundled),
    label = label ?: name,
    labelRes = labelRes
)

/**
 * الفئات المعروضة في خطوة الاختيار، والصورة المحزومة لكل واحدة.
 *
 * الصورة ملصق عمل حقيقي من الكتالوج، لا رسم مصمّم ولا صورة من خادم شاهد: ما يُعرض
 * هنا يجب أن يشبه ما سيراه بعد الاختيار. وبرامج أُزيلت بقراره، والفئات التي
 * محتواها قليل (أفلام تركية ٩، أفلام هوليود ١٠) تبقى لأن المحتوى موجود فعلاً.
 */
private val seriesGenres = listOf(
    genre("مسلسلات تركية", "cat_series_turkish", labelRes = R.string.genre_cat_series_turkish),
    genre("مسلسلات مصرية", "cat_series_egyptian", labelRes = R.string.genre_cat_series_egyptian),
    genre("مسلسلات أجنبية", "cat_series_foreign", labelRes = R.string.genre_cat_series_foreign),
    genre("مسلسلات عربية", "cat_series_arabic", labelRes = R.string.genre_cat_series_arabic),
    genre("مسلسلات خليجية", "cat_series_gulf", labelRes = R.string.genre_cat_series_gulf),
    genre("مسلسلات آسيوية", "cat_series_asian", labelRes = R.string.genre_cat_series_asian),
    genre("مسلسلات أكشن", "cat_series_action", labelRes = R.string.genre_cat_series_action),
    genre("مسلسلات أنيميشن", "cat_series_animation", labelRes = R.string.genre_cat_series_animation)
)

// البرامج والأنواع العامة تُحفظ مع الأفلام لأن الحقل الثاني كان دائماً
// «الأفلام والبرامج»، ولا حقل ثالث في وثيقة الملف
private val filmGenres = listOf(
    genre("أفلام عربية", "catf_arabic", labelRes = R.string.genre_catf_arabic),
    genre("أفلام أجنبية", "catf_foreign", labelRes = R.string.genre_catf_foreign),
    genre("أفلام أنيميشن", "catf_animation", labelRes = R.string.genre_catf_animation),
    // فئة الأفلام الهندية نفسها: الاسم المعروض صار «أفلام بوليوود» بقراره،
    // والمفتاح المحفوظ في الملف بقي «أفلام هوليود» كما هو فلا يفقد محتواه
    genre("أفلام هوليود", "catf_indian", label = "أفلام بوليوود", labelRes = R.string.genre_catf_indian),
    genre("أفلام تركية", "catf_turkish", labelRes = R.string.genre_catf_turkish),
    // القسم والتصنيف موجودان والمحتوى سيُضاف لاحقاً؛ البطاقة تظهر الآن
    // وشاشتها تعرض «لا يوجد محتوى متوفر» بدل صفحة فارغة أو سبينر لا ينتهي
    genre("أفلام آسيوية", "cat_films_asian", labelRes = R.string.genre_cat_films_asian),
    genre("برامج تلفزيونية", "catf_programs", labelRes = R.string.genre_catf_programs),
    genre("دراما", "catf_drama", labelRes = R.string.genre_catf_drama),
    genre("كوميديا", "catf_comedy", labelRes = R.string.genre_catf_comedy),
    genre("عائلي", "catf_family", labelRes = R.string.genre_catf_family),
    genre("مغامرة", "catf_adventure", labelRes = R.string.genre_catf_adventure),
    genre("جريمة", "catf_crime", labelRes = R.string.genre_catf_crime),
    genre("حركة", "catf_action", labelRes = R.string.genre_catf_action),
    genre("رسوم متحركة", "catf_cartoon", labelRes = R.string.genre_catf_cartoon),
    genre("إثارة", "catf_thriller", labelRes = R.string.genre_catf_thriller),
    genre("خيال علمي", "catf_scifi", labelRes = R.string.genre_catf_scifi),
    genre("رومنسية", "catf_romance", labelRes = R.string.genre_catf_romance),
    genre("غموض", "catf_mystery", labelRes = R.string.genre_catf_mystery),
    genre("فانتازيا", "catf_fantasy", labelRes = R.string.genre_catf_fantasy)
)

/** الشعار: نفس كلمة العلامة المستخدمة في شاشة الحساب. */
@Composable
private fun BrandMark(modifier: Modifier = Modifier) {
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
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

/** نقاط التقدّم: نقطة لكل خطوة، الفعّالة بيضاء. */
@Composable
private fun StepDots(current: Int, total: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (index == current) DotActive else DotInactive)
            )
        }
    }
}

@Composable
private fun IdentityStep(
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    title: String,
    name: String,
    onNameChange: (String) -> Unit,
    nameTooShort: Boolean,
    avatarUrl: String,
    onPickAvatar: () -> Unit,
    isKids: Boolean,
    onKidsChange: (Boolean) -> Unit,
    /** خيار «ملف أطفال» يظهر من الملف الثاني فصاعداً فقط */
    allowKids: Boolean = true
) {
    val rtl = followsRtl(name)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomInset)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = title,
            color = TitleText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(26.dp))

        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .border(2.dp, Color.White, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
        ) {
            BundledImage(
                value = avatarUrl,
                contentDescription = stringResource(R.string.profile_avatar_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(0xFF1F2937))
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(onClick = onPickAvatar) {
            Text(
                text = stringResource(R.string.profile_change_avatar),
                color = Color.White,
                fontSize = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            placeholder = {
                Text(
                    stringResource(R.string.profile_name_field_title),
                    color = Color(0xFFA8B2BE),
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
            shape = RoundedCornerShape(6.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color.White,
                focusedContainerColor = FieldFill,
                unfocusedContainerColor = FieldFill,
                focusedBorderColor = FieldBorder,
                unfocusedBorderColor = FieldBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(53.dp)
        )

        // السبب يُقال تحت الحقل لا يُترك للزر المعطّل: زر رمادي بلا كلمة
        // يبدو عطلاً، لا شرطاً
        if (nameTooShort) {
            Text(
                text = stringResource(R.string.profile_name_too_short),
                color = Color(0xFFFF6B6B),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // مفتاح ملف الأطفال: ليس في اللقطات، وبقاؤه ضروري لأن التطبيق يعرف
        // ملفات الأطفال ورمز ولي الأمر، وحذفه كان سيُلغي قدرة قائمة
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(ChipFill)
                .clickable { onKidsChange(!isKids) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.profile_kids_badge),
                    color = ChipText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = stringResource(R.string.profile_kids_desc),
                    color = Color(0xFF9FA9B8),
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (isKids) Color.White else Color.Transparent)
                    .border(
                        1.5.dp,
                        if (isKids) Color.White else Color(0xFF7A8797),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isKids) {
                    Icon(
                        imageVector = CupIcons.Check,
                        contentDescription = null,
                        tint = ChipSelectedText,
                        modifier = Modifier.size(13.dp)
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
            text = stringResource(R.string.profile_pick_avatar_title),
            color = TitleText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                                imageVector = CupIcons.Check,
                                contentDescription = null,
                                tint = ChipSelectedText,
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
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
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
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomInset)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.demographics_title),
            color = TitleText,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.demographics_subtitle),
            color = SubtitleText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(34.dp))

        ChipGroup(
            title = stringResource(R.string.demographics_gender),
            options = genderOptions,
            isSelected = { gender == it },
            onSelect = onGender,
            label = { genderLabel(it) }
        )

        Spacer(modifier = Modifier.height(32.dp))

        ChipGroup(
            title = stringResource(R.string.demographics_age),
            options = ageOptions,
            isSelected = { ageRange == it },
            onSelect = onAgeRange,
            label = { ageLabel(it) }
        )

        Spacer(modifier = Modifier.height(32.dp))

        ChipGroup(
            title = stringResource(R.string.demographics_children_q),
            // معرّفان لا كلمتان: كان الاختيار يُقارن بكلمة «نعم» المعروضة
            options = listOf(CHILD_YES, CHILD_NO),
            isSelected = { option -> hasChildren != null && hasChildren == (option == CHILD_YES) },
            onSelect = { onHasChildren(it == CHILD_YES) },
            label = {
                stringResource(if (it == CHILD_YES) R.string.common_yes else R.string.common_no)
            }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private const val CHILD_YES = "yes"
private const val CHILD_NO = "no"

@Composable
private fun genderLabel(value: String): String = when (value) {
    GENDER_MALE -> stringResource(R.string.gender_male)
    GENDER_FEMALE -> stringResource(R.string.gender_female)
    GENDER_UNDISCLOSED -> stringResource(R.string.gender_undisclosed)
    else -> value
}

@Composable
private fun ageLabel(value: String): String = when (value) {
    AGE_UNDER_24 -> stringResource(R.string.age_under_24)
    AGE_OVER_55 -> stringResource(R.string.age_over_55)
    else -> value
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGroup(
    title: String,
    options: List<String>,
    isSelected: (String) -> Boolean,
    onSelect: (String) -> Unit,
    // الاختيار يبقى معرّفاً (نص عربي محفوظ) والعرض يأتي من الموارد
    label: @Composable (String) -> String = { it }
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = TitleText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp),
            textAlign = TextAlign.Start
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { option ->
                val selected = isSelected(option)
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) ChipSelectedFill else ChipFill)
                        .clickable { onSelect(option) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label(option),
                        color = if (selected) ChipSelectedText else ChipText,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/**
 * كل الفئات في شاشة واحدة، ثلاث دوائر في الصف، كما في شاهد.
 *
 * الترتيب: فئات المسلسلات الست ثم فئات الأفلام الست، فيبقى ترتيب كل مجموعة
 * كما اعتمده. الصورة اسم الملف يدل على الفئة لا على العمل الذي بداخلها، فتبديل
 * صورةٍ لاحقاً ملفٌ مكان ملف بلا أي تغيير في المنطق.
 */
@Composable
private fun CategoriesGrid(
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    seriesOptions: List<GenreOption>,
    filmOptions: List<GenreOption>,
    selected: Set<String>,
    // الحاوية تُمرَّر مع الاسم: كان المستدعي يخمّنها بمقارنة الاسم بقائمة
    // المسلسلات، وذلك يظل صحيحاً فقط ما دام لا يوجد اسم في القائمتين. يوم
    // يتكرر اسم، تصبح بطاقته غير قابلة للاختيار كفيلم. الفتحة نفسها تعرف
    // من أي قائمة جاءت
    onToggle: (String, Boolean) -> Unit
) {
    val options = seriesOptions + filmOptions
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.categories_pick_title),
            color = TitleText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.profile_max_only, num(MAX_GENRES)),
            color = SubtitleText,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(18.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp + bottomInset)
        ) {
            items(options.size) { index ->
                val option = options[index]
                val fromSeries = index < seriesOptions.size
                GenreItem(
                    option = option,
                    isSelected = selected.contains(option.name),
                    circular = true,
                    onClick = { onToggle(option.name, fromSeries) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun GenreItem(
    option: GenreOption,
    isSelected: Boolean,
    circular: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true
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
                .then(if (isSelected) Modifier.border(2.dp, Color.White, shape) else Modifier)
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
                        imageVector = CupIcons.Star,
                        contentDescription = null,
                        tint = ChipSelectedText,
                        modifier = Modifier.size(if (circular) 18.dp else 20.dp)
                    )
                }
            }
        }
        // في خطوة البرامج والأفلام الملصق وحده بلا نص تحته: حالة الاختيار
        // يحملها الإطار الأبيض وعلامة النجمة داخل الصورة
        if (showLabels) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = option.labelRes?.let { stringResource(it) } ?: option.label,
                color = TitleText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ---------------------------------------------------------------------------
// الخطوة الرابعة: عشرون ملصقاً لبرامج وأفلام حقيقية من الكتالوج
// ---------------------------------------------------------------------------

private const val MAX_FILM_PICKS = 10
private const val FILM_GRID_SHOWN = 20

/** تطبيع عربي بسيط: التشكيل والتطويل والألف والياء والتاء المربوطة. */
private fun normaliseAr(raw: String): String {
    val b = StringBuilder()
    for (ch in raw) {
        when (ch) {
            '\u064B', '\u064C', '\u064D', '\u064E', '\u064F', '\u0650', '\u0651', '\u0652', '\u0640' -> {}
            '\u0623', '\u0625', '\u0622' -> b.append('\u0627')
            '\u0649' -> b.append('\u064A')
            '\u0629' -> b.append('\u0647')
            else -> b.append(ch)
        }
    }
    return b.toString().trim().lowercase()
}

private fun workIdOf(content: Content): String = content.id?.toString().orEmpty()

private fun workViewsOf(content: Content): Long = when (val v = content.views) {
    is Number -> v.toLong()
    is String -> v.toDoubleOrNull()?.toLong() ?: 0L
    else -> 0L
}

/**
 * العشرون المعروضة في الخطوة الرابعة: أفلام وبرامج حقيقية لها ملصق، مرتّبة
 * بعدد اختيارات الخطوة الثالثة التي تنطبق عليها (اختياران قبل اختيار)، ثم
 * بالمشاهدات. ما لا ينطبق عليه أي اختيار يُكمل العدد حتى عشرين.
 */
private fun pickTwentyWorks(catalogue: List<Content>, picks: Set<String>): List<Content> {
    val wanted = picks.map { normaliseAr(it) }.filter { it.isNotEmpty() }
    // قريباً لا يدخل العشرين. العمل في نموذج التطبيق لا يحمل نص الحالة: علامته
    // isUpcoming، والمجدول isScheduled، ونص الحالة موجود على الكارت وعلى المواسم
    // فقط، ولهذا يُفحص هنا ما يحمله العمل نفسه
    fun isComingSoon(c: Content): Boolean =
        c.isUpcoming || c.isScheduled == true || c.isScheduled == "true"
    val pool = catalogue.filter { c ->
        val t = c.type.lowercase()
        !isComingSoon(c) &&
            (t == "movie" || t == "program" || t == "film") &&
            c.poster.isNotBlank() && workIdOf(c).isNotEmpty()
    }
    fun score(c: Content): Int {
        if (wanted.isEmpty()) return 0
        val labels = (c.categories + c.genres).map { normaliseAr(it) }.filter { it.isNotEmpty() }
        return wanted.count { w -> labels.any { l -> l == w || l.contains(w) || w.contains(l) } }
    }
    val scored = pool.map { it to score(it) }
    val matched = scored.filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<Content, Int>> { it.second }.thenByDescending { workViewsOf(it.first) })
        .map { it.first }
    val rest = scored.filter { it.second == 0 }
        .sortedByDescending { workViewsOf(it.first) }
        .map { it.first }
    return (matched + rest).distinctBy { workIdOf(it) }.take(FILM_GRID_SHOWN)
}

@Composable
private fun FilmPicksStep(
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
    works: List<Content>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    // يملأ مساحة الخطوة ويتمرّر، والشبكة تمرّ خلف زر المتابعة الذي يطفو فوقها.
    // الحشو السفلي داخل التمرير وحده، حتى يستطيع تمرير آخر صف إلى ما فوق الزر.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 76.dp + bottomInset)
    ) {
        Text(
            text = stringResource(R.string.films_pick_title),
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.profile_max_only, num(MAX_FILM_PICKS)),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(18.dp))
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            works.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { work ->
                        val id = workIdOf(work)
                        val isSelected = selected.contains(id)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.66f)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = Color.White,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onToggle(id) }
                        ) {
                            AsyncImage(
                                model = work.poster,
                                contentDescription = work.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(34.dp)
                                        .background(Color.White, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CupIcons.Star,
                                        contentDescription = null,
                                        tint = Color(0xFF10161F),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}
