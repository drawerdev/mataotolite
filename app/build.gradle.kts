plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.drawerdev.musicplayer.lite"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.drawerdev.musicplayer.lite"
        minSdk = 7
        targetSdk = 23
        versionCode = 1
        versionName = "1.0.0-lite"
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

    lint {
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }
}

dependencies {
}
