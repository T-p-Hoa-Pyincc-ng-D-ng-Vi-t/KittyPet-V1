plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Gemini qua Firebase AI Logic (23/12/2026, chủ dự án: "cả android nữa"). File cấu hình Firebase không nằm trong repo:
// CI ghi app/google-services.json từ secret GOOGLE_SERVICES_JSON. Không có file thì app build và chạy offline như cũ.
val kittyCloudConfigured = file("google-services.json").exists()

// 01/01/2027 Version 1 bước V6 (chủ dự án 31/12: "tiên hành tách build apk cho 3Gb và 6gb"): một mã, hai APK.
// Mặc định bản 3 GB; bản 6 GB build bằng `./gradlew assembleDebug -PkittyStoreTier=RAM_6GB`.
val kittyStoreTier = (findProperty("kittyStoreTier") as String?) ?: "RAM_3GB"
require(kittyStoreTier == "RAM_3GB" || kittyStoreTier == "RAM_6GB") { "kittyStoreTier phải là RAM_3GB hoặc RAM_6GB" }
if (kittyCloudConfigured) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "com.pyincc.pet"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pyincc.pet"
        // 18/12/2026, chủ dự án: "Cấu hình tối thiểu Ram 4gb android 10" → Android 10 (API 29).
        minSdk = 29
        targetSdk = 36
        versionCode = 20261208
        versionName = if (kittyStoreTier == "RAM_6GB") "0.2.0-6gb" else "0.2.0-3gb"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "KITTY_CLOUD_CONFIGURED", kittyCloudConfigured.toString())
        buildConfigField("String", "KITTY_CLOUD_MODEL", "\"gemini-3.5-flash-lite\"")
        // Giới hạn chi phí như bản iOS: mỗi máy tối đa 50 câu Gemini mỗi ngày.
        buildConfigField("int", "KITTY_CLOUD_DAILY_LIMIT", "50")
        buildConfigField("String", "KITTY_STORE_TIER", "\"$kittyStoreTier\"")
    }

    signingConfigs.getByName("debug") {
        storeFile = file("../../uat-signing/debug.keystore")
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }

    buildTypes {
        debug {
            isDebuggable = true
        }
        create("parallel") {
            initWith(getByName("debug"))
            // Isolated UAT package: install beside older review APKs with a
            // different debug signer without replacing their local user data.
            applicationIdSuffix = ".webviewuat20261023"
            versionNameSuffix = "-uat"
            matchingFallbacks += listOf("debug")
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }

    // 01/01/2027 bước V6: phòng Home 3D thật (rooms/room.glb, 2,7 MB) chỉ vào APK bản 6 GB; bản 3 GB dùng ảnh phòng.
    if (kittyStoreTier == "RAM_6GB") sourceSets.getByName("main").assets.srcDir("src/room3d/assets")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.3")
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    // All 3D assets are local; Android retains microphone and domain authority.
    implementation("androidx.webkit:webkit:1.12.1")
    // Gemini qua Firebase AI Logic + App Check (23/12/2026). Key Gemini do Firebase giữ, không nằm trong app.
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-ai")
    implementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // 26/12/2026: KittyMemory lưu bằng org.json; bản android.jar khi chạy unit test chỉ là vỏ, cần bản thật.
    testImplementation("org.json:json:20250517")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
