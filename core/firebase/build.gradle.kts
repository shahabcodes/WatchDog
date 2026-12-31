plugins {
    id("fms.android.library")
    id("fms.android.hilt")
    id("fms.android.firebase")
}

android {
    namespace = "com.shahaabapps.core.firebase"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    // Firestore brings these itself, at this version.
    compileOnly(libs.grpc.api)
    compileOnly(libs.grpc.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Debug builds made with -PfirebaseEmulator=true talk to the local Firebase
// emulator suite (for end-to-end testing with throwaway accounts). Release
// builds never do.
android {
    buildFeatures { buildConfig = true }
    buildTypes {
        getByName("debug") {
            buildConfigField(
                "boolean",
                "FIREBASE_EMULATOR",
                (project.findProperty("firebaseEmulator") == "true").toString(),
            )
        }
        getByName("release") {
            buildConfigField("boolean", "FIREBASE_EMULATOR", "false")
        }
    }
}
