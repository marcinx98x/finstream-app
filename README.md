# FinStream

A Jellyfin client for phone, tablet, Android TV and desktop — Kotlin Multiplatform + Jetpack Compose. Licensed under [GPL-3.0](LICENSE).

## Platforms

| Module | Platform | Description |
|---|---|---|
| `:android:app` | Phone, tablet | Main mobile app |
| `:android:tv` | Android TV **only** | Leanback launcher, D-pad (no tablet/touch mode) |
| `:desktop:app` | Windows (MSI) | Compose Desktop — **early stage** (preview, incomplete) |
| `plugin/` | Jellyfin server | Required C# plugin (row layout, Top 10, collections) |

## Screenshots

### Android TV

<table>
  <tr>
    <td><img src="docs/screenshots/tv/02-profiles.jpg" alt="Who's watching"><br><sub>Who's watching</sub></td>
    <td><img src="docs/screenshots/tv/03-login.jpg" alt="Sign in"><br><sub>Sign in</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tv/04-home.jpg" alt="Home"><br><sub>Home</sub></td>
    <td><img src="docs/screenshots/tv/05-tv-shows.jpg" alt="TV Shows"><br><sub>TV Shows</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tv/06-movies.jpg" alt="Movies"><br><sub>Movies</sub></td>
    <td><img src="docs/screenshots/tv/07-my-list.jpg" alt="My List"><br><sub>My List</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tv/08-search.jpg" alt="Search"><br><sub>Search</sub></td>
    <td><img src="docs/screenshots/tv/09-movie-details.jpg" alt="Movie details"><br><sub>Movie details</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tv/10-series-details.jpg" alt="Series details"><br><sub>Series details</sub></td>
    <td><img src="docs/screenshots/tv/11-player.jpg" alt="Player"><br><sub>Player</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tv/12-settings.jpg" alt="Settings"><br><sub>Settings</sub></td>
    <td></td>
  </tr>
</table>

### Phone

<table>
  <tr>
    <td width="25%"><img src="docs/screenshots/phone/02-profiles.jpg" alt="Who's watching"><br><sub>Who's watching</sub></td>
    <td width="25%"><img src="docs/screenshots/phone/03-home.jpg" alt="Home"><br><sub>Home</sub></td>
    <td width="25%"><img src="docs/screenshots/phone/04-tv-shows.jpg" alt="TV Shows"><br><sub>TV Shows</sub></td>
    <td width="25%"><img src="docs/screenshots/phone/05-movies.jpg" alt="Movies"><br><sub>Movies</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/phone/06-my-list.jpg" alt="My List"><br><sub>My List</sub></td>
    <td><img src="docs/screenshots/phone/07-search.jpg" alt="Search"><br><sub>Search</sub></td>
    <td><img src="docs/screenshots/phone/08-movie-details.jpg" alt="Movie details"><br><sub>Movie details</sub></td>
    <td><img src="docs/screenshots/phone/09-series-details.jpg" alt="Series details"><br><sub>Series details</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/phone/11-settings.jpg" alt="Settings"><br><sub>Settings</sub></td>
    <td colspan="3"><img src="docs/screenshots/phone/10-player.jpg" alt="Player"><br><sub>Player (landscape)</sub></td>
  </tr>
</table>

### Tablet (landscape)

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/tablet/02-profiles.jpg" alt="Who's watching"><br><sub>Who's watching</sub></td>
    <td width="50%"><img src="docs/screenshots/tablet/03-home.jpg" alt="Home"><br><sub>Home</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tablet/04-tv-shows.jpg" alt="TV Shows"><br><sub>TV Shows</sub></td>
    <td><img src="docs/screenshots/tablet/05-movies.jpg" alt="Movies"><br><sub>Movies</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tablet/06-my-list.jpg" alt="My List"><br><sub>My List</sub></td>
    <td><img src="docs/screenshots/tablet/07-search.jpg" alt="Search"><br><sub>Search</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tablet/08-movie-details.jpg" alt="Movie details"><br><sub>Movie details</sub></td>
    <td><img src="docs/screenshots/tablet/09-series-details.jpg" alt="Series details"><br><sub>Series details</sub></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/tablet/10-player.jpg" alt="Player"><br><sub>Player</sub></td>
    <td><img src="docs/screenshots/tablet/11-settings.jpg" alt="Settings"><br><sub>Settings</sub></td>
  </tr>
