plugins {
    id("totp.android.feature")
}

android {
    namespace = "dev.totp.feature.settings"
}

dependencies {
    implementation(project(":core:crypto"))
    implementation(libs.androidx.activity.compose)
}
