plugins {
    id("fms.android.library")
    id("fms.android.hilt")
}

android {
    namespace = "com.shahaabapps.core.common"
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
