import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.veruxen.orbing.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.veruxen.orbing.app"
        minSdk = 24
        targetSdk = 36
        // Play 上の現行版 (Capacitor 版) は versionCode 6. 同一 ID なので常にそれより大きくする
        versionCode = 7
        versionName = "1.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // 既存のアップロード鍵を共有する. このディレクトリの keystore.properties を優先し,
        // なければ Capacitor 版のものを参照する
        val uploadProps = sequenceOf(
            rootProject.file("app/keystore.properties"),
            rootProject.file("../client/app/src-capacitor/android/keystore.properties"),
        ).firstOrNull { it.exists() }?.let { propsFile ->
            Properties().apply { propsFile.inputStream().use { load(it) } }
        }
        if (uploadProps != null) {
            create("release") {
                storeFile = file(uploadProps["storeFile"] as String)
                storePassword = uploadProps["storePassword"] as String
                keyAlias = uploadProps["keyAlias"] as String
                keyPassword = uploadProps["keyPassword"] as String
            }
            // OAuth クライアント登録の SHA-1 (アップロード鍵) に合わせるため debug も同じ鍵で署名する
            create("uploadDebug") {
                storeFile = file(uploadProps["storeFile"] as String)
                storePassword = uploadProps["storePassword"] as String
                keyAlias = uploadProps["keyAlias"] as String
                keyPassword = uploadProps["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            // Google API Console 登録済みの指紋に合わせるため, 鍵があればアップロード鍵で署名する
            signingConfigs.findByName("uploadDebug")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // keystore.properties があれば署名して出す (なければ未署名)
            if (signingConfigs.findByName("release")?.storeFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // Compose (UI: Material 3)
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.9.3")

    // 状態管理 (StateFlow + ViewModel)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // 画面遷移 (Navigation 3 — Compose 前提のバックスタック管理)
    implementation("androidx.navigation3:navigation3-runtime:1.0.0")
    implementation("androidx.navigation3:navigation3-ui:1.0.0")

    // 非同期
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // データ保存 (設定=DataStore, 構造化データ=Room)
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Google Sign-In (ネイティブ認可 → serverAuthCode を BFF でセッションに交換)
    implementation("com.google.android.gms:play-services-auth:22.0.0")

    // 通信 (BFF 接続フェーズ用) + シリアライズ
    implementation("io.ktor:ktor-client-core:3.0.3")
    implementation("io.ktor:ktor-client-okhttp:3.0.3")
    implementation("io.ktor:ktor-client-content-negotiation:3.0.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
}
