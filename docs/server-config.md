# Konfiguracja serwera Jellyfin

Aplikacja **FinStream** konfiguruje serwer w runtime (ekran onboarding) — nie przechowujemy haseł w repozytorium.

## Wymagania serwera

| Parametr | Wymaganie |
|---|---|
| Wersja Jellyfin | **10.11+** (testowane z **10.11.11**) |
| Biblioteki | Filmy, seriale (sezony, odcinki) |
| HTTPS | Obsługiwane (w tym self-signed — opcja w ustawieniach) |
| Media Segments | Opcjonalnie — skip intro/outro (Jellyfin 10.10+) |
| Wtyczka FinStream | **Wymagana** — layout rzędów, Top 10, kolekcje (+ klucz TMDB) |

## Konfiguracja w aplikacji

0. Zainstaluj i skonfiguruj wtyczkę FinStream na serwerze (poniżej).
1. Uruchom aplikację → **Dodaj serwer** → wpisz URL (np. `https://jellyfin.example.com`)
2. Zaloguj się kontem Jellyfin
3. Wybierz profil (konto użytkownika Jellyfin)

## Wtyczka FinStream (wymagana)

Wtyczka Jellyfin przechowuje **jedną** konfigurację rzędów dla całego serwera oraz klucze **TMDB**, **TheTVDB** i **PIN TheTVDB** (tylko na serwerze). Klienci odczytują layout (`GET /FinStream/BrowseConfig`), Top 10 (`GET /FinStream/Top10`), podobne filmy i kolekcje (TMDB dla filmów, TheTVDB dla uniwersów seriali). Slot `Country` wybiera kraj produkcji (np. `united_kingdom`); treść rzędów (Resume, gatunki, katalogi, filtrowanie `ProductionLocations`) nadal pochodzi z API Jellyfin / klienta — wtyczka nie jest serwerem browse.

### Instalacja (ręczna / sideload) — tylko pierwszy raz

Folder wgrywasz ręcznie tylko przy pierwszej instalacji albo gdy wtyczka ma status `Malfunctioned`. Kolejne wersje instaluje przycisk **Aktualizuj** na zakładce **API**.

1. Zatrzymaj Jellyfin (kontener / usługę).
2. Usuń stare foldery `plugins/FinStream*` (wszystkie wersje).
3. Skopiuj cały folder [`plugin/FinStream/`](../plugin/FinStream/) (zawiera `Jellyfin.Plugin.FinStream.dll` + `meta.json`, aktualnie wersja **1.2.5.0**) do katalogu pluginów Jellyfin **w to samo miejsce, gdzie działało 1.0.0**:

