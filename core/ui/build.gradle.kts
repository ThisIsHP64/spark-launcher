plugins {
    alias(libs.plugins.spark.android.library)
    alias(libs.plugins.spark.android.compose)
}

android {
    namespace = "dev.gearturner.sparklauncher.core.ui"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:theme"))
    api(project(":core:icons"))
    api(project(":core:apps"))
    // the choice dialog and its choices live in the design language, and callers of core ui use them
    api(project(":core:design"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.compose.material.icons.extended)
}
