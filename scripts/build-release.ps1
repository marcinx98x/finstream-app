<#
Builds the downloadable release artifacts without any local.properties data:
  FinStream-TV-<ver>.apk, FinStream-Mobile-<ver>.apk, FinStream-PC-<ver>.msi, FinStream-Plugin-<ver>.zip
Output: dist/release/. Fails if a local.properties value or the local user path is found in any artifact.

Usage:
  .\scripts\build-release.ps1                       # versions from Gradle files, PC auto-bumps
  .\scripts\build-release.ps1 -DesktopVersion 2.0.0 # pin the PC (MSI) version
#>
param(
    [string]$DesktopVersion = ""
)
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot
Add-Type -AssemblyName System.IO.Compression.FileSystem

function Get-GradleVersionName([string]$gradleFile) {
    $content = Get-Content $gradleFile -Raw
    return [regex]::Match($content, 'versionName = "([^"]+)"').Groups[1].Value
}

function Get-GradleVersionCode([string]$gradleFile) {
    $content = Get-Content $gradleFile -Raw
    return [int][regex]::Match($content, 'versionCode = (\d+)').Groups[1].Value
}

function Remove-IfExists([string]$path) {
    if (Test-Path $path) { Remove-Item $path -Recurse -Force }
}

$tvVersion = Get-GradleVersionName "android\tv\build.gradle.kts"
$tvVersionCode = Get-GradleVersionCode "android\tv\build.gradle.kts"
$mobileVersion = Get-GradleVersionName "android\app\build.gradle.kts"
$mobileVersionCode = Get-GradleVersionCode "android\app\build.gradle.kts"
$pluginVersion = [regex]::Match((Get-Content "plugin\pack.ps1" -Raw), '\$version = "([^"]+)"').Groups[1].Value
$releaseDownloadBase = "https://github.com/marcinx98x/finstream-app/releases/latest/download"

# Stale outputs from private builds must never be picked up.
Remove-IfExists "android\tv\build\outputs\apk\debug"
Remove-IfExists "android\app\build\outputs\apk\debug"
Remove-IfExists "desktop\app\build\compose\binaries\main-release"
Remove-IfExists "desktop\app\build\compose\tmp\main-release"

$gradleArgs = @(
    ":android:tv:assembleDebug",
    ":android:app:assembleDebug",
    ":desktop:app:packageReleaseMsi",
    "-Pfinstream.publicBuild=true",
    "--no-daemon"
)
if ($DesktopVersion) { $gradleArgs += "-Pfinstream.desktopVersion=$DesktopVersion" }

Write-Host "Public build: TV $tvVersion, Mobile $mobileVersion, PC $(if ($DesktopVersion) { $DesktopVersion } else { 'auto' }), plugin $pluginVersion" -ForegroundColor Cyan
& .\gradlew.bat @gradleArgs
if ($LASTEXITCODE -ne 0) { throw "Gradle build failed (exit code $LASTEXITCODE)." }

& powershell -NoProfile -ExecutionPolicy Bypass -File "plugin\pack.ps1"
if ($LASTEXITCODE -ne 0) { throw "Plugin pack failed (exit code $LASTEXITCODE)." }

$tvApk = Get-ChildItem "android\tv\build\outputs\apk\debug" -Filter "*.apk" | Select-Object -First 1
$mobileApk = Get-ChildItem "android\app\build\outputs\apk\debug" -Filter "*.apk" | Select-Object -First 1
$msi = Get-ChildItem "desktop\app\build\compose\binaries\main-release\msi" -Filter "*.msi" | Select-Object -First 1
$pluginZip = Get-Item "plugin\repository\FinStream_$pluginVersion.zip"
$pluginDll = Get-Item "plugin\FinStream\Jellyfin.Plugin.FinStream.dll"
if (-not $tvApk -or -not $mobileApk -or -not $msi) { throw "Missing build output (TV/Mobile APK or MSI)." }
$pcVersion = [regex]::Match($msi.Name, '(\d+\.\d+\.\d+)').Groups[1].Value

# --- Personal data check ---
$needles = New-Object System.Collections.Generic.List[string]
$localProps = Join-Path $ProjectRoot "local.properties"
if (Test-Path $localProps) {
    foreach ($line in Get-Content $localProps) {
        if ($line -match '^\s*finstream\.[\w.]+\s*=\s*(.+?)\s*$' -and $Matches[1].Length -ge 6) {
            $needles.Add($Matches[1])
        }
    }
}
$needles.Add("Users\$env:USERNAME")
$needles.Add("Users/$env:USERNAME")

