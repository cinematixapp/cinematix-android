# ---------------------------------------------------------------------------
# قواعد الحفظ لـ R8 (isMinifyEnabled = true في نسخة الإصدار).
# نماذج Firestore تُبنى بالانعكاس عبر toObject، فحذف الأسماء أو الحقول يكسر التطبيق
# وقت التشغيل لا وقت البناء. لذلك نحفظ كل ما يُقرأ بالانعكاس.
# ---------------------------------------------------------------------------

# أسماء الأنواع والحقول والتوقيعات والوسوم — Firestore و kotlinx.serialization يعتمدان عليها
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*,RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepattributes Exceptions,SourceFile,LineNumberTable

# نماذج البيانات: كل ما تحت data يُقرأ بالانعكاس (Content, HomeSection, PinnedDocument, Top10Document ...)
-keep class com.cinematixapp.app.data.** { *; }
-keepclassmembers class com.cinematixapp.app.data.** { *; }
-keepnames class com.cinematixapp.app.data.**

# أي حقل أو دالة تحمل وسم Firestore يجب أن يبقى باسمه
-keepclassmembers class * {
    @com.google.firebase.firestore.* <fields>;
    @com.google.firebase.firestore.* <methods>;
}

# الأنواع المختومة والـ enums التي تحملها النماذج
-keepclassmembers enum * { *; }
-keep class com.cinematixapp.app.data.**$* { *; }

# نماذج الواجهة التي تُقرأ من Firestore أو من JSON
-keep class com.cinematixapp.app.ui.search.** { *; }
-keep class com.cinematixapp.app.network.** { *; }

# kotlinx.serialization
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
-keep class io.github.jan.supabase.** { *; }
-keep class io.ktor.** { *; }

# Firebase: قواعده تأتي داخل المكتبات، وهذا احتياط صريح
-keep class com.google.firebase.** { *; }
-keep class com.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# Unity Ads و Media3 يوفّران قواعدهما داخل المكتبة

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**

# --- NewPipeExtractor (YouTube extraction) and its reflection-heavy dependencies ---
# NewPipeExtractor يبني مستخرجات الخدمات بالانعكاس (Class.forName على أسماء
# أصناف الخدمات ودوال تحليل HTML)، فيحتاج إبقاءً صريحاً كي لا يحذفه R8
# في نسخة release ويصبح الاستخراج معطلاً بلا أي أثر في السجل.
-keep class org.schabi.newpipe.** { *; }
-keep interface org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keepclassmembers class org.schabi.newpipe.** {
    public <init>(...);
}
-keepattributes Signature,InnerClasses,EnclosingMethod

# Rhino يُحمّل أصناف المحسّن والمترجم بأسمائها وقت تشغيل جافاسكربت يوتيوب،
# وحذفها لا يظهر إلا في نسخة release عند أول فيديو يحتاج توقيعاً
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**

# jsoup: المحلّل ومنتقي العناصر
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# nanojson: قارئ/باني JSON
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**
