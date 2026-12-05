#Requires -Version 5.1
<#
.SYNOPSIS
  Smoke checks against the local Jellyfin test container (+ optional WireMock).

.NOTES
  First run: complete Jellyfin startup wizard in the browser (http://localhost:8096),
  then set -Username/-Password (or env FINSTREAM_TEST_USER / FINSTREAM_TEST_PASSWORD).
#>
param(
    [string]$BaseUrl = "http://localhost:8096",
    [string]$Username = $env:FINSTREAM_TEST_USER,
    [string]$Password = $env:FINSTREAM_TEST_PASSWORD,
    [string]$WireMockUrl = "http://localhost:8089"
)

$ErrorActionPreference = "Stop"

function Write-Step([string]$msg) { Write-Host "==> $msg" -ForegroundColor Cyan }
function Fail([string]$msg) { Write-Host "FAIL: $msg" -ForegroundColor Red; exit 1 }

Write-Step "Public system info"
try {
    $info = Invoke-RestMethod -Uri "$BaseUrl/System/Info/Public" -Method Get -TimeoutSec 15
    Write-Host "Server: $($info.ServerName) / $($info.Version)"
} catch {
    Fail "Jellyfin not reachable at $BaseUrl. Start compose and finish wizard first. $_"
}

Write-Step "WireMock health (optional)"
try {
    $wm = Invoke-WebRequest -Uri "$WireMockUrl/__admin/mappings" -Method Get -TimeoutSec 5
    Write-Host "WireMock mappings HTTP $($wm.StatusCode)"
} catch {
    Write-Host "WireMock not reachable (ok for Jellyfin-only smoke): $_" -ForegroundColor Yellow
}

if ([string]::IsNullOrWhiteSpace($Username) -or [string]::IsNullOrWhiteSpace($Password)) {
    Write-Host "No credentials set — skipping authenticated FinStream checks." -ForegroundColor Yellow
    Write-Host "Set FINSTREAM_TEST_USER / FINSTREAM_TEST_PASSWORD or -Username/-Password."
    exit 0
}

Write-Step "Authenticate"
$authBody = @{ Username = $Username; Pw = $Password } | ConvertTo-Json
$authHeaders = @{
    "Content-Type"  = "application/json"
    "Authorization" = 'MediaBrowser Client="FinStream Smoke", Device="CI", DeviceId="finstream-smoke", Version="0.0.0"'
}
$auth = Invoke-RestMethod -Uri "$BaseUrl/Users/AuthenticateByName" -Method Post -Headers $authHeaders -Body $authBody
$token = $auth.AccessToken
if ([string]::IsNullOrWhiteSpace($token)) { Fail "No AccessToken in auth response" }
$userId = $auth.User.Id
$isAdmin = [bool]$auth.User.Policy.IsAdministrator
Write-Host "User=$($auth.User.Name) admin=$isAdmin"

$apiHeaders = @{
    "Authorization" = "MediaBrowser Token=`"$token`", Client=`"FinStream Smoke`", Device=`"CI`", DeviceId=`"finstream-smoke`", Version=`"0.0.0`""
}

Write-Step "GET /FinStream/Ping"
$ping = Invoke-RestMethod -Uri "$BaseUrl/FinStream/Ping" -Headers $apiHeaders -Method Get
if (-not $ping.ok) { Fail "Ping ok!=true" }
Write-Host "Plugin version: $($ping.version)"

Write-Step "GET /FinStream/BrowseConfig (must not leak secrets)"
$browse = Invoke-RestMethod -Uri "$BaseUrl/FinStream/BrowseConfig" -Headers $apiHeaders -Method Get
$browseJson = $browse | ConvertTo-Json -Depth 8
foreach ($forbidden in @("tmdbApiKey", "tvdbApiKey", "tvdbPin", "api_key")) {
    if ($browseJson -match $forbidden) { Fail "BrowseConfig leaked '$forbidden'" }
}
Write-Host "homeSlots=$($browse.homeSlots.Count)"

Write-Step "GET /FinStream/Top10?scope=home"
$top10 = Invoke-RestMethod -Uri "$BaseUrl/FinStream/Top10?scope=home" -Headers $apiHeaders -Method Get
Write-Host "scope=$($top10.scope) itemIds=$($top10.itemIds.Count)"

Write-Step "Admin elevation check (RefreshTop10)"
try {
    Invoke-RestMethod -Uri "$BaseUrl/FinStream/RefreshTop10" -Headers $apiHeaders -Method Post | Out-Null
    if (-not $isAdmin) {
        Fail "Non-admin was allowed to POST /FinStream/RefreshTop10"
    }
    Write-Host "Admin refresh accepted"
} catch {
    $code = $_.Exception.Response.StatusCode.value__
    if (-not $isAdmin -and $code -in 401, 403) {
        Write-Host "Non-admin correctly denied ($code)"
    } elseif ($isAdmin) {
        Fail "Admin refresh failed: $_"
    } else {
        Fail "Unexpected RefreshTop10 error: $_"
    }
}

Write-Host "SMOKE OK" -ForegroundColor Green
