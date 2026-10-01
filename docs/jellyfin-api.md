# Jellyfin API — użyte endpointy w FinStream

| Endpoint | Opis |
|---|---|
| `GET /System/Info/Public` | Test połączenia z serwerem |
| `POST /Users/AuthenticateByName` | Logowanie |
| `GET /Users/{userId}/Views` | Biblioteki użytkownika |
| `GET /Users/{userId}/Items/Resume` | Kontynuuj oglądanie |
| `GET /Users/{userId}/Items/Latest` | Ostatnio dodane |
| `GET /Shows/NextUp` | Następny odcinek serialu |
| `GET /Users/{userId}/Items?Filters=IsFavorite` | Moja lista |
| `GET /Users/{userId}/Items?Genres=` | Rzędy gatunków |

Rząd **Kontynuuj oglądanie** łączy Resume i NextUp: filmy i odcinki z **częściowym** postępem z Resume; odcinki w pełni obejrzane z Resume są pomijane. NextUp (następny nieobejrzany odcinek) pojawia się tylko gdy serial **nie ma** żadnego niedokończonego odcinka w Resume — np. po ukończeniu S1 i dodaniu S2 do biblioteki. Wiele kafelków tego samego serialu jest możliwe wyłącznie przy wielu odcinkach z częściowym postępem.

| Endpoint | Opis |
|---|---|
| `GET /Items/{itemId}` | Szczegóły tytułu |
| `GET /Shows/{seriesId}/Seasons` | Sezony |
| `GET /Shows/{seriesId}/Episodes` | Odcinki |
| `GET /Items/{itemId}/Similar` | Podobne tytuły (tylko z biblioteki); dla odcinków zapytanie idzie po `seriesId` |
| `GET /Items/{itemId}/Collections` | Kolekcje (BoxSet) zawierające tytuł |
| `GET /Users/{userId}/Items?ParentId={collectionId}&Recursive=true` | Filmy w kolekcji (sort: PremiereDate, limit 100) |
| `GET /Users/{userId}/Items?IncludeItemTypes=BoxSet` | Skan BoxSetów (fallback gdy `/Collections` puste) |
| `GET /Users/{userId}/Items?ParentId={boxSetId}&Ids={movieId}&Recursive=true&Limit=1` | Lekkie sprawdzenie, czy film należy do BoxSetu (bez ładowania całej kolekcji) |

### Szczegóły filmu — kolekcja i podobne

Ekran szczegółów filmu ładuje się **dwuetapowo**: najpierw tytuł, opis i przyciski (`GET /Items/{id}`), potem w tle rzędy kolekcji i podobnych.

| Rząd | Źródło | Fallback |
|------|--------|----------|
| Kolekcja | Jellyfin: `GET /Items/{id}/Collections` + `ParentId` (Recursive) | Skan BoxSetów z lekkim `Ids` przed pełnym `ParentId` |
| Podobne | Jellyfin: `GET /Items/{id}/Similar` (limit 30) | FinStream plugin: `GET /FinStream/MovieSimilar` (TMDB na serwerze) gdy < 3 wyników |

Kolekcja pochodzi **wyłącznie z Jellyfin** (BoxSet). TMDB (przez wtyczkę) uzupełnia rząd podobnych — tylko tytuły z biblioteki. Kolekcja wymaga ≥ 2 filmów; podobne — ≥ 3 pozycje łącznie.

| Endpoint | Opis |
|---|---|
| `GET /Search/Hints` | Wyszukiwanie |
| `GET /Items/{itemId}/PlaybackInfo` | Informacje o odtwarzaniu |
| `GET /Videos/{itemId}/stream` | Direct play |
| `GET /Videos/{itemId}/master.m3u8` | HLS transcode |
| `GET /MediaSegments/{itemId}` | Skip intro/outro |
| `GET /Videos/{itemId}/Trickplay/{width}/{index}.jpg` | Miniatura scrub preview (Trickplay) |
| `GET /Videos/{itemId}/Trickplay/{width}/tiles.m3u8` | Playlist kafelków Trickplay |
| `POST /Sessions/Playing` | Start odtwarzania |
| `POST /Sessions/Playing/Progress` | Postęp odtwarzania |
| `POST /Sessions/Playing/Stopped` | Koniec odtwarzania |
| `POST/DELETE /Users/{userId}/FavoriteItems/{itemId}` | Moja lista |
| `GET /Items/{itemId}/Images/{type}` | Postery, backdropy, logo |

Nagłówek autoryzacji (Jellyfin 10.11+):

```
Authorization: MediaBrowser Token="<token>", Client="FinStream Android TV", Device="Shield TV (TV)", DeviceId="<uuid>", Version="1.0.85"
```

`Client` i `Device` zależą od platformy (TV, tablet, telefon, desktop); `DeviceId` to UUID zapisywany lokalnie przy instalacji aplikacji.

### Trickplay (podgląd przy przewijaniu na TV)

Wymaga Jellyfin 10.9+ z włączonym generowaniem miniaturek: **Admin → Playback → Trickplay** oraz odświeżenie metadanych biblioteki. Pole `Trickplay` jest pobierane z `GET /Items/{id}` (Fields zawiera `Trickplay`). Bez wygenerowanych miniaturek player pokazuje tylko docelowy czas w bąbelku scrub.

### FinStream plugin (wymagany)

| Endpoint | Opis |
|---|---|
| `GET /FinStream/Ping` | Wykrycie wtyczki |
| `GET /FinStream/BrowseConfig` | Layout rzędów Home / Movies / Series (bez kluczy TMDB / TheTVDB i PIN-u od 1.1.24.0) |
| `GET /FinStream/Top10?scope=home\|movies\|series` | Cache Top 10 (ID Jellyfin) |
| `GET /FinStream/Genres?lang=pl\|en` | Katalog gatunków z biblioteki połączonych między językami (od 1.2.0.0); klient odpytuje `Genres=` tylko nazwami z grupy |
| `GET /FinStream/MovieSimilar?itemId=` | Podobne filmy (TMDB on-demand na serwerze) |
| `GET /FinStream/MovieCollection?itemId=` | Kolekcja filmu (TMDB) jako ID z biblioteki |
| `GET /FinStream/SeriesCollection?itemId=` | Uniwersum serialu (TheTVDB) jako ID z biblioteki |
| `GET /FinStream/MovieCollections` | Katalog kolekcji filmowych (klienci obecnie nie używają) |
| `POST /FinStream/RefreshTop10` | Admin: odświeżenie Top 10 i kolekcji (strona konfiguracji) |
| `GET /FinStream/Top10Status` | Admin: stan kluczy i cache (strona konfiguracji) |

**Granica odpowiedzialności (ustalone):** wtyczka = layout slotów (w tym `Country` + `countryName`, `Genre` + `genreKey`) + listy ID z TMDB / TheTVDB (Top 10, MovieSimilar, kolekcje) + katalog grup gatunków (same nazwy i liczniki, bez pozycji). **Nie** serwuje treści kategorii (Continue Watching, gatunki, kraje produkcji, polskie, UHD, My List, katalogi) ani pełnych DTO pozycji — te dane klient bierze z Jellyfin Items / Resume / Latest / Genres. Rzędy krajów filtrują `ProductionLocations` po stronie klienta (jak dawne Polskie). Optymalizacja ładowania Home/Movies/Series zostaje po stronie zapytań Jellyfin w kliencie (cache-first, partials), nie przez rozszerzanie browse API wtyczki.

Szczegóły instalacji: [server-config.md](server-config.md). Top 10: [tmdb-top10.md](tmdb-top10.md).
