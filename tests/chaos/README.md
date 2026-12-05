# Network chaos scenarios

Automated coverage lives in `shared` commonTest (`NetworkChaosTest`) via Ktor MockEngine:

| Scenario | Automated | Notes |
|----------|-----------|-------|
| High latency Top10 (~1.5s) | Yes | Soft success / Available |
| Connection reset Top10 / Ping | Yes | `Unavailable` / false |
| HTTP 500 / 503 Top10 | Yes | `Unavailable` |
| HTTP 401 mid-session | Yes | `SessionUnauthorizedHandler` |
| PlaybackInfo disconnect | Yes | Exception surfaces |
| Wi-Fi ↔ LTE handover | Manual | See checklist below |
| Mid-buffer stream drop | Manual + player | Android Exo/MPV reconnect ladder |

WireMock delay/fail stubs for Docker: `tests/docker/wiremock/mappings/tmdb-slow.json`, `tmdb-500.json`.

## Manual: NetworkHandoverManualChecklist

Device under test: phone or tablet with Wi-Fi + mobile data.

1. Start playback (Direct Play preferred) on Wi-Fi.
2. After ~30s buffered, disable Wi-Fi (force LTE) without leaving the player.
3. Expect: brief stall, then resume or network reconnect overlay (~60s probes) — **not** an immediate crash.
4. Re-enable Wi-Fi mid-playback; expect recovery without logout.
5. Toggle airplane mode for 5s during buffer; expect reconnect or clean exit with error, not freeze.
6. Repeat on Android TV emulator/device if possible (Ethernet unplug / disable network).

**Known product gap:** clients do not register `ConnectivityManager.NetworkCallback`; recovery is timeout/player driven.
