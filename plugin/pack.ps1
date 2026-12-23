# Packs drop-in folder + repository zip/manifest for Jellyfin.
# Output:
#   plugin/FinStream/{dll, meta.json}           - copy into Jellyfin plugins/
#   plugin/repository/FinStream_x.y.z.w.zip     - catalog install package
#   plugin/repository/manifest.json             - host this folder over HTTP as a plugin repo
$ErrorActionPreference = "Stop"

$version = "1.2.5.0"
$targetAbi = "10.11.11.0"
$changelog = "1.2.5.0: Update the plugin from Dashboard API tab using the GitHub Release channel. Series Top 10 pages tv/popular until 10 library matches."
$guid = "a7c3e8f1-4b2d-4e9a-9c1f-8d6e5a4b3c2d"
$dllName = "Jellyfin.Plugin.FinStream.dll"
$zipName = "FinStream_$version.zip"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$project = Join-Path $root "FinStream.Plugin\FinStream.Plugin.csproj"
$outDir = Join-Path $root "FinStream"
$repoDir = Join-Path $root "repository"
$builtDll = Join-Path $root "FinStream.Plugin\bin\Release\net9.0\$dllName"
$metaJson = Join-Path $outDir "meta.json"
$zipPath = Join-Path $repoDir $zipName
$repoManifest = Join-Path $repoDir "manifest.json"

# sourceUrl must be an absolute HTTP(S) URL once you host plugin/repository/.
# Replace HOST_BASE before adding the repo in Jellyfin Dashboard.
$hostBasePlaceholder = "https://YOUR_HOST/finstream-plugin-repo"

Write-Host "Building FinStream plugin (Release)..."
dotnet build $project -c Release --nologo
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

if (-not (Test-Path $builtDll)) {
    Write-Error "Build succeeded but DLL not found: $builtDll"
}

New-Item -ItemType Directory -Force -Path $outDir | Out-Null
New-Item -ItemType Directory -Force -Path $repoDir | Out-Null
Copy-Item -Path $builtDll -Destination (Join-Path $outDir $dllName) -Force

# Always rewrite meta.json with Active status (never ship Malfunctioned from a prior server).
$timestamp = (Get-Date).ToUniversalTime().ToString("o")
$meta = [ordered]@{
    category    = "General"
    changelog   = $changelog
    description = "Admin-only browse layout and server-side TMDB Top 10 for FinStream clients."
    guid        = $guid
    name        = "FinStream"
    overview    = "Server-side browse layout and Top 10 for FinStream"
    owner       = "finstream"
    targetAbi   = $targetAbi
    timestamp   = $timestamp
    version     = $version
    status      = "Active"
    autoUpdate  = $false
    assemblies  = @($dllName)
}
# Jellyfin 12 rejects UTF-8 BOM in meta.json ('0xEF' is an invalid start of a value).
$utf8NoBom = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllText($metaJson, ($meta | ConvertTo-Json -Depth 6), $utf8NoBom)

# Zip contents must be dll + meta.json at archive root (Jellyfin extract layout).
if (Test-Path $zipPath) {
    Remove-Item $zipPath -Force
}
$dllOut = Join-Path $outDir $dllName
Compress-Archive -Path @($dllOut, $metaJson) -DestinationPath $zipPath -CompressionLevel Optimal

$hash = (Get-FileHash -Path $zipPath -Algorithm MD5).Hash.ToLowerInvariant()
$sourceUrl = "$hostBasePlaceholder/$zipName"
$manifestTimestamp = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

$manifestPlugin = [ordered]@{
    guid        = $guid
    name        = "FinStream"
    description = "Admin-only browse layout and server-side TMDB Top 10 for FinStream clients."
    overview    = "Server-side browse layout and Top 10 for FinStream"
    owner       = "finstream"
    category    = "General"
    versions    = @(
        [ordered]@{
            version   = $version
            changelog = $changelog
            targetAbi = $targetAbi
            sourceUrl = $sourceUrl
            checksum  = $hash
            timestamp = $manifestTimestamp
        }
    )
}

# Root must be a JSON array (Jellyfin plugin repository format).
$manifestJson = ConvertTo-Json -InputObject @($manifestPlugin) -Depth 6
if (-not $manifestJson.TrimStart().StartsWith("[")) {
    $manifestJson = "[$manifestJson]"
}
[System.IO.File]::WriteAllText($repoManifest, $manifestJson, $utf8NoBom)

Write-Host "Packed drop-in: $outDir"
Write-Host "Packed repo zip: $zipPath"
Write-Host "MD5: $hash"
Write-Host "Edit sourceUrl host in $repoManifest (replace YOUR_HOST), host plugin/repository/ over HTTP,"
Write-Host "then add that manifest.json URL under Dashboard -> Plugins -> Repositories."
Get-ChildItem $outDir | Format-Table Name, Length, LastWriteTime
Get-ChildItem $repoDir | Format-Table Name, Length, LastWriteTime
