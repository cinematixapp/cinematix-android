# cp93 — محاولة الكتالوج لا تموت بفشل DNS واحد، وسبب الفشل يُقرأ على الشاشة

الأساس: cp92 (`d4e7442`). لم يُبنَ هنا ولم يُشغَّل على جهاز.

## ١. ما حدث على الجهاز، بالنصّ

سجلّ المستخدم من النسخة ٨٨:

```
17:25:57.067 [warmup] start
17:25:57.085 [supabase] java.net.UnknownHostException: Unable to resolve host
                        "cexvpyqkhulrlkrcifwh.supabase.co"
17:25:59.205 [payload] index document with parts is incomplete
17:25:59.208 [served] content (0 items)
```

المحاولة أُرسلت ١٨ مللي ثانية بعد الإقلاع، قبل أن تجهز شبكة الجهاز، وفشلت
مرة واحدة، ثم نزل المسار إلى مستمع المجموعة. الفشل العارض كان يُعامل معاملة
الجواب القاطع.

## ٢. التصنيف: عارض أم قاطع

`SourceOutcome` في `ContentRepository.kt`: كل محاولة مصدر تعيد واحدة من ثلاث.

| النتيجة | أمثلة | ما يحدث |
|---|---|---|
| `SERVED` | ٢٠٠ و٦٢٩ بطاقة | يُخدَم الكتالوج |
| `TRANSIENT` | `UnknownHostException`، مهلة، 429، 5xx، جسم غير مفهوم | تراجع ثم إعادة، **ولا نزول إلى مستمع المجموعة** |
| `ABSENT` | 404، 401، `schemaVersion` مختلف، `cardCount` لا يطابق، صف غائب، لا بطاقات | يُنزل إلى المصدر التالي |

`SupabaseCatalogPayload.PayloadException` صار يحمل `transient`، ويُضبط في
مكان رميه: الشبكة و5xx و429 عارضة، و4xx الأخرى ورفض المخطط قاطعة.

`firestoreFailureIsTransient()`: `PERMISSION_DENIED` و`NOT_FOUND` و
`INVALID_ARGUMENT` قاطعة، وما عداها (429 `RESOURCE_EXHAUSTED` والمهل)
عارضة. `readPayloadParts` حين ينقص جزء يُصنَّف عارضاً: الأغلب أنه 429.

## ٣. لا طلب بلا شبكة

`hasNetwork()` من `ConnectivityManager`، وتُفحص قبل كل محاولة. بلا شبكة لا
يُرسل طلب أصلاً: تُسجَّل المحاولة كمتخطّاة ويُنتظر.

## ٤. التراجع

`RETRY_DELAYS_MS` = ١، ٢، ٤، ٨، ١٥، ٣٠، ثم ٦٠ ثانية، بسقف
`RETRY_MAX_ATTEMPTS` = ١٢ (نحو سبع دقائق). بعدها تتوقف المحاولة وتُترك
لل triggers: زر إعادة المحاولة، عودة الشبكة، عودة التطبيق إلى المقدمة.

`startCatalogAttempt(reason)` مصدر واحد لكل محاولة، و`warmUp` و`retryCatalog`
و`setForeground(true)` و`NetworkCallback.onAvailable` كلها تمر منه. كل
محاولة تحمل قفلها الخاص (`CompletableDeferred`) فلا تُكمل محاولة ملغاة قفل
محاولة جديدة.

## ٥. زر إعادة المحاولة وسبب الفشل

الزر كان موجوداً أصلاً: `CatalogLoadFailedState` في الرئيسية وأفلام
ومسلسلات وأطفال ورمضان و«قريباً»، مربوط بـ`catalogFailedFlow()` وبـ
`retryCatalog()`. لم يُضف زر جديد ولم تُمسّ الشاشات؛ الذي أُضيف سطر السبب:

- `Diagnostics.catalogProblem` (StateFlow) تحمل جملة عربية واحدة.
- `CatalogLoadFailed.kt` يعرضها بدل النص العام حين توجد.
- الجمل تُبنى في `catalogProblemFor()`: «لا يوجد اتصال بالإنترنت»، «تعذّر
  الوصول إلى خادم المحتوى — تحقّق من اتصالك بالإنترنت»، «خادم المحتوى مشغول
  الآن»، «حد قراءة فايربيز اليومي مستنفد»، «جدول الكتالوج غير موجود في
  المشروع»، «مفتاح مصدر المحتوى مرفوض».
- تُمسح عند أول خدمة ناجحة.

`markCatalogFailedIfEmpty()`: الشاشة الفارغة تُعلَن فقط عندما لا شيء معروض
ولا نسخة على الجهاز — ومن المحاولة الثانية، لا الأولى، حتى لا تومض رسالة
خطأ ثم يظهر المحتوى بعد ثانية.

## ٦. اللوحة

سطران جديدان: «محاولات الكتالوج» و«المحاولة القادمة: بعد Ns»، وسطر «سبب
التعطّل». ومعها في السجل: `[net]` و`[catalog]` و`[retry]`.

## ٧. التنقّل: `AppNav.kt`

فرع الرئيسية صار:

```kotlin
if (route == startRoute) {
    val popped = popBackStack(route, inclusive = false)
    if (!popped) navigate(route) { launchSingleTop = true }
    return
}
```

الرئيسية هي `startDestination` فهي دائماً في المكدس، و`popBackStack` إليها
يفكّ ما فوقها وينفّذ انتقالاً حقيقياً. بلا `saveState` وبلا `restoreState`.

## ٨. تشخيص التنقّل

- `navigateTab`: المسار المطلوب، و`startRoute` المحلول، والمسار الحالي قبل
  النداء، ثم قيمة `popBackStack` والمسار بعده، ثم `navigate` والمسار بعده.
- شريط التنقّل (`CinematixComponents.kt`): الفتحة التي هبطت عليها اللمسة،
  والتاب، و`matchedIndex` و`matchedSlot`، وهل نُودي `onNavigate`.
- مراقب ٤٠٠ms لرسالة `nav-failed` صار يكتب في `Diagnostics.error` أيضاً، لا
  في `ErrorReporter` وحده.

## ٩. ما جُرِّب فعلاً

- قارئ الحمولة مترجَماً ومشغَّلاً على الصف الحقيقي: ٦٢٩ بطاقة، ١٢٠٠٤٤٦ بايت،
  نحو ٢ ثانية.
- التصنيف: `UnknownHostException` → `transient=true` (هو عطل الجهاز نفسه)،
  جسم فارغ وغير JSON → `transient=true`، ٤٠٤ مشروع خطأ → `false`،
  ٤٠١ مفتاح خطأ → `false`، صفر صفوف → `false`.
- الملفات المعدّلة كلها تُترجم نحوياً بلا خطأ (kotlinc 2.1.10).

## ١٠. ما لم يُعمل

لا تغيير في شكل الشريط ولا في هندسته ولا في أيّ تاب يُعدّ مختاراً. لا تغيير
في بقية قراءات فايربيز (البطل من `settings/pinned`، top10، `home_sections`،
إعدادات الموقع، الملفات الشخصية): ما دام الحد مستنفداً تفشل، وصفوف الكتالوج
وحدها هي التي تصل من سوبابيز.
