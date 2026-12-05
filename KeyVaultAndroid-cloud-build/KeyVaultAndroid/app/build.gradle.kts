plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.keyvault"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.keyvault"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
dependencies { implementation("androidx.core:core:1.15.0") }
