$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$GradleFile = Join-Path $ProjectRoot "android\app\build.gradle.kts"
$LegacyApkPath = Join-Path $ProjectRoot "android\app\build\outputs\apk\debug\app-debug.apk"
$DistDir = Join-Path $ProjectRoot "dist"
$VersionCodePattern = 'vc(\d+)'
$PhoneVersionMajor = 3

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
        (Join-Path $ProjectRoot "android\app\build\outputs\apk\debug")
    )

    foreach ($dir in $searchDirs) {
        if (-not (Test-Path $dir)) {
            continue
        }
        Get-ChildItem $dir -Filter "finstream-app-*.apk" -ErrorAction SilentlyContinue | ForEach-Object {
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
        if ($major -ne $PhoneVersionMajor) {
            return "$PhoneVersionMajor.0.0-RC"
        }
        $minor = [int]$Matches[2]
        $patch = [int]$Matches[3] + 1
        return "$PhoneVersionMajor.$minor.$patch-RC"
    }

    return "$PhoneVersionMajor.0.0-RC"
}

function Update-PhoneGradleVersion {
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

    $debugDir = Join-Path $ProjectRoot "android\app\build\outputs\apk\debug"
    if (Test-Path $LegacyApkPath) {
        return $LegacyApkPath
    }

    $latest = Get-ChildItem $debugDir -Filter "*.apk" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($latest) {
        return $latest.FullName
    }

    return $LegacyApkPath
}

function Resolve-DistApkPath {
    param(
        [string]$VersionName,
        [string]$VersionCode
    )

    $baseName = "finstream-app-$VersionName-vc$VersionCode.apk"
    $targetPath = Join-Path $DistDir $baseName
    if (-not (Test-Path $targetPath)) {
        return $targetPath
    }

    $timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
    return Join-Path $DistDir "finstream-app-$VersionName-vc$VersionCode-$timestamp.apk"
}

Set-Location $ProjectRoot

$gradleContent = Get-Content $GradleFile -Raw
$currentVersionName = [regex]::Match($gradleContent, 'versionName = "([^"]+)"').Groups[1].Value
$currentVersionCode = [int][regex]::Match($gradleContent, 'versionCode = (\d+)').Groups[1].Value

$maxExistingCode = Get-MaxVersionCodeFromArtifacts -GradleVersionCode $currentVersionCode
$newVersionCode = $maxExistingCode + 1
$newVersionName = Get-NextPatchVersionName -CurrentVersionName $currentVersionName

Write-Host "Bumping Phone version: $currentVersionName (vc$currentVersionCode) -> $newVersionName (vc$newVersionCode)" -ForegroundColor Cyan
Update-PhoneGradleVersion -VersionCode $newVersionCode -VersionName $newVersionName

Write-Host "Building :android:app:assembleDebug..." -ForegroundColor Cyan
Write-Host "Expected: FinStream Phone $newVersionName (versionCode $newVersionCode)" -ForegroundColor DarkGray
& .\gradlew.bat :android:app:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed (exit code $LASTEXITCODE)."
}

$ApkPath = Resolve-BuiltApkPath -VersionName $newVersionName -VersionCode $newVersionCode

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK not found: $ApkPath"
}

if (-not (Test-Path $DistDir)) {
    New-Item -ItemType Directory -Path $DistDir | Out-Null
}

$DistApkPath = Resolve-DistApkPath -VersionName $newVersionName -VersionCode $newVersionCode
$expectedDistPath = Join-Path $DistDir "finstream-app-$newVersionName-vc$newVersionCode.apk"
if ($DistApkPath -ne $expectedDistPath) {
    Write-Host "dist already contains vc$newVersionCode - saving with unique suffix." -ForegroundColor Yellow
}
Copy-Item -Path $ApkPath -Destination $DistApkPath

$sizeMb = [math]::Round((Get-Item $DistApkPath).Length / 1MB, 1)

Write-Host ""
Write-Host "Build OK: FinStream Phone $newVersionName (versionCode $newVersionCode), $sizeMb MB" -ForegroundColor Green
Write-Host ""
Write-Host "New APK:" -ForegroundColor Cyan
Write-Host "  $DistApkPath" -ForegroundColor Green
Write-Host ""
Write-Host "Install on phone:" -ForegroundColor Cyan
Write-Host "  adb install `"$DistApkPath`""
Write-Host ""
