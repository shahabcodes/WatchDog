plugins {
    id("fms.android.application")
    id("fms.android.compose")
    id("fms.android.hilt")
    id("fms.android.firebase")
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
}

android {
    namespace = "com.shahaabapps.shield"

    // Every language ships in every install, so the language picked in Settings is always there.
    bundle { language { enableSplit = false } }

    defaultConfig {
        applicationId = "com.shahaabapps.shield"
        // The picture model's runtime is about 18 MB per processor type. The APKs CI
        // publishes are for phones (ARM); local builds keep x86 for the emulators.
        if (System.getenv("CI") == "true") {
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
        // Whether this build changed the code that applies or removes restrictions
        // (tools/release/restriction-check.sh, run by CI). Shield reports it and
        // Watch Dog tells the parent. A build that wasn't checked counts as changed.
        resValue("bool", "restriction_change", (System.getenv("RESTRICTION_CHANGE") != "false").toString())
    }

    lint {
        // Shield is a phone app: no x86 build for ChromeOS (see abiFilters above).
        disable += "ChromeOsAbiSupport"
    }

    // The "Check pictures" model is read straight from the APK and copied out once.
    androidResources {
        noCompress += "onnx"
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

    // "Check pictures": runs the on-device picture model (assets/picture-check-v1.onnx).
    implementation(libs.onnxruntime.android)

    // QR generation (child shows its pairing code)
    implementation(libs.zxing.core)

    // Location + geofencing
    implementation(libs.play.services.location)

    // Background backstop: periodic location sync if the foreground service is killed.
    implementation(libs.androidx.work.runtime.ktx)

    // Durable on-device queue for location points (offline-safe buffer).
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    add("ksp", libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Real org.json for unit tests (the Android stub throws), to round-trip saved restrictions.
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.junit)
}
