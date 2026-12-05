plugins {
    id("binar.android.feature")
}

android {
    namespace = "dev.binar.feature.scanner"
}

dependencies {
    implementation(project(":core:crypto"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.mlkit.vision)
    implementation(libs.mlkit.barcode.scanning)
}
