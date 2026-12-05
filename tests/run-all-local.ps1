#Requires -Version 5.1
<#
.SYNOPSIS
  Runs FinStream automated test suites locally (plugin .NET + shared KMP).

.PARAMETER IncludeDockerSmoke
  Also bring up docker compose and run smoke.ps1 (requires Docker + wizard credentials).

.PARAMETER SkipPlugin
  Skip `dotnet test` for FinStream.Plugin.Tests.

.PARAMETER SkipShared
  Skip Gradle `:shared:desktopTest`.
#>
param(
    [switch]$IncludeDockerSmoke,
    [switch]$SkipPlugin,
    [switch]$SkipShared
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Find-JavaHome {
    $candidates = @(
        (Join-Path $root ".tools\jdk-21"),
        (Join-Path $root ".tools\jdk"),
        $env:JAVA_HOME
    )
    foreach ($c in $candidates) {
        if (-not [string]::IsNullOrWhiteSpace($c) -and (Test-Path (Join-Path $c "bin\java.exe"))) {
            return (Resolve-Path $c).Path
        }
    }
    return $null
}

$failed = $false

if (-not $SkipPlugin) {
    Write-Host "==> Plugin tests (dotnet)" -ForegroundColor Cyan
    dotnet test (Join-Path $root "plugin\FinStream.Plugin.Tests\FinStream.Plugin.Tests.csproj") -c Release --nologo
    if ($LASTEXITCODE -ne 0) { $failed = $true }
}

if (-not $SkipShared) {
    Write-Host "==> Shared KMP desktop tests (Gradle)" -ForegroundColor Cyan
    $javaHome = Find-JavaHome
    if ($null -eq $javaHome) {
        Write-Host "JAVA_HOME not found (.tools/jdk-21). Skipping Gradle tests." -ForegroundColor Yellow
        $failed = $true
    } else {
        $env:JAVA_HOME = $javaHome
        $env:PATH = "$javaHome\bin;$env:PATH"
        & (Join-Path $root "gradlew.bat") ":shared:desktopTest" "--console=plain"
        if ($LASTEXITCODE -ne 0) { $failed = $true }
    }
}

if ($IncludeDockerSmoke) {
    Write-Host "==> Docker compose up + smoke" -ForegroundColor Cyan
    docker compose -f (Join-Path $root "tests\docker\docker-compose.yml") up -d
    if ($LASTEXITCODE -ne 0) {
        $failed = $true
    } else {
        Start-Sleep -Seconds 15
        & (Join-Path $root "tests\docker\smoke.ps1")
        if ($LASTEXITCODE -ne 0) { $failed = $true }
    }
}

if ($failed) {
    Write-Host "ONE OR MORE SUITES FAILED" -ForegroundColor Red
    exit 1
}
Write-Host "ALL REQUESTED SUITES PASSED" -ForegroundColor Green
