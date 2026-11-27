import java.util.Properties

plugins {
    id("com.android.application")
}

android {
    namespace = "com.molanko.avatargenerator"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.molanko.avatargenerator"
        minSdk = 19
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        androidResources {
            localeFilters.addAll(listOf("zh", "en", "zh-rCN", "zh-rTW", "ar"))
        }
    }

    flavorDimensions += "mode"
    productFlavors {
        create("offline") {
            dimension = "mode"
            versionNameSuffix = "-offline"
            buildConfigField("boolean", "ONLINE_SKIN_FETCH", "false")
        }
        create("online") {
            dimension = "mode"
            versionNameSuffix = "-online"
            buildConfigField("boolean", "ONLINE_SKIN_FETCH", "true")
        }
    }

    buildTypes {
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    buildFeatures {
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    add("onlineImplementation", "org.conscrypt:conscrypt-android:2.5.2")
}
