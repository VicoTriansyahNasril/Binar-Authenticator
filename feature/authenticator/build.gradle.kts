plugins {
    id("totp.android.feature")
}

android {
    namespace = "dev.totp.feature.authenticator"
}

dependencies {
    implementation(project(":core:crypto"))
}
