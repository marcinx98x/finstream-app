param(
    [string]$Device = "",
    [switch]$Fresh
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$GradleFile = Join-Path $ProjectRoot "android\tv\build.gradle.kts"
$PackageId = "com.finstream.tv"

function Resolve-BuiltApkPath {
    $versionName = (Select-String -Path $GradleFile -Pattern 'versionName = "([^"]+)"').Matches[0].Groups[1].Value
    $versionCode = (Select-String -Path $GradleFile -Pattern 'versionCode = (\d+)').Matches[0].Groups[1].Value
    $debugDir = Join-Path $ProjectRoot "android\tv\build\outputs\apk\debug"
    $versionedPath = Join-Path $debugDir "finstream-tv-$versionName-vc$versionCode.apk"
    if (Test-Path $versionedPath) {
        return $versionedPath
    }
    $legacyPath = Join-Path $debugDir "tv-debug.apk"
    if (Test-Path $legacyPath) {
        return $legacyPath
    }
    $latest = Get-ChildItem $debugDir -Filter "*.apk" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($latest) {
        return $latest.FullName
    }
    return $versionedPath
}

$ApkPath = Resolve-BuiltApkPath

Set-Location $ProjectRoot

Write-Host "Building :android:tv:assembleDebug..." -ForegroundColor Cyan
& .\gradlew.bat :android:tv:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed (exit code $LASTEXITCODE)."
}

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK not found: $ApkPath"
}

if ($Device) {
    Write-Host "Connecting to $Device..." -ForegroundColor Cyan
    & adb connect $Device
    if ($LASTEXITCODE -ne 0) {
        Write-Error "adb connect failed."
    }
}

$devices = & adb devices | Select-String "device$"
if (-not $devices) {
    Write-Error "No adb device found. Connect TV via USB or use -Device '192.168.x.x:5555'."
}

function Install-Apk {
    param([string[]]$AdbArgs)
    $output = & adb @AdbArgs 2>&1 | Out-String
    Write-Host $output
    if ($output -match "INSTALL_FAILED_([A-Z_]+)") {
        Write-Host ("adb error: INSTALL_FAILED_" + $Matches[1]) -ForegroundColor Yellow
    }
    return ($LASTEXITCODE -eq 0) -and ($output -notmatch "Failure|INSTALL_FAILED")
}

if ($Fresh) {
    Write-Host "Fresh install: uninstalling $PackageId first..." -ForegroundColor Yellow
    & adb uninstall $PackageId 2>&1 | Out-Null
    $installed = Install-Apk @("install", $ApkPath)
} else {
    Write-Host "Installing $ApkPath (replace)..." -ForegroundColor Cyan
    $installed = Install-Apk @("install", "-r", $ApkPath)

    if (-not $installed) {
        Write-Host "Replace install failed (likely signature mismatch) — uninstalling $PackageId and retrying..." -ForegroundColor Yellow
        & adb uninstall $PackageId 2>&1 | Out-Null
        $installed = Install-Apk @("install", $ApkPath)
    }
}

if (-not $installed) {
    Write-Error @"
Installation failed.

Common fixes:
  adb uninstall $PackageId
  adb install `"$ApkPath`"

Use FinStream TV APK only (not app-debug.apk). Pendrive file: dist\finstream-tv-*-vc*.apk
For a clean reinstall (signature mismatch):
  .\scripts\install-tv-debug.ps1 -Fresh
For TV over Wi-Fi: enable Network debugging, then run:
  .\scripts\install-tv-debug.ps1 -Device `"192.168.x.x:5555`"
"@
}

$versionName = (Select-String -Path (Join-Path $ProjectRoot "android\tv\build.gradle.kts") -Pattern 'versionName = "([^"]+)"').Matches[0].Groups[1].Value
Write-Host ""
Write-Host "Success: FinStream TV $versionName installed." -ForegroundColor Green
Write-Host "APK: $ApkPath"
