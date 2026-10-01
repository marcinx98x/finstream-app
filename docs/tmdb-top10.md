# Top 10 w Polsce (TMDB)

Rzędy **Top 10** (Home / Filmy / Seriale) korzystają z rankingu TMDB dla regionu Polska. Pokazywane są tylko tytuły obecne w bibliotece Jellyfin. Logika jest **1:1** ze starą aplikacją FinStream, ale działa na serwerze (wtyczka).

## Skąd bierze się ranking

| Ekran | Źródło TMDB (na serwerze) |
|-------|-------------|
| Home | `trending/all/day` (język `pl-PL`) — mix filmów i seriali |
| Filmy | `movie/popular` z `region=PL` |
| Seriale | `tv/popular` z `region=PL` |

To nie jest oficjalny ranking serwisu streamingowego — to przybliżenie popularności z TMDB dla Polski.

## Deploy wtyczki (Docker) — obowiązkowe

Bez skopiowania świeżego DLL aplikacja **nie** dostanie prawdziwego Top 10 z TMDB.

1. **Zatrzymaj** Jellyfin całkowicie.
2. Usuń **całe** foldery `FinStream*` w katalogu pluginów (**tam gdzie działało 1.0.0**). Nie nadpisuj samego DLL na starym `meta.json`.
3. Skopiuj [`plugin/FinStream/`](../plugin/FinStream/) (`Jellyfin.Plugin.FinStream.dll` + `meta.json`, aktualnie wersja **1.1.24.0**).
4. Sprawdź `meta.json`: `"status": "Active"`, `"version": "1.1.24.0"`.
5. Uruchom Jellyfin.
6. Dashboard → Plugins → FinStream → **API** — klucz TMDB (opcjonalnie TheTVDB + PIN) → **Save** → **Refresh Top 10 and Collections Now**.
7. Dashboard → Scheduled Tasks → **Refresh FinStream Top 10** (startup + daily 03:00); możesz też **Run Now**.
8. Sprawdź: `GET /FinStream/Top10?scope=home` → niepuste `itemIds`.
9. W logach: `FinStream TMDB fetched` / `FinStream Top10 refreshed` / ostrzeżeń `matched 0 items`.

## Gdy wtyczka znika / brak ustawień

**Przyczyna:** nieudany load → Jellyfin zapisuje `Malfunctioned`/`NotSupported` w `meta.json` → przy kolejnym restarcie **kasuje folder**. To nie jest zła ścieżka Dockera (1.0.0 działało w tym samym miejscu).

1. Stop → usuń `FinStream*` → wgraj aktualny build (**1.1.24.0**) z Active → start.
2. Po pierwszym starcie sprawdź `meta.json`; jeśli nie Active — logi `Failed to load assembly` / `Disabling plugin`.
3. Harmonogram Top 10 jest włączony (**bez** `IPluginServiceRegistrator`) — po dwóch restartach `meta.json` musi zostać `Active`.
4. Top 10 = wyłącznie TMDB trending/popular z wtyczki. Klient **nie** podstawia już `CommunityRating` (to był powód, że Top 10 wyglądał jak Najwyżej oceniane).

## Zachowanie klienta

| Odpowiedź `/FinStream/Top10` | Co robi aplikacja |
|---|---|
| HTTP 200 z `itemIds` | Hydratacja tych ID (TMDB trending/popular) |
| HTTP 200 pusta lista | Rząd Top 10 znika — **bez** CommunityRating |
| 404 / błąd / brak wtyczki | Rząd Top 10 znika — **bez** CommunityRating |
| &lt; 3 pozycji po hydratacji | Rząd Top 10 może zniknąć (minimum 3) |

## Similar (filmy)

`GET /FinStream/MovieSimilar?itemId={guid}` — on-demand na serwerze.

## Kolekcje

Ten sam przycisk i zadanie odświeżają też kolekcje:

- filmy — kolekcje TMDB (`GET /FinStream/MovieCollection?itemId=`),
- seriale — uniwersa z TheTVDB (`GET /FinStream/SeriesCollection?itemId=`); wymaga klucza TheTVDB v4 (i PIN-u dla kluczy subskrybenta).

Bez wtyczki lub kluczy klient liczy kolekcje ze zbiorów (BoxSet) Jellyfin. Cache: `data/finstream/movie-collections-cache.json` i `data/finstream/series-collections-cache-v4.json`.

## Wymagania biblioteki

Dopasowanie po ID TMDB w metadanych (`ProviderIds` / `Tmdb`, `tmdb`, `TheMovieDb`, …) — jak w starej aplikacji.

## Cache

- Serwer: `data/finstream/top10-cache.json` (przycisk Refresh, scheduled task startup/daily 03:00, lazy refresh przy pustym cache).
- Klient: `Items?Ids=...` w kolejności z wtyczki.
