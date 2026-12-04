plugins {
    id("fms.android.library")
}

android {
    namespace = "com.shahaabapps.core.model"
}

dependencies {
    testImplementation(libs.junit)
    // org.json is stubbed in local unit tests; the real one for PairingCodec.
    testImplementation("org.json:json:20240303")
}
