plugins {
    alias(libs.plugins.android.application)
}

// Release signing. The keystore and its passwords never live in this repository: they are read
// from ~/.gradle/gradle.properties or environment variables.
//   MATAOTOLITE_KEYSTORE           path to the keystore (e.g. ~/keys/mataotolite.keystore)
//   MATAOTOLITE_KEYSTORE_PASSWORD  keystore password
//   MATAOTOLITE_KEY_ALIAS          key alias
//   MATAOTOLITE_KEY_PASSWORD       key password
// When any of them is missing (or the file does not exist), assembleRelease still succeeds and
// produces an unsigned APK.
fun signingValue(name: String): String? {
    val v = (project.findProperty(name) as String?) ?: System.getenv(name)
    return v?.trim()?.takeIf { it.isNotEmpty() }
}
val releaseKeystorePath = signingValue("MATAOTOLITE_KEYSTORE")
val releaseKeystorePassword = signingValue("MATAOTOLITE_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("MATAOTOLITE_KEY_ALIAS")
val releaseKeyPassword = signingValue("MATAOTOLITE_KEY_PASSWORD")
val hasReleaseSigning = releaseKeystorePath != null && releaseKeystorePassword != null &&
        releaseKeyAlias != null && releaseKeyPassword != null && file(releaseKeystorePath).isFile

android {
    namespace = "io.github.drawerdev.musicplayer.lite"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.drawerdev.musicplayer.lite"
        minSdk = 7
        targetSdk = 23
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                // v1 (JAR) signing is required below Android 7.0; minSdk is 7.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            // Never fall back to the debug key: without the owner's key the release APK stays unsigned.
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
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
        // Using an API above minSdk 7 without a version check must stop the build.
        error += setOf("NewApi")
        abortOnError = true
    }
}

dependencies {
}
