import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Firebase chỉ bật khi có app/google-services.json (tải từ Firebase Console).
// Không có tệp này app vẫn build và chạy: AI dùng bản mô phỏng ngoại tuyến, "Soạn trên máy tính" báo chưa cấu hình.
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

fun prop(name: String, default: String) = (project.findProperty(name) as String?) ?: default

// local.properties (không đưa lên git): giá trị riêng của máy dev, ví dụ debug token App Check.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

// Khóa ký release (upload key) nằm NGOÀI dự án; đường dẫn đổi được bằng -Ptele.keystoreProperties=...
// Không có tệp này thì bản release build ra chưa ký (không đưa lên Play được).
val keystorePropsFile = file(prop("tele.keystoreProperties", "C:/keys/keystore.properties"))
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    // namespace trùng applicationId: gói Kotlin và package cài đặt (Firebase, Google Play, App Links) cùng một tên.
    namespace = "com.teleppapp.teleprompter"
    compileSdk = 36

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "com.teleppapp.teleprompter"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        manifestPlaceholders["webHost"] = prop("tele.webHost", "tele-vn.web.app")
        buildConfigField("String", "WEB_HOST", "\"${prop("tele.webHost", "tele-vn.web.app")}\"")
        // Server chuyển tiếp cho "Soạn trên trình duyệt" (server/). Mặc định cùng tên miền với trang web.
        buildConfigField("String", "RELAY_URL", "\"${prop("tele.relayUrl", "wss://${prop("tele.webHost", "tele-vn.web.app")}/ws")}\"")
        buildConfigField("int", "AI_DAILY_LIMIT", prop("tele.aiDailyLimit", "5"))
        buildConfigField("String", "AI_MODEL", "\"${prop("tele.aiModel", "gemini-3.1-flash-lite")}\"")
        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasFirebaseConfig.toString())

        // Chỉ giữ arm64 + armeabi cho PdfBox (không có mã native) – giữ APK nhỏ.
        vectorDrawables { useSupportLibrary = true }
    }

    // Ngôn ngữ riêng cho app (Android 13+): sinh locale_config từ các thư mục values-xx.
    // Không dùng resConfigs / localeFilters để lọc ngôn ngữ.
    androidResources {
        generateLocaleConfig = true
    }

    buildTypes {
        debug {
            // Debug token App Check cố định (đã đăng ký trong Firebase Console › App Check › Manage debug tokens).
            // Đặt trong local.properties: tele.appCheckDebugToken=XXXXXXXX-XXXX-...  Để trống thì SDK tự tạo token mới.
            buildConfigField("String", "APP_CHECK_DEBUG_TOKEN", "\"${localProps.getProperty("tele.appCheckDebugToken", "")}\"")
            // Kiểm tra chữ dài (en-XA) và RTL (ar-XB) trước khi bàn giao.
            isPseudoLocalesEnabled = true
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        error += setOf("HardcodedText", "MissingTranslation", "SetTextI18n", "RtlHardcoded")
        warning += setOf("ExtraTranslation", "StringFormatCount", "PluralsCandidate")
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    implementation(libs.okhttp) // WebSocket tới server chuyển tiếp (soạn trên trình duyệt)

    implementation(libs.mlkit.code.scanner)
    implementation(libs.zxing.embedded) // quét QR dự phòng cho máy không có Google Play Services
    implementation(libs.pdfbox.android)

    testImplementation(libs.junit)
}
