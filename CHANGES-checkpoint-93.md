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

## ١١. تصحيح لاحق: سبب عطل «الرئيسية» الحقيقي — التقاط قديم في `pointerInput`

السبب ليس في `navigateTab` أصلاً: النداء لم يكن يصل إليه.

`CinematixComponents.kt:796` — `.pointerInput(count)`: مفتاحه `count` وهو دائماً ٥،
فكوروتين الإيماءات لا يُعاد تشغيله ويحمل قيم أول تركيب أبداً. أول تركيب دائماً
`currentRoute = "home"`، فيبقى `matchedIndex` الملتقط صفراً طوال عمر العملية.
السطر الذي يقرر النداء كان `if (landedTab != matchedIndex)`، و«الرئيسية» = 0،
فـ`0 != 0` غير صحيح: لا `onNavigate` إطلاقاً. أفلام (1) ومسلسلات (2) تخالف
الصفر، ولهذا كانتا تعملان. `matchedIndexLatest` كان موجوداً لهذا الغرض بالضبط
منذ cp88، لكن السطر كان يقرأ القيمة الملتقطة.

التصحيح، كله في `CinematixComponents.kt` و`MainActivity.kt`:

| الموضع | قبل | بعد |
|---|---|---|
| بعد ٦٨٤ | `matchedIndexLatest` وحده | + `matchedSlotLatest` و`currentRouteLatest` و`onNavigateLatest` |
| ٨١٩ (حارس اللقطة) | `shotRoute != currentRoute` | `shotRoute != currentRouteLatest.value` |
| ٨٥٣ (تسجيل اللقطة) | `shotRoute = currentRoute` | `shotRoute = currentRouteLatest.value` |
| ٩١٦ (تراجع الإلغاء) | `if (matchedSlot >= 0) matchedSlot.toFloat()` | `if (matchedSlotLatest.value >= 0) matchedSlotLatest.value.toFloat()` |
| ٩٣٥-٩٣٧ (سطر التشخيص) | `matchedIndex`/`matchedSlot` | `.value` من الغلافين |
| ٩٣٩ (شرط النداء — العطل) | `if (landedTab != matchedIndex)` | `if (landedTab != matchedIndexLatest.value)` |
| ٩٤١ (النداء) | `onNavigate(...)` | `onNavigateLatest.value(...)` |
| ٩٥٨-٩٥٩ (`fromRoute`) | `matchedIndex` | `matchedIndexLatest.value` |
| ٩٧٦ (رجوع الفقاعة) | `matchedSlot` | `matchedSlotLatest.value` |
| `MainActivity.kt:447` | `noteNavigation(currentRoute, ...)` داخل `LaunchedEffect(navController)` | `currentRouteLatest.value` من غلاف جديد |

`AppNav.kt` لم يُمسّ في هذا التصحيح: فرع `popBackStack` يبقى كما هو، وهو يعمل
بمجرد أن يصل إليه النداء.

لم تُغيَّر الهندسة ولا الإيماءات ولا شكل الاختيار ولا أيّ تاب يُعدّ مختاراً.

## ١٢. الفشل في مستمعات فايربيز لا يُسقط الشاشة بعد اليوم

المراجعة الكاملة لمسار الكتالوج وجدت السبب الباقي: صفوف الرئيسية لا تأتي من
الكتالوج وحده، بل من `combine` بين مستمع فايربيز والكتالوج:

- الصفوف: `getHomeSectionsFlow` (١٤٠٤) — مستمع `home_sections` + الكتالوج.
- البطل: `getHeroContentFlow` (١٩٥٤) — مستمع `settings/pinned` + الكتالوج.
- العشرة: `getTop10Flow` (١٩٩٣) — `settings/site` و`settings/top10` + الكتالوج.

والمستمعان (`addSnapshotListenerFlow` ١٦١٠ و`addDocumentSnapshotListenerFlow`
١٦٦٣) كانا يُغلقان القناة بالخطأ، و`combine` يمرّر الخطأ فيموت التدفق كله.
النتيجة: شاشة بلا صفوف حتى لو كان الكتالوج كاملاً في اليد، وبطل بلا عناصر
رغم أن فرع الاحتياطي (أحدث خمسة من الكتالوج، ١٩٦٢) موجود ولم يكن يُصل إليه.

التصحيح:

