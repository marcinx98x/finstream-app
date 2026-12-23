import java.net.URI
import java.util.zip.ZipFile
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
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

val generatedDesktopVersionDir = layout.buildDirectory.dir("generated/desktop-version")
val generateDesktopAppVersion = tasks.register("generateDesktopAppVersion") {
    val version = desktopMsiVersion
    val outputDir = generatedDesktopVersionDir
    outputs.dir(outputDir)
    doLast {
        val dir = outputDir.get().asFile
        dir.mkdirs()
        dir.resolve("app-version.txt").writeText(version)
    }
}

kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain by getting {
            resources.srcDir(generatedDesktopVersionDir)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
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

compose.desktop {
    application {
        mainClass = "com.finstream.desktop.MainKt"

        // Release packaging must keep ServiceLoader providers (Ktor, SLF4J). ProGuard
        // 7.2.2 bundled with Compose 1.7.3 also cannot read Java 21 class files.
        buildTypes.release.proguard {
            isEnabled.set(false)
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "FinStream"
            packageVersion = desktopMsiVersion
            description = "Jellyfin client with FinStream UI"
            vendor = "FinStream"
            // DesktopStreamProxy uses com.sun.net.httpserver.HttpServer.
            modules("jdk.httpserver")

            windows {
                menu = true
                menuGroup = "FinStream"
                shortcut = true
                iconFile.set(project.file("icon.ico"))
                // Constant across releases — enables RemoveExistingProducts on upgrade.
                upgradeUuid = "a7c3e9f1-5b2d-4e8a-9c6f-1d4a8b0e7f32"
            }

            // prepareBundledVlc fills windows-x64/vlc before this Sync runs.
            appResourcesRootDir.set(project.layout.buildDirectory.dir("vlc-app-resources"))
        }
    }
}

// VLC is not installed on the playback PC. Ship libvlc with the app so the
// in-window player works without a separate VLC install. Binaries stay in build/.
val vlcVersion = "3.0.21"
val vlcZipUrl = "https://download.videolan.org/pub/videolan/vlc/$vlcVersion/win64/vlc-$vlcVersion-win64.zip"

val downloadBundledVlc = tasks.register("downloadBundledVlc") {
    val zip = layout.buildDirectory.file("vlc/vlc-$vlcVersion-win64.zip")
    outputs.file(zip)
    doLast {
        val dest = zip.get().asFile
        if (vlcZipContainsLibvlc(dest)) return@doLast
        dest.parentFile.mkdirs()
        if (dest.exists()) dest.delete()
        val connection = URI(vlcZipUrl).toURL().openConnection() as java.net.HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 30_000
        connection.readTimeout = 180_000
        connection.inputStream.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
        check(vlcZipContainsLibvlc(dest)) { "Downloaded VLC archive does not contain libvlc.dll" }
    }
}

val prepareBundledVlc = tasks.register("prepareBundledVlc") {
    dependsOn(downloadBundledVlc)
    val zip = layout.buildDirectory.file("vlc/vlc-$vlcVersion-win64.zip")
    val dest = layout.buildDirectory.dir("vlc-app-resources/windows-x64/vlc")
    inputs.file(zip)
    outputs.dir(dest)
    doLast {
        val root = dest.get().asFile
        root.deleteRecursively()
        root.mkdirs()
        ZipFile(zip.get().asFile).use { archive ->
            val entries = archive.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val relative = vlcArchiveRelativePath(entry.name) ?: continue
                val out = root.resolve(relative)
                out.parentFile.mkdirs()
                archive.getInputStream(entry).use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        check(root.resolve("libvlc.dll").isFile) { "libvlc.dll missing after extracting VLC" }
        check(root.resolve("libvlccore.dll").isFile) { "libvlccore.dll missing after extracting VLC" }
        check(root.resolve("plugins").isDirectory) { "VLC plugins directory missing after extracting VLC" }
        check(root.resolve("vlc-cache-gen.exe").isFile) { "vlc-cache-gen.exe missing after extracting VLC" }
        // First pass; prepareAppResources regenerates after Sync so timestamps match the MSI.
        regenerateVlcPluginsCache(root)
    }
}

tasks.matching {
    it.name.contains("ProcessResources", ignoreCase = true) ||
        it.name == "desktopProcessResources"
}.configureEach {
    dependsOn(generateDesktopAppVersion)
}

tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(prepareBundledVlc)
    doLast {
        val resourcesRoot = when (this) {
            is org.gradle.api.tasks.Sync -> destinationDir
            else -> outputs.files.singleFile
        }
        regenerateVlcPluginsCache(resourcesRoot.resolve("vlc"))
    }
}

fun regenerateVlcPluginsCache(vlcRoot: java.io.File) {
    check(vlcRoot.isDirectory) { "VLC root missing: $vlcRoot" }
    val pluginsDir = vlcRoot.resolve("plugins")
    val cacheGen = vlcRoot.resolve("vlc-cache-gen.exe")
    check(pluginsDir.isDirectory) { "VLC plugins directory missing: $pluginsDir" }
    check(cacheGen.isFile) { "vlc-cache-gen.exe missing: $cacheGen" }
    val process = ProcessBuilder(cacheGen.absolutePath, pluginsDir.absolutePath)
        .directory(vlcRoot)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().readText()
    val exit = process.waitFor()
    check(exit == 0) {
        "vlc-cache-gen failed (exit $exit): ${output.take(500)}"
    }
    check(pluginsDir.resolve("plugins.dat").isFile) {
        "plugins.dat missing after vlc-cache-gen in $pluginsDir"
    }
}

fun vlcZipContainsLibvlc(file: java.io.File): Boolean {
    if (!file.isFile || file.length() < 20_000_000L) return false
    return runCatching {
        ZipFile(file).use { zip ->
            zip.entries().asSequence().any { entry ->
                entry.name.replace('\\', '/').endsWith("libvlc.dll")
            }
        }
    }.getOrDefault(false)
}

fun vlcArchiveRelativePath(entryName: String): String? {
    val normalized = entryName.replace('\\', '/').trimStart('/')
    val pluginsAt = normalized.indexOf("plugins/")
    if (pluginsAt >= 0) return normalized.substring(pluginsAt)
    val fileName = normalized.substringAfterLast('/')
    val rootFiles = setOf("libvlc.dll", "libvlccore.dll", "vlc-cache-gen.exe")
    if (fileName !in rootFiles) return null
    if (normalized.count { it == '/' } > 1) return null
    return fileName
}
