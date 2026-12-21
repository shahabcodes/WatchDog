plugins {
    id("com.android.application") version "8.8.0"
}

android {
    namespace = "com.shahaabapps.e2e.floater"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.shahaabapps.e2e.floater"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
