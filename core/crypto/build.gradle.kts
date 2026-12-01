plugins {
    id("totp.android.library")
    id("totp.android.hilt")
}

android {
    namespace = "dev.totp.core.crypto"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.biometric)
}
