# Android / Desktop player smoke (manual + device lab)

Automated CI covers **decision matrix** only (`PlayMethodDecisionMatrixTest`): Direct Play vs HLS URL selection from PlaybackInfo fixtures. Hardware decode must be validated on devices.

## Codec matrix (manual)

| Asset | Android ExoPlayer | Android MPV | Desktop VLC | Expectation |
|-------|-------------------|-------------|-------------|-------------|
| H.264 + AAC MP4 | Direct Play | Direct Play | Direct Play | `/Videos/{id}/stream` |
| HEVC MKV | Device-dependent → fallback MPV/HLS | Prefer software/HW | Direct Play | Ladder / Direct |
| AV1 MKV | Often force HLS | May Direct | Direct Play | Transcode on weak Android |
| TrueHD / DTS audio | Often HLS | May Direct | Direct | Transcode audio or Direct |
| External SRT/VTT | Sidecar VTT URL | Sidecar | Sidecar | Overlay works |
| Embedded PGS | Embed / burn via transcode | Embed | Embed | Readable subs |

## How to run smoke samples

1. Place short sample files in a Jellyfin library on the test server (Docker or lab).
2. Phone: `.\gradlew.bat :android:app:installDebug` then open each title.
3. TV: `.\scripts\install-tv-debug.ps1`
4. Desktop: `.\gradlew.bat :desktop:app:run`
5. In player settings, cycle `PlaybackMode`: AUTO → DIRECT_ONLY → FORCE_TRANSCODE and confirm URL / PlayMethod label.

## Fallback ladder (Android)

On decoder error: ExoPlayer → MPV → forced HLS. On network: reconnect probes then resume. Document any deviation.

## Hardening regression (TV + mobile)

After the hardening pass, verify:

1. Wrong TMDB key does **not** log out of Jellyfin.
2. Episode still starts if Next Episode lookup fails.
3. Home / app switch pauses audio (not PiP).
4. Back from player returns immediately even offline.
5. Self-signed Jellyfin: browse + Exo stream work with insecure TLS enabled.
6. Kill Wi‑Fi mid-MPV play: treat as network error, not auto-next.
7. Reconnect network: browse reloads without force-killing the app.
