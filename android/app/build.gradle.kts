plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.finstream.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.finstream.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 160
        versionName = "3.0.12-RC"

        ndk {
            // libmpv ships every ABI; only the two ARM variants matter for phones and TV boxes.
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":core:designsystem"))
    implementation(project(":android:core"))
    implementation(project(":android:ui"))

    implementation(platform("androidx.compose:compose-bom:${libs.versions.compose.bom.get()}"))
    implementation(libs.androidx.activity.compose)
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation(libs.koin.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)
}
