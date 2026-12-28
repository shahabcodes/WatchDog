plugins {
    id("fms.android.application")
    id("fms.android.compose")
    id("fms.android.hilt")
    id("fms.android.firebase")
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
}

android {
    namespace = "com.shahaabapps.watchdog"

    defaultConfig {
        applicationId = "com.shahaabapps.watchdog"
    }

    // The language can be chosen inside the app (Settings), so the Play Store
    // must not leave out the languages the phone itself isn't set to.
    bundle { language { enableSplit = false } }

    // The subscription is required in the Play Store build (release) only. The
    // APKs from GitHub (the debug variant) have no Play Billing, so they never
    // lock. -Psubscription=true turns it on in a debug build, for testing.
    buildFeatures { buildConfig = true }
    buildTypes {
        debug {
            buildConfigField("boolean", "SUBSCRIPTION_REQUIRED", "${project.findProperty("subscription") == "true"}")
        }
        release {
            buildConfigField("boolean", "SUBSCRIPTION_REQUIRED", "true")
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:firebase"))

    implementation(libs.androidx.core.ktx)
    // Installs the startup profile (src/main/baseline-prof.txt) when the app is not from Play,
    // so Android can compile the code used at launch. See tools/profile/make_profiles.py.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.coil.compose)
    // The subscription (Google Play Billing)
    implementation(libs.billing.ktx)

    // QR scanning (parent scans the child's pairing code)
    implementation(libs.zxing.android.embedded)

    // OpenFreeMap tiles via MapLibre (free, no API key)
    implementation(libs.maplibre.android.sdk)
    // Location + geofencing (Play Services)
    implementation(libs.play.services.location)

    // Home-screen widgets (map, recent apps, requests) and their background refresh
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.lottie.compose)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
}
