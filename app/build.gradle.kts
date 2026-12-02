plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Version comes from CI (commit count). Local fallback below.
val ciCode: Int = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 100
val ciName: String = (project.findProperty("versionName") as String?) ?: "3.0.0"

android {
    namespace = "uz.tvlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "uz.tvlauncher"
        minSdk = 21
        targetSdk = 34
        versionCode = ciCode
        versionName = ciName
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("ANDROID_KEYSTORE_FILE")
            val pass = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            if (ks != null && pass != null && File(ks).exists()) {
                storeFile = File(ks)
                storePassword = pass
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "tvlauncher"
                keyPassword = pass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    // Test-only dependency; the app itself stays zero-dependency.
    testImplementation("junit:junit:4.13.2")
}