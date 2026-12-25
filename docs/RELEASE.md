# بناء نسخة الإصدار

## 1. المتطلبات
- Android Studio أو سطر أوامر به Android SDK (compileSdk 37).
- ملف `local.properties` في جذر المشروع وفيه: `sdk.dir`, `SUPABASE_URL`,
  `SUPABASE_KEY`, `ANALYTICS_URL`, `ANALYTICS_KEY`. القيم موجودة بالفعل في
  النسخة المسلَّمة، و`local.properties.example` يوضح الشكل.

## 2. بناء نسخة تجريبية (debug)
```
./gradlew :app:assembleDebug
```
الناتج: `app/build/outputs/apk/debug/app-debug.apk`

## 3. بناء نسخة إصدار (release)
1. أنشئ مفتاح توقيع مرة واحدة فقط:
   ```
   keytool -genkeypair -v -keystore ~/cinematix-release.jks \
     -alias cinematix -keyalg RSA -keysize 2048 -validity 10000
   ```
2. انسخ `keystore.properties.example` إلى `keystore.properties` في جذر المشروع
   واملأ المسار وكلمات المرور. الملفان (properties و jks) مستثنيان من المستودع.
3. ```
   ./gradlew :app:assembleRelease
   ```
   الناتج: `app/build/outputs/apk/release/app-release.apk`

بدون `keystore.properties` يبقى البناء ممكناً لكن الحزمة ستكون غير موقَّعة،
وهذا مفيد للاختبار فقط ولا يصلح للنشر.

## 4. فحص الحزمة قبل النشر — ليس اختيارياً
```
tools/verify_release_apk.sh app/build/outputs/apk/release/app-release.apk
```
يفشل السكربت (رمز خروج 1) إن كانت الحزمة تخلو من فيديو البداية أو أصول شاشات
الاستعراض أو أيقونة الإشعار. هذه موارد يطلبها الكود، وغيابها لا يظهر في أي سجل
بناء: يظهر على الجهاز كشاشة سوداء أو صورة غائبة. حصل هذا فعلاً في أول حزمة
إصدار.

قاعدة دائمة: أي مورد يُطلب بالاسم النصي (`"android.resource://…/raw/x"` أو
`getIdentifier`) لا يراه مُقلّم الموارد ويُحذف مع تصغير الموارد. اربطه بـ `R.*`
أو أضفه إلى قواعد الحفظ. المواضع الحالية مربوطة بـ `R.*` كلها.

## 5. ما يجب اختباره على جهاز قبل أي نشر
- تشغيل فيلم ومسلسل من كل سيرفر مستخدم فعلياً (بعد إزالة قبول كل الشهادات،
  أي سيرفر بشهادة غير صالحة سيتوقف، وهذا هو المطلوب).
- تحميل حلقة MP4 وأخرى HLS، ثم إيقاف الشبكة والتأكد أن التحميل يعمل دون اتصال.
- تذكير لعمل «قريباً»: جدولة، إغلاق التطبيق، إعادة تشغيل الجهاز، وصول الإشعار.
- نسخة الإصدار تحتاج تجربة تشغيل كاملة قبل النشر.

## 6. عمل مؤجل: تصغير الحجم (R8)
التصغير متوقف في `app/build.gradle.kts` (`isMinifyEnabled = false`) لأن نماذج
Firestore تُملأ بالانعكاس عبر `toObject`. لتشغيله:
1. اجعل `isMinifyEnabled = true` و`isShrinkResources = true`.
2. أضف قواعد الحفظ في `app/proguard-rules.pro` (موجودة كمسودة هناك).
3. ابنِ نسخة إصدار وجرّب: فتح الرئيسية، تفاصيل عمل، حلقة، تعليقات، تسجيل دخول،
   إشعار. أي ClassNotFoundException في السجلات يعني قاعدة حفظ ناقصة.
