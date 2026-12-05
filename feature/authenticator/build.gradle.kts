plugins {
    id("binar.android.feature")
}

android {
    namespace = "dev.binar.feature.authenticator"
}

dependencies {
    implementation(project(":core:crypto"))
}
