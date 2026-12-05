plugins {
    id("binar.android.feature")
}

android {
    namespace = "dev.binar.feature.settings"
}

dependencies {
    implementation(project(":core:crypto"))
    implementation(libs.androidx.activity.compose)
}