| Platforma | Ścieżka docelowa |
|---|---|
| Linux | `/var/lib/jellyfin/plugins/FinStream/` |
| Docker | `/config/plugins/FinStream/` |
| Windows (tray) | `%ProgramData%\Jellyfin\Server\plugins\FinStream\` |
| Windows (portable) | `%UserProfile%\AppData\Local\jellyfin\plugins\FinStream\` |

4. **Sprawdź** na serwerze `meta.json`: musi być `"status": "Active"` (nie `Malfunctioned` / `NotSupported` / `Deleted`).
5. Uruchom Jellyfin.
6. Dashboard → **Plugins** → **FinStream** — zakładki **Home / Movies / Series / Genres (Gatunki) / API**:
   - język UI wtyczki: **English** (domyślnie) lub **Polski** (zapamiętany w przeglądarce),
   - ustaw rzędy na wybranych zakładkach,
   - opcjonalnie na **Gatunki** połącz ręcznie gatunki, których wtyczka nie rozpoznała (patrz [Gatunki w wielu językach](#gatunki-w-wielu-językach)),
   - na **API** wklej klucz TMDB, opcjonalnie klucz TheTVDB (v4) i PIN subskrybenta (zostają na serwerze),
   - **Save**,
   - kliknij **Refresh Top 10 and Collections Now** (PL: **Odśwież Top 10 i kolekcje teraz**; pierwsze skanowanie kolekcji może potrwać kilka minut).

### Aktualizacja wtyczki (przycisk, nie folder)

Od wersji **1.2.5.0** nie kopiuj ponownie folderu `plugin/FinStream/` przy zwykłym update.

1. Opublikuj GitHub Release z `FinStream-Plugin-*.zip` oraz `latest.json` z kanałem `plugin` (tak samo jak aktualizacje aplikacji).
2. Dashboard → Plugins → FinStream → **API** → **Sprawdź aktualizację**.
3. Jeśli jest nowsza wersja, kliknij **Aktualizuj**.
4. Zrestartuj Jellyfin.

Przycisk bierze zip z tego samego GitHub Release co aplikacje. Folder wgrywasz ręcznie tylko gdy wtyczka nie wstaje (`Malfunctioned`) albo znika po restarcie.

### Gdy wtyczka znika po restarcie

Jellyfin po nieudanym loacie zapisuje w `meta.json` status `Malfunctioned` / `NotSupported`. Przy **następnym** restarcie `DiscoverPlugins` **kasuje cały folder** takiej wtyczki. Nadpisanie samego DLL na starym `meta.json` z złym statusem też kończy się usunięciem.

**To nie jest zła ścieżka Dockera** — 1.0.0 działało w tym samym miejscu. Regresja 1.1.x to crash loadu (m.in. `IPluginServiceRegistrator`). **1.1.8.0** = stabilny load **bez** registratora + scheduled Top 10 (startup + daily 03:00) + Top 10 tylko z TMDB (klient bez fallbacku ocen).

1. Stop Jellyfin → usuń **całe** `plugins/FinStream*` (tam gdzie działało 1.0.0) — nie kopiuj DLL „na wierzch”.
2. Wgraj świeży build (aktualnie **1.2.5.0**) z `"status": "Active"`.
3. Po **pierwszym** starcie (zanim zniknie): otwórz `meta.json` — jeśli nie `Active`, skopiuj logi `PluginManager` / `Failed to load` / `Disabling plugin`.
4. Logi: `Failed to load assembly`, `Disabling plugin`, `Deleting`, `FinStream`.
5. Wyłącz zadanie **Update Plugins** przy starcie, jeśli sideload GUID jest ruszany automatycznie.

Po zmianie źródeł wtyczki przebuduj drop-in i paczkę repo:

```powershell
powershell -ExecutionPolicy Bypass -File plugin/pack.ps1
```

Źródła: [`plugin/FinStream.Plugin/`](../plugin/FinStream.Plugin/). Artefakt instalacji: [`plugin/FinStream/`](../plugin/FinStream/).

### Home tylko baner / Filmy i Seriale tylko „Nowe”

To zwykle oznacza **pustą zapisaną konfigurację** wtyczki (XML). Nowsze buildy zwracają wtedy pełne defaulty, ale stary plik config może zostać.

1. Jeśli wtyczka wstaje: Dashboard → Plugins → FinStream → **API** → **Aktualizuj**, potem **zrestartuj** Jellyfin. Folder podmieniaj tylko gdy plugin nie ładuje się.
2. Dashboard → Plugins → FinStream → **Save** (bez zmian — utrwala defaulty).
3. Albo usuń `plugins/configurations/Jellyfin.Plugin.FinStream.xml` (lub podobną nazwę z GUID/nazwą FinStream) i zrestartuj — wtyczka stworzy config od zera.
4. W aplikacji wymuś odświeżenie Home (wyjdź/wejdź lub przeinstaluj APK z nową migracją klienta).

### Komunikat „błąd szczegółów wtyczki z repozytorium”

Przy instalacji ręcznej Jellyfin **szuka GUID wtyczki w skonfigurowanych repozytoriach**. FinStream nie jest w oficjalnym katalogu, więc na stronie „Moje wtyczki” często pojawia się:

> Podczas pobierania szczegółów wtyczki z repozytorium wystąpił błąd.

**To jest oczekiwane** przy sideloadzie i **nie oznacza**, że DLL się nie załadowała — o ile weryfikacja poniżej przechodzi.

**Nie dodawaj** pustego / lokalnego pliku bez hostowanego `sourceUrl` jako repozytorium w Dashboard (to psuje pobieranie szczegółów).

### Weryfikacja, że wtyczka działa

1. Dashboard → **Plugins** → **FinStream** → otwiera się strona z edycją slotów (nie tylko baner błędu).
2. Albo z tokenem sesji Jellyfin: `GET https://twoj-serwer/FinStream/Ping` → HTTP 200 i `{ "ok": true, ... }`.
3. `GET /FinStream/BrowseConfig` → JSON z `homeSlots` / `moviesSlots` / `seriesSlots` (**bez** kluczy TMDB / TheTVDB i PIN-u — od wersji 1.1.24.0; starsze wersje zwracały całą konfigurację, zaktualizuj wtyczkę).
4. Po odświeżeniu Top 10: `GET /FinStream/Top10?scope=home` → `itemIds`.

