import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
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
        create("release") {
            // 既存のアップロード鍵を共有する. このディレクトリの keystore.properties を優先し,
            // なければ Capacitor 版のものを参照する
            val propsFile = sequenceOf(
                rootProject.file("app/keystore.properties"),
                rootProject.file("../client/app/src-capacitor/android/keystore.properties"),
            ).firstOrNull { it.exists() }
            if (propsFile != null) {
                val props = Properties().apply { propsFile.inputStream().use { load(it) } }
                storeFile = file(props["storeFile"] as String)
                storePassword = props["storePassword"] as String
                keyAlias = props["keyAlias"] as String
                keyPassword = props["keyPassword"] as String
            }
        }
    }

    buildTypes {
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
        viewBinding = true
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
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.drawerlayout:drawerlayout:1.2.0")
    testImplementation("junit:junit:4.13.2")
}
