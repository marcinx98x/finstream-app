plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.finstream.ui"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":core:designsystem"))
    implementation(project(":android:core"))

    implementation(platform("androidx.compose:compose-bom:${libs.versions.compose.bom.get()}"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.navigation.compose)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // libmpv declares minSdk 26; the MPV engine is gated behind a runtime API check so the
    // module can stay on 24. See the tools:overrideLibrary entries in the app manifests.
    implementation(libs.libmpv)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)

    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
}
