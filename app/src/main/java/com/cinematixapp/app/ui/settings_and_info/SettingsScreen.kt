package com.cinematixapp.app.ui.settings_and_info

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.stringResource
import com.cinematixapp.app.R
import com.cinematixapp.app.util.AppLanguage
import androidx.compose.foundation.layout.width
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinematixapp.app.PreferencesManager
import com.cinematixapp.app.data.CinematixCacheManager
import com.cinematixapp.app.data.ContentDataSource
import com.cinematixapp.app.data.DataSource
import com.cinematixapp.app.data.SiteSettings
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.cinematixapp.app.ui.theme.CinematixCyan
import com.cinematixapp.app.ui.theme.CinematixGradientGreen
import com.cinematixapp.app.utils.PremiumBackgroundGradient
import com.cinematixapp.app.utils.glassMorphism
import coil.imageLoader
import coil.annotation.ExperimentalCoilApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import com.cinematixapp.app.ui.components.CupIcons

class SettingsViewModel : ViewModel() {
    private val repository: ContentDataSource = DataSource.get()
    private var prefs: PreferencesManager? = null
    private var lastSettings: SiteSettings? = null

    private val _isDynamicColorsEnabled = MutableStateFlow(true)
    val isDynamicColorsEnabled: StateFlow<Boolean> = _isDynamicColorsEnabled.asStateFlow()

