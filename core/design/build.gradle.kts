plugins {
    alias(libs.plugins.spark.android.library)
    alias(libs.plugins.spark.android.compose)
}

android {
    namespace = "dev.gearturner.sparklauncher.core.design"
}

dependencies {
    implementation(libs.compose.material.icons.extended)
    implementation(libs.materialkolor)
}
