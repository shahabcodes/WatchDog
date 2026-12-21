import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Shared Android + Kotlin configuration applied to both application and library modules.
 */
internal fun Project.configureKotlinAndroid(
    commonExtension: CommonExtension<*, *, *, *, *, *>,
) {
    commonExtension.apply {
        compileSdk = 36

        defaultConfig {
            // 28: Android 8 trusts the v2 signature, made with the public debug key;
            // 9+ checks the v3 rotation lineage, which the debug key can't sign for.
            minSdk = 28
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }

        // Android lint: no baseline, and warnings count as errors, so any issue
        // fails `gradle lintDebug`. Fix it, or suppress it at the site with a reason.
        lint {
            abortOnError = true
            warningsAsErrors = true
            checkReleaseBuilds = true
            // A style suggestion (prefer the KTX helpers) newer lint raises as a warning.
            disable += "UseKtx"
            // About the machine's own local.properties (not in the repo), on Windows only.
            disable += "PropertyEscape"
        }
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}