| الموضع | ما أُضيف |
|---|---|
| `getHomeSectionsFlow` | `.catch { … emit(DataWithMetadata(emptyList<HomeSection>(), false)) }` |
| `pinnedSettingsFlow` | `.catch { … emit(DataWithMetadata<PinnedDocument?>(null, false)) }` قبل `shareIn` |
| `getTop10Flow` | `.catch` على `siteFlow` و`top10Flow` بالفراغ نفسه |
| المستمعان | `Diagnostics.error("listener", …)` قبل `close(error)`: فشل الأقسام والبطل والعشرة كان غير مرئي في اللوحة تماماً |

بالفراغ، يبني `DEFAULT_SECTIONS_CACHE` خمسة عشر صفاً تلقائياً من الكتالوج،
ويأخذ البطل أحدث خمسة. لم تُمسّ `clearPersistence` في `StorageMaintenance.kt`،
ولا مسار الكتالوج، ولا الواجهة.

قيد معروف: `pinnedSettingsFlow` مشترك بـ`shareIn`، فإذا فشل مرة يبقى على
القيمة الفارغة حتى إعادة تشغيل التطبيق؛ البطل يعرض عندها بديل الكتالوج،
وبعد رجوع الحد يعيد `fetchFreshHomeData` قراءة الوثيقة مباشرة.

## ١٣. خمسة أعطال في مسار الكتالوج، بأدلتها

### أ. أول طلب في كل إقلاع كان يُلغى ويُعاد
`MainActivity` يضيف مراقب دورة الحياة داخل `DisposableEffect`، والمراقب الجديد
يستقبل فوراً حدث الحالة القائمة، فيصل `ON_START` أثناء أول تركيب ويلغي محاولة
`warmUp` ويعيد إرسالها — في أسوأ لحظة جاهزية للشبكة، وهي نفسها سبب فشل DNS
الذي رأيناه. الآن `foreground` لا يُلغي محاولة قائمة؛ الإلغاء لـ`retry` و`network`
وحدهما.

### ب. نسخة الجهاز لم تكن موجودة قط
`ContentModels.kt`: `smartDuration` كانت `by lazy`، فالمترجم يُنشئ حقلاً مخفياً
`smartDuration$delegate`. أثبتها اختبار مترجم على Gson 2.11:
الكتابة تنجح ويُكتب `{"smartDuration$delegate":{"initializer":{},"_value":{}}}`،
والقراءة ترمي `JsonIOException: Interfaces can't be instantiated ... kotlin.Lazy`.
`HomeCatalogCache.read` يمسك الاستثناء ويحذف الملف. أي أن الكاش يُكتب ثم يُحذف
عند أول قراءة، ولم تكن هناك نسخة على الجهاز إطلاقاً. صارت getter عادياً
(`computeSmartDuration()`)، ولا يوجد `by lazy` آخر في النموذج.

### ج. المستمع كان يُربط عند الاستسلام
جامع ينتظر قفل المحاولة كان يستيقظ عند إكماله، فيربط مستمع الـ٦٢٩ ولو كان
المسار مسار استسلام. الآن `payloadAbsent` لا يُضبط إلا على مسار الغياب القاطع،
و`ensureCatalogListener` يربط فقط بعده (أو إن لم تُحاول الحمولة قط)،
و`serveCatalog` يزيل أي مستمع مربوط بعد نجاح الحمولة.

### د. حمولة قديمة كانت تُرفض
العمر وانحراف الساعة لم يعودا سببَي رفض: الحمولة تحمل `stale`، و`serveCatalog`
يضبط `catalogStaleFlow` منها فتتحدث الواجهة. ينطبق على مسارَي سوبابيز وفايربيز.
يُرفض فقط ما لا وقت بناء له أصلاً. مقيس على الصف الحقيقي: ١٠٠ ساعة → تُخدَم
`stale=true`، ساعة في المستقبل → تُخدَم `stale=true`، بلا وقت → تُرفض.

### هـ. الفشل العارض لم يكن يجرّب وثيقة فايربيز
من المحاولة الثالثة، الفشل العارض في سوبابيز يجرّب وثيقة الحمولة في فايربيز
أيضاً — قراءة واحدة لا ٦٢٩ — وإن أعطت غياباً قاطعاً نزل المسار إلى المستمع.

## ١٤. قائمة المراجعة الثانية كاملة

