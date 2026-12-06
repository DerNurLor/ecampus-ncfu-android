import java.util.Properties

plugins {
    id("com.android.application")
}

dependencies {
    implementation("androidx.core:core:1.15.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}

val releaseProperties = Properties()
val releaseConfigPath = providers.environmentVariable("ECAMPUS_RELEASE_CONFIG")
    .orElse(System.getProperty("user.home") + "/.gradle/my-ecampus-release.properties")
    .get()
val releaseConfigFile = file(releaseConfigPath)
if (releaseConfigFile.isFile) {
    releaseConfigFile.inputStream().use { releaseProperties.load(it) }
}

fun releaseValue(name: String, fallback: String): String =
    releaseProperties.getProperty(name)?.trim().takeUnless { it.isNullOrEmpty() } ?: fallback

android {
    namespace = "ru.ncfu.campus"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = releaseValue("APPLICATION_ID", "ru.ncfu.campus")
        minSdk = 24
        targetSdk = 35
        versionCode = releaseValue("VERSION_CODE", "5").toInt()
        versionName = releaseValue("VERSION_NAME", "1.1.2")
    }

    signingConfigs {
        if (releaseConfigFile.isFile) {
            create("release") {
                storeFile = file(releaseValue("KEYSTORE_FILE", ""))
                storePassword = releaseValue("KEYSTORE_PASSWORD", "")
                keyAlias = releaseValue("KEY_ALIAS", "")
                keyPassword = releaseValue("KEY_PASSWORD", "")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    // Keep Google Play dependency metadata out of the signed F-Droid-compatible APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    androidResources {
        // Never package a locally cached verification model, even in a dirty checkout.
        ignoreAssetsPatterns += "captcha.tflite"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            if (releaseConfigFile.isFile) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
