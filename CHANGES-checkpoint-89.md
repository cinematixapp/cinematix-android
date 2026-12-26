# cp89 — حالة تحميل لها نهاية، ومستمعات بقدر المستهلكين

الأساس: cp88 (`d070ae8`). لم يُبنَ هنا ولم يُشغَّل: لا SDK ولا جهاز.

## ١. `UiState.Empty` — `3c2fef3`

حالة خامسة صريحة في `ContentModels.kt`: «انتهى الطلب ولا شيء يُعرض».
بقاء `Loading` بعد انتهاء الطلب هو العطل الذي تمنعه.

**تصحيح مهم:** «`when` غير شامل = خطأ تصريف» غير صحيح في هذا المشروع —
كل `when` على `UiState` عبارة statement لا تعبير، فالمترجم يعطي تحذيراً
لا خطأ. لذلك جُردت المواضع نصّياً: خمسة، وكلها عُوملت.

| الموضع | فرع Empty |
|---|---|
| `HeroSection.kt` | لا يُرسم شيء؛ الشاشة الحاضنة تعرض حالتها |
| `ExploreMoreScreen.kt` | «لا يوجد محتوى متوفر» / «لا توجد نتائج للبحث» |
| `ViewAllScreen.kt` | نفس النصّ |
| `ParentalControlScreen.kt` | «لا يوجد محتوى مميز متاح الآن» |

## ٢. `Load` — `814d2ec`

`data/LoadState.kt`: `Load<T>` = Loading | Content(data, stale) | Empty |
Failed(message)، و`asLoad(timeoutMs, isEmpty)`.

الضمانات بالبناء: Loading أولاً، حالة نهائية واحدة (`settled`)، مؤقّت
يضمن ألّا تبقى Loading بلا انبعاث إطلاقاً، انتهاء بلا نتيجة = Empty،
والمؤقّت يُلغى في `finally` (نجاحاً وفشلاً ومهلةً وإلغاءً).

المهلة **زمن أول نتيجة** لا عمر المستمع: مستمع Firestore شغّال لا يُقتل
بعد عشرين ثانية. ٢٠ ثانية للرئيسية (إقلاع بارد)، ١٥ لغيرها.

## ٣. التحويل — `545da86`

- `HomeViewModel`: البطل والأقسام عبر `asLoad`. الفرع الوحيد الذي كان
  يخرج من Loading هو «وصلت عناصر غير فاضية»؛ الآن لكل نتيجة نهاية.
- `observeHero` لم يبقَ يطمس `Success`/`Empty` بحالة تحميل عند العودة.
- `stopPage()` تُلغي مهام الرئيسية، وتُنادى من `onDispose` الذي كان فارغاً.

**تصحيح ثانٍ:** الشاشات الخمس (الرئيسية، أفلام، مسلسلات، أطفال، رمضان)
تستخدم `HomeViewModel` واحداً — لا خمسة. و`catalogFailed`/`catalogEmpty`
يُستهلكان فيها جميعاً عبر `nothingToShow` و`CatalogLoadFailedState`.
فلم يكن هناك «علم يُرفع ولا يستهلكه أحد» كما قيل سابقاً.

## ٤. حذف كود ميت — `eda7778`

`MoviesViewModel`، `SeriesViewModel`، `RamadanViewModel`: صفر مراجع في
`app/src` كله. حُذفت في كوميت مستقل بلا تغيير سلوك. وجودها هو ما أنتج
تشخيصاً خاطئاً، ويُنتج التالي.

## ٥. المستمعون — `7c9c2c8`

- `pinnedSettingsFlow`: مستمع واحد لوثيقة `settings/pinned` بـ`shareIn`
  (`WhileSubscribed(5s)`, `replay = 1`) بدل مستمع لكل نداء بطل. التكلفة
  عند إعادة الربط: وثيقة واحدة.
- `setForeground(Boolean)`: الاستطلاع الدوري يعمل في المقدمة فقط.
  `ON_START` يعيده إن كان المسار PAYLOAD، و`ON_STOP` يلغيه. لا حالة تُبنى
  من جديد فلا كلفة إعادة ربط.
- في مسار CONTENT لا يوجد استطلاع أصلاً، والمستمع لا يُفصل في الخلفية،
  فلا شيء يحتاج إعادة تسليح — لا كتالوج قديم بسبب علم لم يُعَد.
- `KidsViewModel`: البطل عبر `asLoad`، والفراغ `Empty` لا `Success(empty)`.

## ما لم يُتحقق منه

- لم يُصرَّف. نقاط تحتاج المترجم: `shareIn` على تدفق `inline reified` في
  خاصية `by lazy`، و`androidx.lifecycle.compose.LocalLifecycleOwner`،
  و`DataSource.get()` بالاسم الكامل في `MainActivity`.
- أزرار الإعادة في الشاشات الخمس محقَّقة: كلها `viewModel.retryCatalog()`
  → `ContentRepository.retryCatalog()`.