Jeśli Ping zwraca 404, DLL nie jest załadowana (zły folder, brak restartu, uprawnienia, logi serwera).

### Klucze TMDB / TheTVDB (zakładka API)

- Wpisz klucz TMDB raz w Dashboard → Plugins → FinStream → **API** → Save. Opcjonalnie klucz TheTVDB v4 i PIN (uniwersa seriali, np. Gra o tron); PIN zostaw pusty, jeśli klucz projektu go nie wymaga.
- Kliknij **Refresh Top 10 and Collections Now** (ten sam panel API), żeby nie czekać na harmonogram. Zadanie **Refresh FinStream Top 10** działa też automatycznie przy starcie serwera i codziennie o 03:00 (Dashboard → Scheduled Tasks).
- Klucze **nie trafiają** do aplikacji — Top 10 i kolekcje liczy wtyczka.
- Jeśli `GET /FinStream/Top10` chwilowo nie może odświeżyć TMDB, wtyczka zwraca `HTTP 200` z pustą listą; klient **nie** podstawia `CommunityRating`.
- **Docker, zwykły update:** Dashboard → Plugins → FinStream → **API** → **Aktualizuj**, potem restart kontenera. Folder `plugins/FinStream` podmieniaj tylko przy pierwszej instalacji albo `Malfunctioned`.
- Szczegóły: [`docs/tmdb-top10.md`](tmdb-top10.md).

### Gatunki w wielu językach

Od wersji **1.2.0.0** wtyczka buduje katalog gatunków (`GET /FinStream/Genres?lang=pl|en`) wyłącznie z gatunków, które **istnieją w bibliotece Jellyfin** (filmy i seriale, z licznikami). Różne pisownie tego samego gatunku trafiają do jednej grupy, np. `Comedy` / `Komedie` / `Comedia` / `Комедия` albo `Crime` / `Kryminały`:

1. **Ręczne połączenia** z zakładki **Gatunki** (mają pierwszeństwo).
2. **Listy gatunków TMDB** w wielu językach (en, pl, es, ru, de, fr, it, pt, nl, cs, uk, sv, tr, ja oraz języki metadanych serwera i bibliotek) — grupa = ID gatunku TMDB. Listy są cache'owane w `finstream/genre-translations.json` i odświeżane przez zadanie **Refresh FinStream Top 10** / przycisk odświeżania. Wymaga klucza TMDB; bez niego działa tylko punkt 3.
3. **Wbudowana tabela wariantów** (m.in. polskie liczby mnogie, np. Komedie, Kryminały, Dramaty, oraz ES/DE/FR/RU/IT/PT).

Gatunek, którego nic nie rozpoznało, zostaje osobną pozycją. W edytorze rzędów lista pokazuje jedną pozycję na gatunek z liczbą tytułów (np. „Komedia (15)”), a slot zapisuje klucz grupy (`genreKey`, np. `tmdb:35`) oraz nazwę z biblioteki (`genreName`, dla starszych aplikacji). Aplikacje odpytują Jellyfin tylko o nazwy obecne w bibliotece, więc rząd gatunku nie będzie pusty z powodu brakującej pisowni. Stare sloty zapisane samą nazwą są dopasowywane po nazwie / aliasie.

