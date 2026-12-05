import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.library)
}

val generateDevDefaults by tasks.registering {
    description = "Generates DevDefaultsLocal from root local.properties (gitignored secrets)."
    val outputDir = layout.buildDirectory.dir("generated/devDefaults/kotlin")
    val localPropsFile = rootProject.file("local.properties")
    // -Pfinstream.publicBuild=true: builds meant for distribution must not embed local.properties values.
    val publicBuild = providers.gradleProperty("finstream.publicBuild").map { it.toBoolean() }.orElse(false)
    inputs.file(localPropsFile).optional()
    inputs.property("publicBuild", publicBuild)
    outputs.dir(outputDir)

    doLast {
        val props = Properties()
        if (!publicBuild.get() && localPropsFile.exists()) {
            localPropsFile.reader(Charsets.UTF_8).use { props.load(it) }
        }
        fun prop(key: String): String = props.getProperty(key, "").orEmpty().trim()
        fun esc(value: String): String = buildString {
            value.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    '$' -> append("\\$")
                    else -> append(ch)
                }
            }
        }
        val server = esc(prop("finstream.jellyfin.server"))
        val tmdb = esc(prop("finstream.tmdb.api.key"))
        val youtube = esc(prop("finstream.youtube.api.key"))
        val tvdb = esc(prop("finstream.tvdb.api.key"))
        val tvdbPin = esc(prop("finstream.tvdb.pin"))
        val dir = outputDir.get().asFile.resolve("com/finstream/shared/settings")
        dir.mkdirs()
        dir.resolve("DevDefaultsLocal.kt").writeText(
            """
            |package com.finstream.shared.settings
            |
            |/** Generated from local.properties - do not edit or commit. */
            |internal object DevDefaultsLocal {
            |    const val JELLYFIN_SERVER_URL: String = "$server"
            |    const val TMDB_API_KEY: String = "$tmdb"
            |    const val YOUTUBE_API_KEY: String = "$youtube"
            |    const val TVDB_API_KEY: String = "$tvdb"
            |    const val TVDB_PIN: String = "$tvdbPin"
            |}
            |
            """.trimMargin(),
            Charsets.UTF_8,
        )
    }
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
                }
            }
        }
    }

    jvm("desktop")

    sourceSets {
        commonMain {
            kotlin.srcDir(generateDevDefaults.map { it.outputs.files.singleFile })
            dependencies {
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.client.websockets)
                implementation(libs.ktor.serialization.json)
                implementation(libs.ktor.client.logging)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.datetime)
                implementation(libs.koin.core)
            }
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.androidx.security.crypto)
        }
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.cio)
            }
        }
        commonTest {
            resources.srcDir(rootProject.file("tests/contracts/fixtures"))
            dependencies {
                implementation(kotlin("test"))
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.json)
                implementation(libs.kotlinx.serialization.json)
                implementation("io.ktor:ktor-client-mock:${libs.versions.ktor.get()}")
            }
        }
    }
}

android {
    namespace = "com.finstream.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
