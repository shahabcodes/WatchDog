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
        compileSdk = 35

        defaultConfig {
            // 28: Android 8 trusts the v2 signature, made with the public debug key;
            // 9+ checks the v3 rotation lineage, which the debug key can't sign for.
            minSdk = 28
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }

        // Android lint: issues that existed when lint was enforced are recorded in
        // each module's lint-baseline.xml; anything new fails `gradle lintDebug`.
        // Regenerate with `gradle updateLintBaseline`.
        lint {
            baseline = file("lint-baseline.xml")
            abortOnError = true
            checkReleaseBuilds = true
        }
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
}