function Find-Needles([byte[]]$bytes, [string]$label) {
    $latin = [Text.Encoding]::GetEncoding(28591).GetString($bytes)
    $hits = @()
    foreach ($n in $needles) {
        $utf8 = [Text.Encoding]::GetEncoding(28591).GetString([Text.Encoding]::UTF8.GetBytes($n))
        $utf16 = [Text.Encoding]::GetEncoding(28591).GetString([Text.Encoding]::Unicode.GetBytes($n))
        if ($latin.IndexOf($utf8, [StringComparison]::OrdinalIgnoreCase) -ge 0 -or
            $latin.IndexOf($utf16, [StringComparison]::OrdinalIgnoreCase) -ge 0) {
            $hits += "$label contains '$($n.Substring(0, [Math]::Min(12, $n.Length)))...'"
        }
    }
    return $hits
}

function Find-NeedlesInZip([string]$zipPath, [string]$label) {
    $hits = @()
    $zip = [IO.Compression.ZipFile]::OpenRead($zipPath)
    try {
        foreach ($entry in $zip.Entries) {
            if ($entry.Length -eq 0 -or $entry.Name -match '\.(png|jpg|webp|so|ttf|otf)$') { continue }
            $stream = $entry.Open()
            $ms = New-Object IO.MemoryStream
            $stream.CopyTo($ms); $stream.Dispose()
            $hits += Find-Needles $ms.ToArray() "$label!$($entry.FullName)"
        }
    } finally { $zip.Dispose() }
    return $hits
}

Write-Host "Checking artifacts for local data ($($needles.Count) patterns)..." -ForegroundColor Cyan
$hits = @()
$hits += Find-NeedlesInZip $tvApk.FullName "TV APK"
$hits += Find-NeedlesInZip $mobileApk.FullName "Mobile APK"
$proguardDir = "desktop\app\build\compose\tmp\main-release\proguard"
if (Test-Path $proguardDir) {
    foreach ($jar in Get-ChildItem $proguardDir -Filter "*.jar") {
        $hits += Find-NeedlesInZip $jar.FullName "PC $($jar.Name)"
    }
}
$hits += Find-Needles ([IO.File]::ReadAllBytes($pluginDll.FullName)) "Plugin DLL"
if ($hits.Count -gt 0) {
    $hits | ForEach-Object { Write-Host "  $_" -ForegroundColor Red }
    throw "Local data found in release artifacts - nothing was copied to dist/release."
}
Write-Host "No local data found." -ForegroundColor Green

$releaseDir = Join-Path $ProjectRoot "dist\release"
Remove-IfExists $releaseDir
New-Item -ItemType Directory -Path $releaseDir | Out-Null
$tvApkName = "FinStream-TV-$tvVersion.apk"
$mobileApkName = "FinStream-Mobile-$mobileVersion.apk"
Copy-Item $tvApk.FullName (Join-Path $releaseDir $tvApkName)
Copy-Item $mobileApk.FullName (Join-Path $releaseDir $mobileApkName)
$pcMsiName = "FinStream-PC-$pcVersion.msi"
Copy-Item $msi.FullName (Join-Path $releaseDir $pcMsiName)
$pluginReleaseName = "FinStream-Plugin-$pluginVersion.zip"
$pluginReleasePath = Join-Path $releaseDir $pluginReleaseName
Copy-Item $pluginZip.FullName $pluginReleasePath
$pluginChecksum = (Get-FileHash -Path $pluginReleasePath -Algorithm MD5).Hash.ToLowerInvariant()
$pluginChangelog = [regex]::Match((Get-Content "plugin\pack.ps1" -Raw), '\$changelog = "([^"]*)"').Groups[1].Value
$pluginChangelogJson = $pluginChangelog.Replace('\', '\\').Replace('"', '\"')

$latestJson = @"
{
  "mobile": {
    "versionName": "$mobileVersion",
    "versionCode": $mobileVersionCode,
    "apkUrl": "$releaseDownloadBase/$mobileApkName",
    "changelog": ""
  },
  "tv": {
    "versionName": "$tvVersion",
    "versionCode": $tvVersionCode,
    "apkUrl": "$releaseDownloadBase/$tvApkName",
    "changelog": ""
  },
  "desktop": {
    "versionName": "$pcVersion",
    "msiUrl": "$releaseDownloadBase/$pcMsiName",
    "changelog": ""
  },
  "plugin": {
    "version": "$pluginVersion",
    "zipUrl": "$releaseDownloadBase/$pluginReleaseName",
    "checksum": "$pluginChecksum",
    "changelog": "$pluginChangelogJson"
  }
}
"@
[System.IO.File]::WriteAllText(
    (Join-Path $releaseDir "latest.json"),
    ($latestJson.Trim() + [Environment]::NewLine)
)

Write-Host ""
Write-Host "Release artifacts:" -ForegroundColor Green
Get-ChildItem $releaseDir | ForEach-Object { "  {0}  ({1:N1} MB)" -f $_.Name, ($_.Length / 1MB) }
Write-Host "Upload APKs, MSI, plugin zip, and latest.json to a GitHub Release so in-app and plugin updates can find them." -ForegroundColor DarkGray