</table>

### Jellyfin plugin

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/plugin/01-layout.jpg" alt="Plugin row layout"><br><sub>Row layout (Home / Movies / Series)</sub></td>
    <td width="50%"><img src="docs/screenshots/plugin/02-api-keys.jpg" alt="Plugin API keys"><br><sub>Server-side API keys and Top 10 refresh</sub></td>
  </tr>
</table>

<sub>Posters, artwork and titles shown come from the author's own Jellyfin library and belong to their respective rights holders; they are not part of this project.</sub>

## Requirements

- Android Studio **Narwhal 3 Feature Drop (2025.1.3)** or newer — the project uses AGP 8.13
- JDK 17+ (the JBR 21 bundled with Android Studio works; code compiles to Java 17)
- Android SDK Platform 36 (compileSdk 36, targetSdk 35, minSdk 24)
- Jellyfin Server **10.11+** (tested with 10.11.11)
- **FinStream** plugin installed on the server + a TMDB key (see [Jellyfin plugin](#jellyfin-plugin-plugin))
- Optional: **.NET 9 SDK** or newer (to build the plugin). The Windows MSI bundles VLC; running `:desktop:app:run` from source can use a system VLC install if bundled libraries are not prepared.

Tool versions: Gradle 8.13 (wrapper), Kotlin 2.1.0, Compose Multiplatform 1.7.3, Media3 1.5.1, libmpv 1.0.0.

## Local configuration

`local.properties` is not in the repo (gitignored). Copy [`local.properties.example`](local.properties.example) → `local.properties`:

| Key | Required | Description |
|---|---|---|
| `sdk.dir` | yes, if `ANDROID_HOME` is not set | Path to the Android SDK |
| `finstream.jellyfin.server` | no | Default server URL prefilled in onboarding (dev) |
| `finstream.tmdb.api.key`, `finstream.youtube.api.key`, `finstream.tvdb.api.key`, `finstream.tvdb.pin` | no | Local dev keys (go into the generated `DevDefaultsLocal`) |

No secrets are needed to build the apps — the TMDB/TVDB keys for Top 10 and collections are kept by the plugin on the server.

## Accounts and profiles

- FinStream does **not** create accounts. Users are managed on the Jellyfin server (Dashboard → Users); the app only signs in to existing accounts.
- **Add account** lists the server's users automatically (`/Users/Public`; when the active profile is a Jellyfin administrator, also all active users, including hidden ones). Pick an avatar and enter the password.
- A manual username + password form appears only when the server exposes no users to pick from (e.g. all users are hidden from the login screen) or all of them are already added.
- Up to **5** saved accounts per server; switching between them works like profiles (Who's Watching, My List).

## Cast to TV

- Cast in FinStream is **not** Google Cast / Chromecast or DLNA. It works **only between FinStream apps**: from the phone/tablet or desktop app to **FinStream on Android TV**.
- Control goes through your Jellyfin server (remote-control sessions), so both devices must be connected to the same server.
- The TV must have the same Jellyfin account saved and the app running (Who's Watching is enough). Casting switches the TV to that profile and starts playback.
- Other Jellyfin clients, Chromecasts and smart TVs without FinStream do not appear on the device list.

## Trailers (tile previews)

Tile previews, the Home banner and the details hero play **local trailers** from your Jellyfin library only (no YouTube). Without a trailer file the poster/backdrop stays.

- Name the trailer file with the **`-trailer`** suffix, preferably as **MP4** (H.264 + AAC plays directly, without transcoding).
- Put it in the **main folder** of the movie or series (for series: the series folder, not a season folder; episodes use the series trailer).
- **Every movie must be in its own folder** — Jellyfin only attaches a `-trailer` file to the movie in the same folder.
- After adding trailers, run **Scan Library** in Jellyfin.

```text
Movies/
  Inception (2010)/
    Inception (2010).mkv
    Inception (2010)-trailer.mp4
  Dune (2021)/
    Dune (2021).mkv
    Dune (2021)-trailer.mp4
Shows/
  Breaking Bad (2008)/
    Breaking Bad-trailer.mp4
    Season 01/
      Breaking Bad S01E01.mkv
```

## Running (development)

0. Install and configure the FinStream plugin on your Jellyfin server (see [Jellyfin plugin](#jellyfin-plugin-plugin)).
1. Open the project folder in Android Studio and run Gradle Sync.
2. The `.idea/` folder is not in the repo. After a successful sync Android Studio creates the **`android.app`** (phone) and **`android.tv`** (TV) run configurations itself; if they are missing: **Run → Edit Configurations → + → Android App** and pick the `FinStream.android.app` / `FinStream.android.tv` module (in some AS versions with a `.main` suffix).
3. Run on an emulator / device, enter your Jellyfin server URL and sign in.

From the command line (Windows):

```powershell
.\gradlew.bat :android:app:installDebug    # phone / tablet (device via adb)
.\gradlew.bat :android:tv:installDebug     # Android TV
.\gradlew.bat :android:app:compileDebugKotlin :android:tv:compileDebugKotlin :shared:compileKotlinDesktop   # quick compile check
```

Details (TV emulator, adb over Wi-Fi, USB stick): [docs/QUICKSTART_ANDROID_STUDIO.md](docs/QUICKSTART_ANDROID_STUDIO.md).

### Phone / tablet

The mobile APK (`:android:app`, `com.finstream.app`) supports phones and tablets. With `smallestScreenWidthDp ≥ 600` it enables larger tiles / hero (`useLargeTiles`).

APK build (Windows) — Release Candidate:

```powershell
.\scripts\build-phone-apk.ps1
```

Output: `dist\finstream-app-<version>-RC-vc<code>.apk` (e.g. `finstream-app-2.0.21-RC-vc146.apk`). The phone major version is **2** (`$PhoneVersionMajor`).

### Android TV

The TV APK (`:android:tv`, `com.finstream.tv`) is meant only for Android TV / Leanback devices (`LEANBACK_LAUNCHER`, `leanback` required). It does not install as a regular app in a phone/tablet launcher.

APK build (Windows) — Release Candidate:

```powershell
.\scripts\build-tv-apk.ps1
```

Output: `dist\finstream-tv-<version>-RC-vc<code>.apk` (e.g. `finstream-tv-7.0.41-RC-vc505.apk`). The TV major version is **7** (`$TvVersionMajor`); when the major changes, the patch restarts at `7.0.0-RC`. The APK is signed with `android/tv/keystore/finstream-debug.keystore` when that file exists, so successive builds install as updates (see [TV signing key](#tv-signing-key)).

#### TV signing key

The keystore is **not** in the repo (gitignored). Without it the build falls back to the default Android debug key and the script prints a warning — fine for a single install, but an APK signed with a different key will not install over an existing one. To get stable signatures, generate your own key once (`keytool` ships with the JDK / Android Studio JBR):

```powershell
keytool -genkeypair -v -keystore android\tv\keystore\finstream-debug.keystore -alias finstream-debug -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=FinStream Debug"
```

Keep the file backed up; losing it means uninstalling the app on the TV before the next update.

Install / update via adb (`adb` must be on `PATH`; the script builds `assembleDebug` and does **not** bump the version):

```powershell
.\scripts\install-tv-debug.ps1                          # TV connected via USB / already connected
.\scripts\install-tv-debug.ps1 -Device 192.168.1.50:5555  # adb connect over Wi-Fi
.\scripts\install-tv-debug.ps1 -Fresh                   # uninstall and install from scratch
```

Installing from a USB stick (no adb): copy the file with the highest `vc` from **`dist\`** to the stick. On "App not installed": uninstall `com.finstream.tv` on the TV once **or** make sure the stick has a fresh file from `dist\`.

### How the build scripts work

- Both scripts build the **debug** variant (`assembleDebug`) — these are RC builds for sideloading, not store releases.
- Before building they bump `versionCode` (max of gradle and the files in `dist\` + 1) and the `versionName` patch, and **write them into** `android/app/build.gradle.kts` / `android/tv/build.gradle.kts` — so the latest version is always in the gradle file.
- They append `-RC` to `versionName` and the file name (also visible in the app, e.g. on the TV profile screen).
- They copy the APK to `dist\`; older files are kept.

### In-app updates (TV, Mobile, PC)

Phone, TV, and the Windows desktop app check for newer builds via Settings → **Update** / **Aktualizacja**. The apps fetch:

`https://github.com/marcinx98x/finstream-app/releases/latest/download/latest.json`

To publish an update:

1. Run `.\scripts\build-release.ps1` — outputs APKs, MSI, plugin zip, and `latest.json` under `dist\release\`.
2. Create a GitHub Release and upload `FinStream-TV-*.apk`, `FinStream-Mobile-*.apk`, `FinStream-PC-*.msi`, `FinStream-Plugin-*.zip`, and `latest.json` (asset names must match the URLs inside `latest.json`). `latest.json` includes a `plugin` channel (`version`, `zipUrl`, `checksum`, `changelog`).
3. On the device, open Settings → Update → **Update** to download and install. Android must allow installs from this app (unknown sources). APK updates must be signed with the same key as the installed build. On PC, **Update** downloads the MSI, starts `msiexec`, and closes FinStream so Windows can replace the install (UAC prompt).
4. After the first plugin build that includes the updater is installed, open Dashboard → Plugins → FinStream → **API** → **Check for update** / **Update**, then restart Jellyfin.

#### TV — tab loading

After a profile is selected, Home paints tier1 first; Movies / Series / My List hydrate from a DataStore snapshot, and network prefetch starts only after tier1 (semaphore of 2). A shared library index (Top10) and a short Resume/NextUp/Latest cache limit repeated requests. Images: OkHttp disk cache, Coil (memory/disk limits on TV), `format=webp`, poster sizes from `TvBrowseTileMetrics`, prefetch of the lead + neighbours in the active row. Search/browse genres use the plugin's genre catalog (`GET /FinStream/Genres`): spellings of the same genre in any language (e.g. "Crime", "Kryminały", "Crimen") form one entry, and rows query only the names that exist in the library. Without the catalog the apps fall back to a built-in Polish/English table.

#### TV — selected features

- **Who's Watching** — promo background from Latest of the first added account (storage order, not the admin); local cache first, then network (also works after sign-out / without an active session).
- **Profiles** — up to 5 saved accounts (see [Accounts and profiles](#accounts-and-profiles)); list with D-pad focus and editing.
- **Tile previews** — LocalTrailer only (episode → series; see [Trailers](#trailers-tile-previews)); without a trailer the poster stays. DirectPlay-first (HLS only for AV1/VP9/HEVC+MKV or after a decoder error). ~2 s hold on focus before the preview starts.
- **Continue Watching** — movies and episodes with mid-progress (including rewatches after an earlier "Watched"); the row refreshes after leaving the player (Resume cache invalidated). The preview starts on real focus (no flicker on Left/Right).
- **Deep links** — `finstream://play/{id}` and `finstream://detail/{id}` (Watch Next / Preview Channel); parser shared with the phone.
- **Watch Next / Preview Channel** — posters downloaded with the auth header, JPEG cached locally (`content://` FileProvider), `grantUriPermission` for TV launchers; image validated before publishing (no grey tiles from webp-as-jpg).
- **Player (D-pad)** — OK = pause + overlay (second OK resumes); Down from the overlay / Skip → audio chip (no "empty" step on Play); Right/Left on the chips moves audio↔subtitles (no seeking); L/R outside the chips = live ±10 s; Skip Intro / Recap / Credits ~8 s; no title logo in the TV overlay; Play/Pause without a focus ring.
- **Cast receiver** — WebSocket + Capabilities/Full (`Play` / `PlayState`) per **saved** profile (shadow sessions also on Who's Watching); casting from the phone switches the TV to that profile and starts playback — no need to pick the account on the TV manually (the account must be added).
- **Settings** — available to all profiles except Kids; app language PL/EN (EN by default after install); changing it refreshes Home row titles without a restart (`languageFlow`); clear focus highlight (background + border) on options and tabs.
- **Device profile** — ATV-style CodecProfiles (HDR/DV: one `NotEquals` per range; DV HEVC ≠ AV1); empty scan → conservative H.264 fallback; scan refresh (TTL / HDMI).
- **Top nav / Search** — **My List** tab; Left from the magnifier → avatar (no bounce); Back from Search closes search and returns to the active tab (Home/Series/…), without leaving the magnifier selected and without the profile menu flickering; focus restored to the tile after Detail/Player.
- **D-pad navigation** — Back from Series/Movies/My List → Home with top nav reclaimed; closing the exit dialog returns focus to the current tab (not the avatar); Up from browse releases the lead/hero.
- **Audio leveling** — Off / Light (default) / Strong (night mode); works in the player (ExoPlayer and MPV) and in all trailers (tiles, banner, details, full screen). When leveling is on at player start, ExoPlayer decodes audio to PCM (no Dolby/DTS passthrough to the receiver).
- **Refresh-rate matching** — optional (off by default): before a film starts, switches the TV refresh rate to match its frame rate (e.g. 24 Hz) without changing resolution; restores the mode after leaving the player.
- **Screensaver** — after 5 min without remote input (Off/1/5/10/15/30 min) shows a slideshow of movie and series backdrops from the library (logo, year, genres, clock); never starts during playback, trailers or intros; any button wakes it without triggering an action.
- **Playback engine** — Auto (ExoPlayer, switching to MPV when the hardware decoder rejects the stream) / ExoPlayer / MPV (Android 8.0+); memory of unsupported codecs (transcode straight away; can be cleared in settings).

### Phone — selected features

- **Navigation** — floating pill (Home / Search / My List); Series / Films / New & Hot / Categories chips; FinStream logo in the top bar.
- **Who's Watching** — promo hero (like TV) with the title logo always laid out above the profile panel (never covered); grid of max 3 avatars per row, `+` / Edit below (on the 2nd row with the 4th–5th profile).
- **Categories** — list of genres from the Jellyfin library (merged across languages via the plugin catalog) and title rows like on Home.
- **New** — two filters: **New movies** (premiered in the last 90 days) and **New episodes** (first unwatched episode from a new season/series; based on `PremiereDate`, not the date added to the server). Each card has **Play** and **My List** buttons below the backdrop; on a tablet in landscape the card is side by side (backdrop left, details right, buttons aligned with the backdrop's bottom edge).
- **Home / banner** — tapping the banner background opens the movie/series; Play and My List unchanged. The banner is visible on launch (the list scrolls back to it when it loads after the rows); on a tablet in landscape it is 1/6 taller.
- **Continue Watching** — like TV: mid-progress including rewatches; browse reloads after leaving the player (no waiting for the cache TTL).
- **Movie/series details** — content stays between the status bar and the navigation bar (nothing scrolls underneath them); Cast button on a translucent circle; trailer autoplays in the hero (stays in the header after rotating the phone too). Rate (thumb in a circle, no Share); season chips `S1`/`S2`… with wrapping (`FlowRow`); episode thumbnails and descriptions; episode download with a label like "Download S2E13"; season download follows the selected season; episodes — red progress bar like on TV (no ✓ icon).
- **Cast to TV** — from details: list of FinStream Android TVs for the **same** Jellyfin user; the TV must have that profile saved and the app running (it may stay on profile selection). Play/Pause/Stop on the mini-remote; progress recorded on the initiator's account (see [Cast to TV](#cast-to-tv)).
- **Offline downloads** — files per server and userId; respects `EnableContentDownloading` from the Jellyfin policy; removing a profile clears its downloads.
- **Player (phone)** — forced landscape; full immersive; resumes from Jellyfin progress; **Picture-in-Picture** on Home during playback (Back exits without PiP).
- **Deep links** — `finstream://play/{id}` and `finstream://detail/{id}` (after sign-in).
- **Settings** — available to all profiles except Kids; app language PL/EN (EN by default; persisted; category titles refresh live); server + playback; player / sign-in error messages localized.
- **My List** — full profile sheet; next to + Add, avatars of other saved profiles and discoverable accounts (switch / add like on Who's Watching).
- **Search** — padding below the Android status bar (`statusBarsPadding`); genre names merged across languages like on TV.
- **Playback** — audio leveling (like TV, also in trailers) and Auto / ExoPlayer / MPV engine choice with memory of unsupported codecs.

### Desktop (Windows)

> **Early stage:** the desktop app is a preview. It lags behind the phone and TV apps, some features are missing or unfinished, and bugs are expected.

The packaged MSI bundles VLC 3.0.21 (VLCJ 4.8.3). Running from source (`:desktop:app:run`) uses bundled libraries when they were prepared, otherwise a system VLC install.

```powershell
.\gradlew.bat :desktop:app:run          # run from source
.\gradlew.bat :desktop:app:packageMsi   # MSI installer
```

- The MSI ends up in `desktop\app\build\compose\binaries\main\msi\FinStream-<version>.msi` — it is **not** copied to `dist\` automatically.
- The MSI version lives in `desktop/app/msi-build-version.txt` (gitignored) and bumps itself on every `packageMsi` / `packageReleaseMsi`.
- **Shell** — top nav like the FinStream web app (Home · Series · Movies · New & Hot · My List), Who's Watching, details modal, hover on tiles.
- **Settings** — profile menu → Settings: server URL, language PL/EN, playback (resolution, mode, default audio/subtitles, autoplay next episode), in-app MSI updates.
- **Player** — VLC in-window; progress reports to Jellyfin; volume, mute, fullscreen; Continue Watching refreshes after leaving playback.
- **Cast to TV** — from the details modal (the profile must be saved on FinStream Android TV); Play/Pause/Stop bar like on the phone (see [Cast to TV](#cast-to-tv)).
- The MSI creates Start menu and desktop shortcuts; default install location is `C:\Program Files\FinStream\`.

## Jellyfin plugin (`plugin/`)

Required **FinStream** server plugin (C#, `net9.0`, Jellyfin 10.11.11, current version **1.2.5.0**). It provides:

- one Home / Movies / Series row layout for all clients (`GET /FinStream/BrowseConfig` — layout only, no API keys),
- a genre catalog built from the genres in your Jellyfin library (`GET /FinStream/Genres`): the same genre in different languages or spellings (Comedy / Komedie / Comedia / Комедия, Crime / Kryminały) is grouped by TMDB genre ID and a built-in variants table, with movie and series counts. The genre picker shows one entry per genre and only genres that actually have titles, so a row never ends up empty. Unrecognized genres can be merged by hand on the **Genres** tab,
- Top 10 from TMDB (trending / popular in PL), matched to your library,
- similar movies (TMDB), movie collections (TMDB) and series universes (TheTVDB),
- the **Refresh FinStream Top 10** task (at server start and daily at 03:00; also refreshes the cached TMDB genre translations),
- a configuration page in Dashboard → Plugins → FinStream with an **English / Polski** switch; the TMDB, TheTVDB keys and PIN stay on the server.

The plugin requires a **TMDB** key (Top 10, similar movies, movie collections). The TheTVDB key + PIN are optional (series universes).

> **Without the plugin** the apps only run in a limited mode: default row layout, no Top 10 row, collections only from Jellyfin BoxSets, no similar movies from TMDB. This configuration is not supported.

Build (requires .NET 9 SDK or newer):

```powershell
powershell -ExecutionPolicy Bypass -File plugin\pack.ps1
```

The script builds Release and produces:

- `plugin/FinStream/` — `Jellyfin.Plugin.FinStream.dll` + `meta.json` (first install or recovery only),
- `plugin/repository/FinStream_<version>.zip` + `manifest.json` (optional catalog repository; replace `YOUR_HOST` in `manifest.json`).

New version: bump `<Version>` in `plugin/FinStream.Plugin/FinStream.Plugin.csproj` and `$version` / `$changelog` in `plugin/pack.ps1` (and `plugin/build.yaml`).

**First install** (or recovery after `Malfunctioned`): stop Jellyfin, remove old `plugins/FinStream*`, copy the whole `plugin/FinStream/` folder into the plugins directory and restart the server:

| Platform | Path |
|---|---|
| Linux | `/var/lib/jellyfin/plugins/FinStream/` |
| Docker | `/config/plugins/FinStream/` |
| Windows | `%ProgramData%\Jellyfin\Server\plugins\FinStream\` |

Then in Dashboard → Plugins → FinStream paste the TMDB key (optionally TheTVDB + PIN), click **Save** and then **Refresh Top 10 and Collections Now**.

**Later updates:** do not copy the folder again. Publish a GitHub Release that includes `FinStream-Plugin-*.zip` and the `plugin` channel in `latest.json`, then open Dashboard → Plugins → FinStream → **API** → **Check for update** / **Update** and restart Jellyfin. Full guide and troubleshooting (in Polish): [docs/server-config.md](docs/server-config.md).

## Architecture

```
:shared              — Ktor API, repositories, session, i18n, device profile / codec support
:core:designsystem   — FinStream theme, UI components
:android:core        — ViewModels, deep links, PiP session, downloads
:android:ui          — Compose screens (mobile + shared player)
:android:app         — Phone/tablet APK
:android:tv          — Android TV APK (D-pad only)
:desktop:app         — Compose Desktop (VLCJ)
plugin/              — Jellyfin plugin (C#, outside Gradle; built via plugin/pack.ps1)
scripts/             — APK builds (phone/TV), TV install via adb, Top 10 diagnostics
```

New UI features have to be brought over deliberately and separately to phone (`:android:app` / `:android:ui`), TV (`:android:tv`) and desktop — see [known platform differences](docs/ui-parity.md#znane-różnice-platform).

**i18n:** the default language after install is English; `Strings.languageFlow` refreshes labels (including Home row titles) without a restart. Menus, settings, sign-in/profiles and playback error messages go through `Strings` (PL+EN). The Jellyfin plugin configuration page (Dashboard → Plugins → FinStream) has an **English / Polski** switch (English by default, preference stored in the browser).

HttpClient SSL (`allowInsecure`) is recreated by `HttpClientProvider` when the flag changes (no process restart). Debug HTTP logs redact tokens / `api_key`. Cleartext HTTP is allowed only for private IPs / localhost (LAN); the insecure switch is a deliberate trust-all for self-signed HTTPS. Session tokens: EncryptedSharedPreferences (Android) / AES-GCM in `~/.finstream` (desktop). HTTP 401 from the API or a stream → sign-out to the profile screen (`sessionExpired`).

## Server configuration

See [docs/server-config.md](docs/server-config.md).

## Feedback, bugs and ideas

FinStream is built in the open and gets better with every report. **Your feedback genuinely shapes the app** — if something doesn't work, looks off, or you're missing a feature, I'd love to hear about it.

- **Found a bug?** [Open a bug report](https://github.com/marcinx98x/finstream-app/issues/new?template=bug_report.md). The most helpful details are: device (e.g. Sony BRAVIA, Galaxy S23, Windows 11), FinStream version, Jellyfin server version, what you did, what you expected and what happened. Screenshots or a short video help a lot.
- **Playback problem?** Add the file's codec/container (e.g. HEVC in MKV, AV1, DTS audio) and which player engine you used (Auto / ExoPlayer / MPV).
- **Have an idea?** [Suggest a feature](https://github.com/marcinx98x/finstream-app/issues/new?template=feature_request.md) — new screens, settings, player options, anything that would make your evenings on the couch better. Small quality-of-life ideas are just as welcome as big ones.
- **Something unclear in the docs?** That counts as a bug too — let me know.

Before opening a new issue, take a quick look at the [existing ones](https://github.com/marcinx98x/finstream-app/issues) — maybe someone has already reported it; a thumbs-up reaction on that issue helps me prioritise.

## Support

FinStream is free and every feature is available to everyone. If you find it useful and want to support further development, you can make a voluntary contribution:

- [GitHub Sponsors](https://github.com/sponsors/marcinx98x)

Support is entirely optional: it does not unlock any features, there are no rewards or paid tiers, and it is a contribution to the author's work only — not a payment to Netflix, Jellyfin, TMDB or any other third party, none of which are affiliated with this project.

## License

FinStream is free software licensed under the [GNU General Public License v3.0](LICENSE). Third-party components and their licenses (including the bundled Inter font, SIL OFL 1.1) are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Legal / Disclaimer

- FinStream is an independent, non-commercial project. It is **not affiliated with, endorsed by or sponsored by** Netflix, Inc. or the Jellyfin project. All trademarks belong to their respective owners; the app's own name and brand is **FinStream**.
- FinStream is only a client for **your own** Jellyfin server. It does not include, host or distribute any movies, series or other media, and it does not provide access to any streaming service.
- This product uses the TMDB API but is not endorsed or certified by TMDB. Optional series data comes from TheTVDB. API keys are not included — each server owner supplies their own.
- The software is provided "as is", without warranty of any kind (see sections 15–16 of the GPL-3.0).