    private val _cacheSize = MutableStateFlow("0.0 B")
    val cacheSize: StateFlow<String> = _cacheSize.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) {
            updateCacheSize(context)
            return
        }
        // استخدام applicationContext لمنع تسريب الذاكرة
        prefs = PreferencesManager.getInstance(context.applicationContext)

        viewModelScope.launch {
            repository.getSiteSettingsFlow().collect { settings ->
                lastSettings = settings
                updateResolvedState()
            }
        }
        updateCacheSize(context)
    }

    private fun updateCacheSize(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val size = calculateDirSize(context.cacheDir)
            _cacheSize.value = formatFileSize(size)
        }
    }

    private fun calculateDirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0
        var result: Long = 0
        val stack = mutableListOf(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeAt(stack.size - 1)
            val files = current.listFiles()
            if (files != null) {
                for (f in files) {
                    if (f.isDirectory) stack.add(f)
                    else result += f.length()
                }
            }
        }
        return result
    }

    private fun formatFileSize(size: Long): String {
        if (size <= 0) return "0.0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(Locale.US, "%.1f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    private fun updateResolvedState() {
        val remoteEnabled = lastSettings?.appConfig?.enableDynamicColors
            ?: lastSettings?.enableDynamicColors ?: true
        val userOverride = prefs?.isDynamicColorsUserOverride() ?: false
        val localEnabled = prefs?.isDynamicColorsEnabled() ?: true

        // Priority: User Preference > Admin Panel > Default
        _isDynamicColorsEnabled.value = if (userOverride) localEnabled else remoteEnabled
    }

    fun toggleDynamicColors(enabled: Boolean) {
        prefs?.setDynamicColorsEnabledByUser(enabled)
        _isDynamicColorsEnabled.value = enabled
    }

    @OptIn(UnstableApi::class, ExperimentalCoilApi::class)
    suspend fun clearAppCache(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                // 1. إغلاق كاش ExoPlayer بأمان
                CinematixCacheManager.releaseCache()

                // 2. مسح كاش الصور (Coil)
                context.imageLoader.diskCache?.clear()
                context.imageLoader.memoryCache?.clear()

                // 3. مسح كاش البيانات (ContentRepository)
                DataSource.get().clearCache()

                // 4. حذف محتويات المجلد بالكامل
                val success = context.cacheDir?.deleteRecursively() ?: false

                // تحديث الحجم المعروض فوراً
                _cacheSize.value = "0.0 B"
                
                success
            } catch (e: Exception) {
                false
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    var showLanguagePicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val isDynamicEnabled by viewModel.isDynamicColorsEnabled.collectAsState()
    val cacheSize by viewModel.cacheSize.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.init(context)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PremiumBackgroundGradient)
        ) {
            Scaffold(
                topBar = {
                    SettingsTopBar(onBack)
                },
                containerColor = Color.Transparent
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.settings_title),
                        color = Color.White,
                        fontSize = 20.sp, // تكبير الخط قليلاً ليتناسب مع العناوين
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    SettingsSection(title = stringResource(R.string.settings_section_custom)) {
                        SettingsToggleItem(
                            icon = CupIcons.Palette,
                            title = stringResource(R.string.settings_dynamic_colors),
                            description = stringResource(R.string.settings_dynamic_desc),
                            checked = isDynamicEnabled,
                            onCheckedChange = { viewModel.toggleDynamicColors(it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    SettingsSection(title = stringResource(R.string.settings_language_section)) {
                        SettingsItem(
                            icon = CupIcons.Language,
                            title = stringResource(R.string.settings_language_title),
                            subtitle = AppLanguage.label(context),
                            onClick = { showLanguagePicker = true }
                        )
                    }

                    if (showLanguagePicker) {
                        val current = AppLanguage.effective(context)
                        AlertDialog(
                            onDismissRequest = { showLanguagePicker = false },
                            title = { Text(stringResource(R.string.settings_language_title)) },
                            text = {
                                Column {
                                    listOf(
                                        AppLanguage.ARABIC to "العربية",
                                        AppLanguage.ENGLISH to "English"
                                    ).forEach { (tag, name) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    AppLanguage.set(context, tag)
                                                    showLanguagePicker = false
                                                    // إعادة الإنشاء هي ما يجعل التغيير يظهر فوراً
                                                    // على كل النسخ، لا على 13 وما بعده وحدها
                                                    (context as? android.app.Activity)?.recreate()
                                                }
                                                .padding(vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = current == tag,
                                                onClick = null
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(text = name)
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = {
                                TextButton(onClick = { showLanguagePicker = false }) {
                                    Text(stringResource(R.string.settings_language_cancel))
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // النصان يُحسبان قبل onClick: اللامبدا ليست @Composable،
                    // واستدعاء stringResource داخلها لا يُصرَّف
                    val cacheClearedMsg = stringResource(R.string.settings_cache_cleared)
                    val cacheFailedMsg = stringResource(R.string.settings_cache_failed)
                    SettingsSection(title = stringResource(R.string.settings_section_general)) {
                        SettingsItem(
                            icon = CupIcons.Cached,
                            title = stringResource(R.string.settings_clear_cache),
                            subtitle = cacheSize,
                            onClick = {
                                scope.launch {
                                    val success = viewModel.clearAppCache(context)
                                    if (success) {
                                        Toast.makeText(context, cacheClearedMsg, Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, cacheFailedMsg, Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsTopBar(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(style = SpanStyle(color = Color.White)) {
                    append("سينما")
                }
                withStyle(
                    style = SpanStyle(
                        brush = Brush.horizontalGradient(
                            colors = listOf(CinematixCyan, CinematixGradientGreen)
                        )
                    )
                ) {
                    append("تيكس")
                }
            },
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.Center)
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Icon(
                imageVector = CupIcons.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassMorphism(RoundedCornerShape(20.dp), baseAlpha = 0.15f)
        ) {
            content()
        }
    }
}

@Composable
fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 16.dp, horizontal = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsToggleItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 16.dp, horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.95f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = CinematixCyan,
                    checkedTrackColor = CinematixCyan.copy(alpha = 0.5f),
                    uncheckedThumbColor = Color.Gray,
                    uncheckedTrackColor = Color.Gray.copy(alpha = 0.5f)
                )
            )
        }

        // عرض الوصف إن وجد بشكل مدمج وأنيق
        if (description != null) {
            Text(
                text = description,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp,
                fontFamily = com.cinematixapp.app.ui.theme.CairoFontFamily,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 40.dp, top = 4.dp, end = 8.dp)
            )
        }
    }
}