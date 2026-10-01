import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(project(":shared"))
                implementation(project(":core:designsystem"))
                implementation(libs.koin.core)
                implementation(libs.coil.compose)
                implementation(libs.coil.network.ktor)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.ktor.client.cio)
                implementation("uk.co.caprica:vlcj:4.8.3")
            }
        }
    }
}

// MSI replaces a previous install only when ProductVersion increases (same upgradeUuid).
// Bump automatically on each packageMsi / packageReleaseMsi so reinstalls aren't needed.
fun nextDesktopMsiVersion(): String {
    val versionFile = file("msi-build-version.txt")
    val current = versionFile.takeIf { it.exists() }?.readText()?.trim().orEmpty()
    val parts = current.split('.').mapNotNull { it.toIntOrNull() }
    var major = (parts.getOrNull(0) ?: 1).coerceIn(1, 255)
    var minor = (parts.getOrNull(1) ?: 0).coerceIn(0, 255)
    var patch = (parts.getOrNull(2) ?: 0).coerceIn(0, 255)
    patch += 1
    if (patch > 255) {
        patch = 0
        minor += 1
    }
    if (minor > 255) {
        minor = 0
        major = (major + 1).coerceAtMost(255)
    }
    val next = "$major.$minor.$patch"
    versionFile.writeText(next)
    return next
}

val packagingDesktopMsi = gradle.startParameter.taskNames.any { name ->
    val t = name.substringAfterLast(':')
    t.equals("packageMsi", ignoreCase = true) ||
        t.equals("packageReleaseMsi", ignoreCase = true)
}

// -Pfinstream.desktopVersion=X.Y.Z pins the version (e.g. a major bump); later builds auto-bump from it.
val pinnedDesktopVersion = providers.gradleProperty("finstream.desktopVersion").orNull?.trim()

val desktopMsiVersion = if (!pinnedDesktopVersion.isNullOrEmpty()) {
    require(Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}""").matches(pinnedDesktopVersion)) {
        "finstream.desktopVersion must be MAJOR.MINOR.PATCH, got '$pinnedDesktopVersion'"
    }
    if (packagingDesktopMsi) file("msi-build-version.txt").writeText(pinnedDesktopVersion)
    pinnedDesktopVersion
} else if (packagingDesktopMsi) {
    nextDesktopMsiVersion()
} else {
    file("msi-build-version.txt").takeIf { it.exists() }?.readText()?.trim() ?: "1.0.1"
}

compose.desktop {
    application {
        mainClass = "com.finstream.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "FinStream"
            packageVersion = desktopMsiVersion
            description = "Jellyfin client with FinStream UI"
            vendor = "FinStream"

            windows {
                menu = true
                menuGroup = "FinStream"
                shortcut = true
                iconFile.set(project.file("icon.ico"))
                // Constant across releases — enables RemoveExistingProducts on upgrade.
                upgradeUuid = "a7c3e9f1-5b2d-4e8a-9c6f-1d4a8b0e7f32"
            }
        }
    }
}
