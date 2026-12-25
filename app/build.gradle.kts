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

        buildConfigField("String", "SUPABASE_URL", "\"${localValue("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${localValue("SUPABASE_KEY")}\"")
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
            isMinifyEnabled = false
            isShrinkResources = false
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
        // NewPipeExtractor 0.27.1 يُعلن org.gradle.jvm.version = 17 في بياناته،
        // فبناء التطبيق بـ 11 يرفضه Gradle. الرفع إلى 17 مطلب بناء لا تغيير سلوك.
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
    implementation(libs.newpipe.extractor)
    // تعارض DescriptorProtos: ‎protobuf-javalite 4.x يحمل أصناف DescriptorProtos،
    // وprotolite 18.0.1 (القادم مع Firestore) يحمل نسخته منها أيضاً فيفشل
    // checkReleaseDuplicateClasses. النسخة 19.0.0 من protolite مبنية على protobuf 4.x:
    // لا تحمل DescriptorProtos إطلاقاً، وتعتمد protobuf-javalite 4.36.1، وتحتفظ
    // بـcom.google.rpc.Status وcom.google.type.LatLng وهما الصنفان الوحيدان اللذان
    // يشير إليهما Firestore من protolite
    implementation("com.google.firebase:protolite-well-known-types:19.0.0")
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.base)
    implementation(libs.unity.ads)
    implementation(libs.lottie.compose)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.realtime)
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
