plugins {
    id("binar.android.library")
    id("binar.android.hilt")
}

android {
    namespace = "dev.binar.core.crypto"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.biometric)
}
