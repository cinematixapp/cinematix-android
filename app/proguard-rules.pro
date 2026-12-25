# ---------------------------------------------------------------------------
# مسودة قواعد الحفظ، للاستخدام عند تشغيل R8 (isMinifyEnabled = true).
# التصغير متوقف حالياً، وهذه القواعد تحتاج تجربة نسخة إصدار على جهاز قبل النشر.
# ---------------------------------------------------------------------------

# نماذج Firestore تُقرأ بالانعكاس عبر toObject: أسماء الحقول والخصائص يجب أن تبقى
-keep class com.cinematixapp.app.data.** { *; }
-keepclassmembers class com.cinematixapp.app.data.** { *; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.cinematixapp.app.**$$serializer { *; }
-keepclassmembers class com.cinematixapp.app.** { *** Companion; }
-keepclasseswithmembers class com.cinematixapp.app.** { kotlinx.serialization.KSerializer serializer(...); }

# Supabase / Ktor / OkHttp
-dontwarn io.github.jan.supabase.**
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-keep class io.ktor.** { *; }
-keep class io.github.jan.supabase.** { *; }

# Firebase
-keep class com.firebase.** { *; }
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Unity Ads و Media3 يوفّران قواعدهما داخل المكتبة
