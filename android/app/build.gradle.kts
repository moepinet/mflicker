plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "net.moepi.mflicker"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "net.moepi.mflicker"
        minSdk = 35          // Android 15: the first version that tells an app when a picture really appeared
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // For testers outside of Google Play: like the release, but signed with the debug key of this computer.
        create("preview") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            versionNameSuffix = "-preview"
        }
    }
    buildFeatures { compose = true }
    androidResources {
        generateLocaleConfig = true          // lets Android offer the language for this app alone
        localeFilters += listOf("en", "de")  // without the other languages of the libraries, or French before German gives English
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
}
