# Contract fixtures (FinStream ↔ clients)

Golden JSON payloads shared by:

- Kotlin `shared` commonTest (`ContractFixtureTest`, chaos MockEngine)
- .NET `FinStream.Plugin.Tests` (`ContractFixtureTests`)
- Docker smoke expectations

## Layout

| Path | Purpose |
|------|---------|
| `fixtures/finstream/` | Plugin companion API (`/FinStream/*`) |
| `fixtures/playback/` | Jellyfin core `PlaybackInfo` samples for Direct Play / Transcode matrix |
| `fixtures/errors/` | Soft-fail / validation error shapes |

Fixtures use camelCase (plugin default). `top10-pascal.json` verifies Kotlin `@JsonNames` aliases.

**Secrets rule:** BrowseConfig fixtures must never contain `tmdbApiKey`, `tvdbApiKey`, or `tvdbPin`.
