$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$GradleFile = Join-Path $ProjectRoot "android\tv\build.gradle.kts"
$KeystorePath = Join-Path $ProjectRoot "android\tv\keystore\finstream-debug.keystore"
$LegacyApkPath = Join-Path $ProjectRoot "android\tv\build\outputs\apk\debug\tv-debug.apk"
$DistDir = Join-Path $ProjectRoot "dist"
$VersionCodePattern = 'vc(\d+)'
$TvVersionMajor = 8

function Get-VersionCodeFromFileName {
    param([string]$FileName)
    $match = [regex]::Match($FileName, $VersionCodePattern)
    if ($match.Success) {
        return [int]$match.Groups[1].Value
    }
    return $null
}

function Get-MaxVersionCodeFromArtifacts {
    param([int]$GradleVersionCode)

    $maxCode = $GradleVersionCode

    $searchDirs = @(
        $DistDir,
        (Join-Path $ProjectRoot "android\tv\build\outputs\apk\debug")
    )

    foreach ($dir in $searchDirs) {
        if (-not (Test-Path $dir)) {
            continue
        }
        Get-ChildItem $dir -Filter "finstream-tv-*.apk" -ErrorAction SilentlyContinue | ForEach-Object {
            $code = Get-VersionCodeFromFileName $_.Name
            if ($null -ne $code -and $code -gt $maxCode) {
                $maxCode = $code
            }
        }
    }

    return $maxCode
}

function Get-NextPatchVersionName {
    param([string]$CurrentVersionName)

    # Strip optional -RC suffix before bumping patch.
    $base = $CurrentVersionName -replace '-RC$', ''
    if ($base -match '^(\d+)\.(\d+)\.(\d+)$') {
        $major = [int]$Matches[1]
        if ($major -ne $TvVersionMajor) {
            return "$TvVersionMajor.0.0-RC"
        }
        $minor = [int]$Matches[2]
        $patch = [int]$Matches[3] + 1
        return "$TvVersionMajor.$minor.$patch-RC"
    }

    return "$TvVersionMajor.0.0-RC"
}

