package com.cinematixapp.app.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.LayoutDirection

/**
 * اتجاه التخطيط يتبع لغة التطبيق، لا العربية دائماً.
 *
 * الشاشات كانت تفرض Rtl فوق الشجرة كلها، فبقي التخطيط من اليمين
 * حتى بعد اختيار الإنجليزية. الاتجاه هنا يُقرأ من إعدادات السياق،
 * وهي التي يبدّلها AppLanguage.wrap بلغة التطبيق.
 */
val appLayoutDirection: LayoutDirection
    @Composable
    @ReadOnlyComposable
    get() = if (LocalConfiguration.current.layoutDirection == 1) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
