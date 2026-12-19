plugins {
    alias(libs.plugins.spark.android.library)
    alias(libs.plugins.spark.android.compose)
}

android {
    namespace = "dev.gearturner.sparklauncher.core.design"
}

dependencies {
    implementation(libs.materialkolor)
    testImplementation(libs.robolectric)
}
