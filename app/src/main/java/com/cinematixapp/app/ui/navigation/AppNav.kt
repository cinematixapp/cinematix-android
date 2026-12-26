package com.cinematixapp.app.ui.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.cinematixapp.app.data.Diagnostics

/**
 * طبقة التنقّل: مكان واحد يعرف المسارات الخمسة وقواعد الانتقال بينها.
 *
 * أُعيد بناؤها بعد أن ثبت أن الآلية القديمة تُبقي الوجهة السابقة حيّة:
 * لا انتقالات مخصّصة، ولا `saveState`/`restoreState`، ولا استثناء للرئيسية.
 * كل تاب يُدفع بنفس السطر، فيستحيل أن تحصل وجهة على معاملة لا تحصل عليها
 * أخرى — وهذا ما كسر الرئيسية في cp85 ثم كسر التابات كلها بعده.
 */
object Routes {
    const val HOME = "home"
    const val MOVIES = "movies"
    const val SERIES = "series"
    const val SEARCH = "search"
    const val ACCOUNT = "account"

    /** ترتيب التابات في الشريط. أي مكان آخر يأخذ منه ولا يكتب نصّاً بنفسه. */
    val tabs = listOf(HOME, MOVIES, SERIES, SEARCH, ACCOUNT)
}

/**
 * الانتقال إلى تاب.
 *
 * `popUpTo(start)` بلا حفظ ولا استعادة: الوجهة السابقة تُفكّ فعلاً، والحالة
 * التي يجب أن تبقى تعيش في الـViewModel لا في entry التنقّل. و`launchSingleTop`
 * يمنع دفع نسخة ثانية من التاب المفتوح.
 */
fun NavHostController.navigateTab(route: String) {
    val startRoute = graph.findStartDestination().route
    // تشخيص: كل تنقّل يُقرأ من اللوحة بلا جهاز ولا تخمين
    Diagnostics.note(
        "nav",
        "navigateTab route=$route start=$startRoute current=${currentDestination?.route}"
    )
    // الرئيسية هي startDestination، وهي الحالة الوحيدة التي لا يكفي فيها النمط
    // العام: `popUpTo(start)` ثم `navigate(start)` بـ`launchSingleTop` لا
    // يُنشئ entry جديداً، فلا يصل حدث تنقّل ولا بناء جديد، فتبقى الشاشة التي
    // كانت معروضة.
    //
    // الحلّ هنا ليس بناء entry جديداً، بل فكّ ما فوق الرئيسية: هي دائماً في
    // المكدس لأنها البداية، فـ`popBackStack` إليها يزيل ما فوقها وينفّذ
    // انتقالاً حقيقياً. والفرع الاحتياطي لِما لا يقع عملياً: إن لم تكن في
    // المكدس تُدفع بـlaunchSingleTop. بلا saveState ولا restoreState
    if (route == startRoute) {
        val popped = popBackStack(route, inclusive = false)
        Diagnostics.note(
            "nav",
            "popBackStack($route)=$popped current=${currentDestination?.route}"
        )
        if (!popped) {
            navigate(route) { launchSingleTop = true }
            Diagnostics.note("nav", "fallback navigate($route) current=${currentDestination?.route}")
        }
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = false
        }
        launchSingleTop = true
        restoreState = false
    }
    Diagnostics.note("nav", "navigate($route) current=${currentDestination?.route}")
}

/** مسار التاب إن كان المسار تاباً، وإلا null */
fun tabRouteOf(route: String?): String? =
    if (route != null && route in Routes.tabs) route else null
