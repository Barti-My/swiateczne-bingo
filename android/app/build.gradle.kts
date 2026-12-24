plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "pl.bingo.swiateczne"
    compileSdk = 36
    defaultConfig {
        applicationId = "pl.bingo.swiateczne"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }
    buildTypes {
        release {
            // Aplikacja jest instalowana ręcznie, poza sklepem, więc wystarcza klucz debug.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.compose.foundation:foundation:1.11.2")
    implementation("androidx.compose.material3:material3:1.4.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.11.2")
    testImplementation("androidx.test.espresso:espresso-core:3.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.11.2")
}

// Gotowa aplikacja trafia do głównego folderu, skąd pobierają ją telefony.
tasks.matching { it.name == "assembleRelease" }.configureEach {
    val apk = layout.buildDirectory.file("outputs/apk/release/app-release.apk").get().asFile
    val cel = rootProject.file("../swiateczne-bingo.apk")
    doLast { apk.copyTo(cel, overwrite = true) }
}