| # | ما تغيّر | الملف والسطر |
|---|---|---|
| ١ | لم أجد عطلاً في `doc.id` بهذه الشجرة. وحّدت الموضعين الهشّين اللذين كانا يقرآن `it.id` داخل `apply` | `ContentRepository.kt:2208` و`2245` |
| ٢ | `smartDuration` getter لا `by lazy` (منع تسلسل `Lazy` في الكاش) | `ContentModels.kt:392` |
| ٣ | العمر وانحراف الساعة لا يرفضان الحمولة، بل `stale` | `SupabaseCatalogPayload.kt` (`parse`) |
| ٤ | بعد ثلاث محاولات عارضة تُجرَّب وثيقة فايربيز | `ContentRepository.kt` (`loadCatalogOnce`) |
| ٥ | `ON_START` لا يُلغي محاولة قائمة | `ContentRepository.kt` (`startCatalogAttempt`) |
| ٦ | انبعاث أولي فوري لتدفقات الأقسام والبطل والعشرة، وسقف ٧٠٠ms لـ`fetchMissingContent` داخل combine | `ContentRepository.kt:1365، 1469، 1504، 2081، 2101، 2108، 2126` |
| ٧ | المراقب يُسلَّح دائماً، ولقطة الكاش تُعرض إن لم يُعرض شيء | `ContentRepository.kt` (`armListenerWatchdog`، `attachContentListener`) |
| ٨ | كروت سوبابيز تدخل `contentMemoryCache` عند الخدمة والتحديث | `ContentRepository.kt:769` و`1099` |
| ٩ | مهلة البداية تنادي `onVideoReady()`، وخطأ المشغل يُعامل كنهاية | `MainActivity.kt:345` و`SplashVideoPlayer` |
| ١٠ | لا كتابة لملفات فارغة | `ProfileRepository.kt:193` |
| ١١ | خيط ثانٍ لتحديث القائمة، والتنزيل على خيطه | `DownloadsRepository.kt` (`refreshExecutor`) |
| ١٢ | مستمع المجموعة لا يُربط إلا بعد غياب قاطع، ويُزال عند النجاح | `ContentRepository.kt` (`payloadAbsent`، `serveCatalog`) |
| ١٣ | `close()` قبل الخروج من callbackFlow فارغ | `ContentRepository.kt:2225` |
| ١٤ | `runCatching` حول `toObject` في ثلاثة مستمعات | `ContentRepository.kt` (حلقات، محتوى مشابه، قائمة المشاهدة) |
| ١٥ | `routeSegment()` يمنع المقاطع الفارغة | `MainActivity.kt:141` و٢٢ موضعاً للنوع و٦ للتصنيف |
| ١٦ | `popUpTo("maintenance")` بدل `popUpTo(0)` | `MainActivity.kt:531` |
| ١٧ | المستمع الفاشل يُزال ويُصفَّر | `ContentRepository.kt:486` |
| ١٨ | سقف ١٠ ثوانٍ لكل كتابة فايربيز | `ContentRepository.kt` (`WRITE_TIMEOUT_MS`) و`FirestoreProfilesDataSource.kt` |
| ١٩ | فشل المستمع ليس قائمة فارغة، ونتائج الكتابة تُفحص، والدمج بدل الاستبدال | `WatchlistSync.kt` |
| ٢٠ | رؤوس HLS تُطابق بالمسار، ومنع نسختين متزامنتين | `DownloadsRepository.kt` (`headersFor`، `exportsInFlight`) |
| ٢١ | `flowOn(Dispatchers.Default)` على تدفقات الكتالوج | `ContentRepository.kt:1350، 1406، 1408` |
| ٢٢ | تدفق الشبكة مثبَّت بـ`remember` | `MainActivity.kt:312` |
| ٢٣ | الفتح من إشعار ينتظر الرسم، وبلا استعادة حالة قديمة | `MainActivity.kt:422` |
| ٢٤ | زر إعادة المحاولة يغلق شاشة الانقطاع دائماً | `MainActivity.kt:373` |
| ٢٥ | مساواة الكاروسيل تقارن ما يُعرض لا المعرّف وحده | `ContentModels.kt` (`ResolvedCarousel.equals`) |
| ٢٦ | فحص مزدوج داخل قفل Room | `local/AppDatabase.kt` |
| ٢٧ | `snapshotCache` و`allContentWithSnapshots` يُملآن من اللقطة | `ContentRepository.kt:540` |
| ٢٨ | خطأ `fetchContentItemsFromServer` يُسجَّل | `ContentRepository.kt` |
| ٢٩ | `stopSelf` صريح في `onTimeout` | `CinematixDownloadService.kt` |
| ٣٠ | كل نداء إقلاع معزول بـtry/catch | `MainActivity.kt:176` |
