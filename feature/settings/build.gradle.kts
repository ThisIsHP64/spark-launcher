plugins {
    alias(libs.plugins.spark.feature)
}

android {
    namespace = "dev.gearturner.sparklauncher.feature.settings"
}

dependencies {
    implementation(project(":core:apps"))
    implementation(project(":core:icons"))
    implementation(libs.androidx.activity.compose)
    // the about page replays the introduction
    implementation(project(":feature:onboarding"))
}