function Update-TvGradleVersion {
    param(
        [int]$VersionCode,
        [string]$VersionName
    )

    $gradleContent = Get-Content $GradleFile -Raw
    $updated = $gradleContent -replace 'versionCode = \d+', "versionCode = $VersionCode"
    $updated = $updated -replace 'versionName = "[^"]+"', "versionName = `"$VersionName`""
    Set-Content -Path $GradleFile -Value $updated -NoNewline
}

function Resolve-BuiltApkPath {
    param(
        [string]$VersionName,
        [string]$VersionCode
    )

    $debugDir = Join-Path $ProjectRoot "android\tv\build\outputs\apk\debug"
    $versionedName = "finstream-tv-$VersionName-vc$VersionCode.apk"
    $versionedPath = Join-Path $debugDir $versionedName
    if (Test-Path $versionedPath) {
        return $versionedPath
    }
    if (Test-Path $LegacyApkPath) {
        return $LegacyApkPath
    }

    $latest = Get-ChildItem $debugDir -Filter "*.apk" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($latest) {
        return $latest.FullName
    }

    return $versionedPath
}

function Resolve-DistApkPath {
    param(
        [string]$VersionName,
        [string]$VersionCode
    )

    $baseName = "finstream-tv-$VersionName-vc$VersionCode.apk"
    $targetPath = Join-Path $DistDir $baseName
    if (-not (Test-Path $targetPath)) {
        return $targetPath
    }

    $timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
    return Join-Path $DistDir "finstream-tv-$VersionName-vc$VersionCode-$timestamp.apk"
}

function Find-ApkSigner {
    $sdkRoot = $env:ANDROID_HOME
    if (-not $sdkRoot) {
        $sdkRoot = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    }
    $buildTools = Join-Path $sdkRoot "build-tools"
    if (-not (Test-Path $buildTools)) {
        return $null
    }
    $latest = Get-ChildItem $buildTools -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $latest) {
        return $null
    }
    $candidate = Join-Path $latest.FullName "apksigner.bat"
    if (Test-Path $candidate) {
        return $candidate
    }
    return $null
}

function Verify-ApkSignature {
    param([string]$Path)

    $apksigner = Find-ApkSigner
    if ($apksigner) {
        Write-Host "Verifying APK signature (apksigner)..." -ForegroundColor Cyan
        $output = & $apksigner verify --print-certs $Path 2>&1 | Out-String
        Write-Host $output
        if ($LASTEXITCODE -ne 0) {
            Write-Error "APK signature verification failed (apksigner exit code $LASTEXITCODE)."
        }
        return
    }

    $jarsigner = Join-Path $env:JAVA_HOME "bin\jarsigner.exe"
    if (-not (Test-Path $jarsigner)) {
        Write-Host "Warning: apksigner and jarsigner not found - skipping signature verification." -ForegroundColor Yellow
        return
    }

    Write-Host "Verifying APK signature (jarsigner)..." -ForegroundColor Cyan
    $output = & $jarsigner -verify -verbose -certs $Path 2>&1 | Out-String
    Write-Host $output
    if ($LASTEXITCODE -ne 0 -or $output -match "jar is unsigned|jar verified.*Invalid") {
        Write-Error "APK signature verification failed."
    }
}

Set-Location $ProjectRoot

if (-not (Test-Path $KeystorePath)) {
    Write-Host @"
Warning: TV signing keystore not found:
  $KeystorePath

Building with the default Android debug key instead. Updates over an install signed
with a different key will fail - generate a stable keystore (see README, "TV signing key").
"@ -ForegroundColor Yellow
}

$gradleContent = Get-Content $GradleFile -Raw
$currentVersionName = [regex]::Match($gradleContent, 'versionName = "([^"]+)"').Groups[1].Value
$currentVersionCode = [int][regex]::Match($gradleContent, 'versionCode = (\d+)').Groups[1].Value

$maxExistingCode = Get-MaxVersionCodeFromArtifacts -GradleVersionCode $currentVersionCode
$newVersionCode = $maxExistingCode + 1
$newVersionName = Get-NextPatchVersionName -CurrentVersionName $currentVersionName

Write-Host "Bumping TV version: $currentVersionName (vc$currentVersionCode) -> $newVersionName (vc$newVersionCode)" -ForegroundColor Cyan
Update-TvGradleVersion -VersionCode $newVersionCode -VersionName $newVersionName

Write-Host "Building :android:tv:assembleDebug..." -ForegroundColor Cyan
Write-Host "Expected: FinStream TV $newVersionName (versionCode $newVersionCode)" -ForegroundColor DarkGray
& .\gradlew.bat :android:tv:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed (exit code $LASTEXITCODE)."
}

$ApkPath = Resolve-BuiltApkPath -VersionName $newVersionName -VersionCode $newVersionCode

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK not found: $ApkPath"
}

Verify-ApkSignature -Path $ApkPath

if (-not (Test-Path $DistDir)) {
    New-Item -ItemType Directory -Path $DistDir | Out-Null
}

$DistApkPath = Resolve-DistApkPath -VersionName $newVersionName -VersionCode $newVersionCode
$expectedDistPath = Join-Path $DistDir "finstream-tv-$newVersionName-vc$newVersionCode.apk"
if ($DistApkPath -ne $expectedDistPath) {
    Write-Host "dist already contains vc$newVersionCode - saving with unique suffix." -ForegroundColor Yellow
}
Copy-Item -Path $ApkPath -Destination $DistApkPath

$sizeMb = [math]::Round((Get-Item $DistApkPath).Length / 1MB, 1)

Write-Host ""
Write-Host "Build OK: FinStream TV $newVersionName (versionCode $newVersionCode), $sizeMb MB" -ForegroundColor Green
Write-Host ""
Write-Host "New APK (previous dist files kept):" -ForegroundColor Cyan
Write-Host "  $DistApkPath" -ForegroundColor Green
Write-Host ""
Write-Host "Gradle output (same build):" -ForegroundColor DarkGray
Write-Host "  $ApkPath"
Write-Host ""
Write-Host "Pendrive steps:" -ForegroundColor Cyan
Write-Host "  1. Skopiuj NOWY plik z dist\ na pendrive (vc$newVersionCode)."
Write-Host "  2. Na TV: menedzer plikow -> zainstaluj APK."
Write-Host "  3. Na ekranie profili sprawdz wersje: v$newVersionName"
Write-Host ""
Write-Host "Jesli update konczy sie App not installed:" -ForegroundColor Yellow
Write-Host "  -> Odinstaluj RAZ com.finstream.tv (Ustawienia TV -> Aplikacje), potem zainstaluj APK ponownie."
Write-Host "  -> Stare pliki w dist\ pozostaja - zawsze uzywaj najwyzszego vc."
Write-Host "  -> Po pierwszej reinstalacji kolejne update z tego repo przejda bez odinstalowywania."