**Zakładka Gatunki (Genres):** lista nierozpoznanych gatunków z biblioteki; dla każdego wybierz grupę docelową (np. własny tag `Anime` → Animacja) albo zostaw osobno, potem **Save**. Połączenia zapisują się w konfiguracji wtyczki (`GenreMerges`).

### Opcjonalne repozytorium katalogu (usuwa baner szczegółów)

[`plugin/repository/`](../plugin/repository/) zawiera `manifest.json` + paczki `FinStream_<wersja>.zip` (najnowsza: `FinStream_1.2.0.0.zip`; generowane przez `pack.ps1`, manifest wskazuje tylko najnowszą wersję).

1. Hostuj cały katalog `plugin/repository/` przez HTTP(S) (nginx, GitHub Releases/raw, prosty file server).
2. W wygenerowanym `manifest.json` zamień `https://YOUR_HOST/finstream-plugin-repo` na prawdziwy URL bazowy (musi wskazywać na ten sam host, z którego pobierze się zip).
3. Jellyfin → Dashboard → Plugins → **Repositories** → Add:
   - Name: `FinStream`
   - URL: `https://twoj-host/.../manifest.json`
4. Catalog → zainstaluj / zaktualizuj FinStream, albo zostaw sideload — po dodaniu repo GUID jest znajdowany i baner szczegółów znika.

### Zachowanie klientów

| Stan wtyczki | Zachowanie aplikacji |
|---|---|
| Zainstalowana (Top10 OK) | Layout + Top 10 z wtyczki (TMDB trending); bez CommunityRating |
| Brak / błąd Top10 | Rząd Top 10 znika — **bez** fallbacku na oceny |
| Brak wtyczki (tryb ograniczony, nieobsługiwany) | Domyślny layout rzędów; kolekcje liczone ze zbiorów (BoxSet) Jellyfin; podobne filmy tylko z Jellyfin |

Endpointy (wymagają sesji użytkownika Jellyfin):

- `GET /FinStream/Ping` — wykrycie wtyczki (`ok`, nazwa, wersja)
- `GET /FinStream/BrowseConfig` — layout (`homeSlots` / `moviesSlots` / `seriesSlots`), bez kluczy API
- `GET /FinStream/Top10?scope=home|movies|series` — uporządkowane ID pozycji
- `GET /FinStream/Genres?lang=pl|en` — katalog gatunków z biblioteki, połączonych między językami (klucz grupy, etykiety, nazwy z biblioteki, liczniki filmów / seriali)
- `GET /FinStream/MovieSimilar?itemId={guid}` — podobne filmy z TMDB dopasowane do biblioteki
- `GET /FinStream/MovieCollection?itemId={guid}` — kolekcja filmu (TMDB)
- `GET /FinStream/SeriesCollection?itemId={guid}` — uniwersum serialu (TheTVDB)
- `GET /FinStream/MovieCollections` — katalog kolekcji filmowych

Tylko administrator (używane przez stronę konfiguracji):

- `POST /FinStream/RefreshTop10` — odświeża Top 10 i kolekcje
- `GET /FinStream/Top10Status` — stan kluczy, liczniki, czasy odświeżenia
- `GET /FinStream/PluginUpdate` — porównuje zainstalowaną wtyczkę z kanałem `plugin` w GitHub `latest.json`
- `POST /FinStream/PluginUpdate` — pobiera nowszy zip przez instalator Jellyfin; wymagany restart serwera

## Konta testowe

Przygotuj min. 2 konta użytkowników na serwerze do testów ekranu profili.

## Domyślne ustawienia aplikacji

- **Nazwa:** FinStream
- **Języki UI:** English (domyślny po instalacji) + Polski
- **Desktop:** Windows (Compose Desktop, wymaga zainstalowanego VLC)
- **Transkodowanie:** HLS fallback włączony
- **Offline downloads:** włączone na mobile (folder aplikacji `FinStreamDownloads`, Wi‑Fi)
- **Dystrybucja:** sideload APK / instalator MSI (Windows)

## Self-signed SSL

W ustawieniach serwera w aplikacji włącz **Zezwól na niezaufane certyfikaty** (tylko dla sieci domowej).
