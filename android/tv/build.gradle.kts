plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.finstream.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.finstream.tv"
        minSdk = 24
        targetSdk = 35
        versionCode = 505
        versionName = "7.0.41-RC"

        ndk {
            // libmpv ships every ABI; only the two ARM variants matter for phones and TV boxes.
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // Not in the repo; without it the default Android debug key is used (see README).
    val tvKeystore = file("keystore/finstream-debug.keystore")
    if (tvKeystore.exists()) {
        signingConfigs {
            create("finstreamDebug") {
                storeFile = tvKeystore
                storePassword = "android"
                keyAlias = "finstream-debug"
                keyPassword = "android"
            }
        }

        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("finstreamDebug")
            }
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

    applicationVariants.all {
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            output.outputFileName = "finstream-tv-${versionName}-vc${versionCode}.apk"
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
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tvprovider)
    implementation("androidx.core:core-ktx:1.15.0")

    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.koin.compose.viewmodel)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.hls)
    implementation(libs.androidx.media3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor)
}
