package com.cinematixapp.app.ui.navigation

import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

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
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = false
        }
        launchSingleTop = true
        restoreState = false
    }
}

/** مسار التاب إن كان المسار تاباً، وإلا null */
fun tabRouteOf(route: String?): String? =
    if (route != null && route in Routes.tabs) route else null
