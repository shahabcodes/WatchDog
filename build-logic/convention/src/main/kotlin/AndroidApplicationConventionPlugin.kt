import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Convention plugin for the two application modules (parent-app, child-app).
 * Applies `com.android.application` + Kotlin and shares the common Android config.
 */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply("com.android.application")
                apply("org.jetbrains.kotlin.android")
            }

            // Shared debug keystore so every build (local or CI) signs with the same
            // key — otherwise updates fail with "App not installed" (signature mismatch).
            val sharedDebugKeystore = rootProject.file("keystore/debug.keystore")

            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig {
                    targetSdk = 36
                    // CI passes the build number; local builds fall back to 1 / 0.1.0.
                    versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
                    versionName = System.getenv("APP_VERSION_NAME") ?: "0.1.0"
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }
                if (sharedDebugKeystore.exists()) {
                    signingConfigs.getByName("debug") {
                        storeFile = sharedDebugKeystore
                        storePassword = "android"
                        keyAlias = "androiddebugkey"
                        keyPassword = "android"
                    }
                }
                buildTypes {
                    debug {
                        // The APKs users install are these CI-built debug variants.
                        // A debuggable app lets anyone with USB debugging read its
                        // private files (login tokens, keys) via `run-as`, so CI
                        // builds are not debuggable. Local builds stay debuggable
                        // for Android Studio. Signing (shared key) is unchanged.
                        isDebuggable = System.getenv("CI") != "true"
                        // -PshrinkDebug=true shrinks this variant exactly as release is,
                        // so the end-to-end suite (which needs the Firebase emulators,
                        // debug only) can run against shrunk code.
                        if (project.findProperty("shrinkDebug") == "true") {
                            isDebuggable = false
                            isMinifyEnabled = true
                            proguardFiles(
                                getDefaultProguardFile("proguard-android-optimize.txt"),
                                "proguard-rules.pro",
                            )
                        }
                    }
                    release {
                        isMinifyEnabled = true
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro",
                        )
                    }
                }
                packaging {
                    resources {
                        excludes += "/META-INF/{AL2.0,LGPL2.1}"
                    }
                }
            }
        }
    }
}
