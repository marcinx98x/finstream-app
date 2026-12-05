# FinStream — testing guide

Automated test harness for the FinStream ecosystem: **Jellyfin plugin (C#/.NET)** + **KMP clients** (Android TV, mobile, desktop). Production plugin/client sources are not modified by this harness.

> **Architecture note:** The FinStream plugin does **not** serve IPTV/video bitstreams. It exposes browse/metadata helpers (`BrowseConfig`, `Top10`, `Genres`, collections, `MovieSimilar`). Playback (Direct Play / HLS transcode) is Jellyfin core + client players (ExoPlayer/MPV/VLC).

---

## Layout

```
tests/
  contracts/fixtures/     Golden JSON (plugin + PlaybackInfo) — shared by .NET & Kotlin
  docker/                 jellyfin:10.11.11 + WireMock compose + smoke.ps1
  chaos/                  Network chaos notes + Wi-Fi/LTE manual checklist
  android-player-smoke/   Device-lab codec / player checklist
  run-all-local.ps1       One-shot local runner
plugin/FinStream.Plugin.Tests/   xUnit + Moq + WireMock.Net
shared/src/commonTest/           Contract, chaos MockEngine, play-method matrix
README_JELLYFIN_TESTING.md       This file
```

---

## Prerequisites

| Tool | Used for |
|------|----------|
| .NET SDK 9 | Plugin unit/contract tests |
| JDK 21 (repo ships `.tools/jdk-21`) | Gradle `:shared:desktopTest` |
| Docker Desktop (optional) | Jellyfin + WireMock smoke |
| PowerShell 5.1+ | `run-all-local.ps1`, `smoke.ps1` |

Build the plugin drop-in before Docker smoke:

```powershell
powershell -ExecutionPolicy Bypass -File plugin\pack.ps1
```

---

## Run tests

### All automated (recommended)

```powershell
pwsh -File tests\run-all-local.ps1
# optional integration:
pwsh -File tests\run-all-local.ps1 -IncludeDockerSmoke
```

### Plugin only

```powershell
dotnet test plugin\FinStream.Plugin.Tests\FinStream.Plugin.Tests.csproj -c Release
```

Covers:

- `[Authorize]` vs `Policies.RequiresElevation` on admin endpoints
- BrowseConfig never serializes TMDB/TVDB secrets
- Golden fixture deserialization (contract)
- Soft-fail empty payloads / 400 error shapes
- Concurrent `Top10CacheStore` Set/Get (no deadlock)
- TMDB HTTP 500 / 404 / slow upstream via WireMock (host rewrite)

### Shared clients (contract + chaos + playback matrix)

```powershell
$env:JAVA_HOME = (Resolve-Path .\.tools\jdk-21).Path
.\gradlew.bat :shared:desktopTest
```

Key classes:

- `ContractFixtureTest` — golden JSON ↔ Kotlin DTOs
- `NetworkChaosTest` — latency, reset, 401/5xx via MockEngine
- `PlayMethodDecisionMatrixTest` — Direct Play / DirectStream / Transcode URL rules

Existing unit suite under `shared/src/commonTest` remains unchanged.

### Docker smoke

```powershell
docker compose -f tests\docker\docker-compose.yml up -d
# Complete Jellyfin wizard once at http://localhost:8096
$env:FINSTREAM_TEST_USER = "admin"
$env:FINSTREAM_TEST_PASSWORD = "..."
pwsh -File tests\docker\smoke.ps1
docker compose -f tests\docker\docker-compose.yml down -v
```

Smoke checks: public info, `/FinStream/Ping`, BrowseConfig secret leak scan, Top10, admin elevation on `POST /RefreshTop10`.

WireMock (`localhost:8089`) stubs TMDB/TVDB-shaped responses for chaos experiments. The plugin hardcodes `api.themoviedb.org`; in-process WireMock in .NET tests rewrites the host. Docker WireMock is for manual/proxy experiments and documented delay/fail mappings.

---

## Contract surface (plugin ↔ apps)

| Endpoint | Auth | Client expectation |
|----------|------|--------------------|
| `GET /FinStream/Ping` | User | 2xx ⇒ plugin present |
| `GET /FinStream/BrowseConfig` | User | Layout only — **no** API keys |
| `GET /FinStream/Top10?scope=` | User | Ordered `itemIds`; soft-fail → empty/200 server-side; client `Unavailable` on transport fail |
| `GET /FinStream/Genres?lang=` | User | Merged genre groups |
| `GET /FinStream/MovieSimilar` | User | Library-mapped ids (may be empty) |
| `GET /FinStream/MovieCollection` / `SeriesCollection` | User | `{ title, itemIds }` |
| `POST /FinStream/RefreshTop10` | **Admin** | Expensive full refresh |
| `GET /FinStream/Top10Status` | **Admin** | Booleans + counts (no raw keys) |

Fixtures: [`tests/contracts/fixtures`](tests/contracts/fixtures).

Playback contracts use Jellyfin `PlaybackInfo` samples under `fixtures/playback/` — not plugin routes.

---

## Platform matrix

| Area | Android phone | Android TV | Desktop | Automated? |
|------|---------------|------------|---------|------------|
| Plugin JSON contract | shared | shared | shared | Yes |
| Network chaos (MockEngine) | shared | shared | shared | Yes |
| Direct Play vs Transcode decision | shared | shared | shared | Yes |
| ExoPlayer / MPV decode | device | device | — | Manual ([android-player-smoke](tests/android-player-smoke)) |
| VLC decode | — | — | device | Manual |
| Wi-Fi ↔ LTE | device | — | — | Manual ([chaos](tests/chaos)) |
| Docker Ping/auth | — | — | — | Semi-auto (`smoke.ps1`) |

---

## Architectural risks & bottlenecks (audit)

1. **Per-request `Top10RefreshService`** — refresh gates and TVDB tokens are not process-wide → concurrent lazy/admin/scheduled refreshes can stampede TMDB/TVDB and race disk caches.
2. **Full-library collection scans** with 200–250 ms delay per item → multi-hour work on large libraries; `POST /RefreshTop10` runs this on the request path.
3. **Sync disk I/O under `lock`** in cache stores (`File.ReadAllText` / `WriteAllText`) → can block Kestrel threads under write storms (covered by concurrency stress tests).
4. **No custom HttpClient timeout/retry/circuit breaker** for TMDB/TVDB (factory default ~100 s) → hung upstream holds requests; unit tests use a 3 s client to prove failure surfaces.
5. **Soft-fail HTTP 200 + empty lists** on provider errors — Jellyfin stays up, but clients may not distinguish “empty Top10” from “TMDB down” except via transport-level `Unavailable`.
6. **`MovieSimilar` / library index** rebuilt on demand (O(library) + dual TMDB calls) — hot path on detail screens.
7. **API keys in plaintext** Jellyfin plugin config (platform norm) — BrowseConfig correctly strips them (tested).
8. **No `ConnectivityManager` / NetworkCallback** on clients — Wi-Fi/LTE handover relies on player/HTTP timeouts only.
9. **Desktop `DesktopStreamProxy`** — localhost auth injector is an extra failure point for VLC Direct Play.
10. **No CI workflows yet** — run `tests/run-all-local.ps1` until GitHub Actions is added.

---

## Soft-fail policy (intentional)

Plugin GETs backed by TMDB/TVDB catch exceptions and still return **200** with empty `itemIds` where possible, so companion apps do not fall back to `CommunityRating` Top10. Contract tests lock empty payloads; chaos tests lock client `Unavailable` on transport/5xx.

---

## Related docs

- [`docs/jellyfin-api.md`](docs/jellyfin-api.md) — endpoint inventory
- [`docs/server-config.md`](docs/server-config.md) — server / plugin setup
- [`docs/ui-parity.md`](docs/ui-parity.md) — manual UI/D-pad checklist
