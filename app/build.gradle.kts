import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.gms.google.services)
    alias(libs.plugins.ksp)
    alias(libs.plugins.firebase.crashlytics)
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.10"
}

// ---------------------------------------------------------------------------
// القيم السرية تُقرأ من local.properties (خارج المستودع) وتُمرَّر عبر BuildConfig.
// لا تُكتب أي مفاتيح في هذا الملف ولا في أي ملف Kotlin.
// ---------------------------------------------------------------------------
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun localValue(key: String, fallback: String = ""): String =
    (localProps.getProperty(key) ?: fallback).trim()

// إعدادات التوقيع لنسخة الإصدار تُقرأ من keystore.properties خارج المستودع أيضاً.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.cinematixapp.app"
    compileSdk = 37

    // haze 2.3.0 يعلن minCompileSdk 37.1 (minCompileMinorSdk=1) في AAR metadata
    compileSdkMinor = 1
    defaultConfig {
        applicationId = "com.cinematixapp.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters.addAll(setOf("arm64-v8a"))
        }

        // >>> GIT_SHA >>> استثناء واحد مسموح به في هذا الملف (بقرار صاحب الحساب):
        // بصمة البناء. رقم الإصدار وحده لا يفرّق بين بناءين، والـsha يفرّق.
        // إن غاب git أو فشل الأمر تبقى القيمة "unknown" ولا يفشل البناء.
        val gitSha: String = runCatching {
            project.providers.exec {
                commandLine("git", "rev-parse", "--short=7", "HEAD")
            }.standardOutput.asText.get().trim()
        }.getOrElse { "unknown" }
        buildConfigField("String", "GIT_SHA", "\"$gitSha\"")
        // <<< GIT_SHA <<<
        buildConfigField("String", "SUPABASE_URL", "\"${localValue("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${localValue("SUPABASE_KEY")}\"")
        // مشروع الكتالوج: يمكن أن يكون غير مشروع التعليقات. إن غاب المفتاحان
        // يرجعان إلى SUPABASE_URL/SUPABASE_KEY نفسهما، فلا يتغير شيء بلا قيم
        buildConfigField(
            "String",
            "CATALOG_SUPABASE_URL",
            "\"${localValue("CATALOG_SUPABASE_URL", localValue("SUPABASE_URL"))}\""
        )
        buildConfigField(
            "String",
            "CATALOG_SUPABASE_KEY",
            "\"${localValue("CATALOG_SUPABASE_KEY", localValue("SUPABASE_KEY"))}\""
        )
        buildConfigField(
            "String",
            "ANALYTICS_URL",
            "\"${localValue("ANALYTICS_URL", "https://www.cinematix.watch/api/app-analytics")}\""
        )
        buildConfigField("String", "ANALYTICS_KEY", "\"${localValue("ANALYTICS_KEY")}\"")
    }

    signingConfigs {
        val ciStore = System.getenv("KEYSTORE_FILE")
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile") ?: "keystore-not-configured.jks")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        } else if (ciStore != null) {
            create("release") {
                storeFile = file(ciStore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // التصغير (R8) متوقف مؤقتاً: نماذج Firestore تُقرأ بالانعكاس ويحتاج تشغيله
            // إلى اختبار على جهاز حقيقي. الخطوات مكتوبة في docs/RELEASE.md.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
    kotlin.apply {
        // كان 17 مطلباً لـNewPipeExtractor (يُعلن org.gradle.jvm.version = 17).
        // المكتبة ذهبت، وأُبقي 17 في هذه النسخة عمداً: خفضه إلى 11 تغيير بناء
        // ثانٍ في الكوميت نفسه الذي نستبدل فيه الاستخراج، فلا نعرف أيّهما كسر.
        jvmToolchain(17)
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.palette)
    implementation(libs.androidx.datastore.preferences)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Media3
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.hls)
    implementation(libs.androidx.media3.dash)
    implementation(libs.androidx.media3.smoothstreaming)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.datasource.okhttp)

    implementation(libs.firebase.firestore)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.config)
    implementation(libs.firebase.crashlytics)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.base)
    implementation(libs.unity.ads)
    implementation(libs.lottie.compose)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
    implementation(libs.supabase.auth)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.okhttp.urlconnection)
    implementation(libs.kotlinx.serialization.json)
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// ---------------------------------------------------------------------------
// haze 2.3.0 مبني بـ Kotlin 2.4 (metadata 2.4.0)، ومشروعنا على Kotlin 2.2.10
// لأن KSP لسه مفيش له إصدار لـ 2.4 (آخر إصدار 2.3.16، والـ Room محتاجه).
// العلم ده بيسمح للمترجم يقرا metadata أحدث بإصدار واحد. لو Kotlin اتحدّث
// لـ 2.4 والـ KSP معاه، اشيل السطر ده.
// ---------------------------------------------------------------------------
kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

// ---------------------------------------------------------------------------
// حارس قيم الموارد: قيمة من حرف واحد تُترجم إلى زر بحرف واحد، وaapt يقبلها
// والبناء ينجح. حدث فعلاً: 73 مفتاحاً كُتبت بحرف واحد ومرّت خضراء.
// ثلاث خانات هي الحد: أقل منها خطأ إلا ما هو كلمة حقيقية في القائمة.
// ---------------------------------------------------------------------------
val shortStringAllowlist = setOf("common_no", "pp_done")

val checkStringValues by tasks.registering {
    description = "يفشل إذا كانت أي قيمة نصية أقصر من ثلاثة أحرف"
    val resDir = layout.projectDirectory.dir("src/main/res")
    doLast {
        val bad = mutableListOf<String>()
        resDir.asFile.listFiles { f -> f.isDirectory && f.name.startsWith("values") }?.forEach { dir ->
            val file = File(dir, "strings.xml")
            if (!file.exists()) return@forEach
            val doc = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            for (i in 0 until nodes.length) {
                val el = nodes.item(i)
                val name = el.attributes?.getNamedItem("name")?.nodeValue ?: continue
                if (name in shortStringAllowlist) continue
                val value = el.textContent?.trim() ?: ""
                if (value.length < 3) bad += "${dir.name}/$name = '$value'"
            }
        }
        if (bad.isNotEmpty()) {
            throw GradleException("قيم موارد أقصر من ثلاثة أحرف:\n" + bad.joinToString("\n"))
        }
        println("checkStringValues: ok")
    }
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(checkStringValues) }
