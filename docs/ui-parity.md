# UI parity checklist

Źródło prawdy treści browse: **Android TV** (`android/tv`) — `BrowseController` / `LibraryRepository`.

| Platforma | Moduł | Shell nawigacji |
|---|---|---|
| Android TV | `android/tv` | Górne menu D-pad: Search · Home · Seriale · Filmy · My List (Leanback-only) |
| **Telefon + tablet** | `android/app` | Dolny pasek Home · Search · My List + skróty Seriale/Filmy u góry Home |
| Desktop | `desktop/app` | Top nav web-like (Home · Series · Films · New & Hot · My List) |

## Dwa shell’e nawigacji

- **Smart TV** → górne menu (`TvMainShell` w APK TV)
- **Telefon + tablet** → dolny pasek + skróty u góry Home w APK mobile (`:android:app`)

Tablet używa tego samego APK co telefon (`com.finstream.app` / `MainScreen` z `android/ui`). APK TV (`com.finstream.tv`) jest wyłącznie Leanback — bez trybu touch/tablet.

## Znane różnice platform

Shell’e Compose (phone, TV, desktop) są osobne — nowe UI trzeba świadomie dociągać do każdej platformy.

| Obszar | Telefon / tablet | Android TV | Desktop |
|---|---|---|---|
| Nawigacja | Bottom nav + chipy Home | Top nav D-pad | Top nav web-like |
| PiP | Tak (Home podczas odtwarzania) | Nie | Nie |
| Watch Next / Preview Channel | Nie | Tak (lokalne plakaty) | Nie |
| Downloads offline | Tak | Nie | Nie |
| Ustawienia — Kategorie (sloty Home) | Ograniczone / inny UX | Pełna zakładka Kategorie | Brak / uproszczone |
| Ustawienia / aktualizacja | Tak | Tak | Tak (menu profilu → Ustawienia: serwer, język, odtwarzanie, MSI) |
| Język PL/EN w Settings | Tak | Tak | Tak |
| Deep linki `finstream://` | Tak | Tak | Nie |
| Cast → FinStream TV (Jellyfin Sessions) | Tak (szczegóły) | Receiver | Tak (szczegóły) |

## Macierz browse (treść)

| Sekcja | TV | Tablet | Telefon | Desktop |
|---|---|---|---|---|
| Home | ✅ | ✅ | ✅ | ✅ |
| Seriale | ✅ top nav | ✅ skrót u góry Home | ✅ skrót u góry Home | ✅ |
| Filmy | ✅ top nav | ✅ skrót u góry Home | ✅ skrót u góry Home | ✅ |
| My List | ✅ | ✅ dolny tab | ✅ dolny tab | ✅ |
| Search | ✅ top nav | ✅ dolny tab | ✅ dolny tab | ✅ sidebar |
| Karuzela hero | ✅ | ✅ | ✅ | ✅ |
| Kontynuuj / lista / ostatnio | ✅ | ✅ | ✅ | ✅ |
| Dokumentalne | ✅ | ✅ | ✅ | ✅ |

## Nawigacja (shell)

| Element | Telefon / tablet | |
|---|---|---|
| Dolny pasek | Home · Search · My List | Home · Search · Moja lista |
| Seriale / Filmy | Skróty (chip) u góry Home | Skróty u góry Home |
| Search | Dolny tab | Dolny tab |
| Profil | Top bar | Avatar w top barze |
| Trailer na browse | Nie | Nie |
| Clips / Games | Poza scope | Poza scope Jellyfin |

## Wspólna logika (`shared`)

| Komponent | Status |
|---|---|
| `BrowseController` + `BrowseSection` | ✅ |
| `CatalogController` + `CatalogType` | ✅ |
| `SearchController` | ✅ |
| `RemotePlaybackRepository` + `JellyfinWebSocketSession` | ✅ cast phone/desktop → TV |

## Player

| Platforma | Status |
|---|---|
| Android TV | ExoPlayer + skip intro/recap/outro + next episode overlay + pilot zgodny z Android TV (macierz poniżej) |
| Telefon / tablet | ExoPlayer + skip intro/recap/outro + next episode overlay (dotyk) |
| Desktop | VLCJ w oknie; głośność w overlay, pełny ekran dwuklikiem, raport postępu, autoplay z ustawień |

### Android TV — macierz pilota

| Przycisk | Overlay ukryty | Overlay widoczny |
|---|---|---|
| OK / Center | Pauza + overlay, fokus Play; drugie OK = play | Aktywuje fokus (Play wznawia; skip, audio…) |
| Lewo / Prawo | ±10 s live seek | ±10 s live seek (preview na root; bez scrub+OK) |
| Góra / Dół | Peek overlay (bez pauzy) | Nawigacja fokusem (↑ skip ↔ ↓ play ↔ audio) |
| Wstecz | Wyjście z playera | Chowa overlay / menu → dopiero wyjście |
| Play/Pause (hardware) | Play / pause | Play / pause |

- Overlay auto-hide po ~5 s (odtwarzanie)
- Krótki peek (~2 s) po starcie odtwarzania
- Skip Intro / Recap — auto-fokus + peek gdy segment aktywny
- Napisy końcowe serialu — strefa outro (segment Jellyfin lub fallback 90 s); odliczanie auto-odcinka tylko w ostatnich 15 s
- Next Episode overlay — odliczanie, „Odtwórz następny”, „Oglądaj napisy końcowe”; Back anuluje auto-odcinek
- Ustawienie „Autoodtwarzanie następnego odcinka” (domyślnie włączone) w Playback Settings
- **Przerwa binge** — po 5 kolejnych odcinkach w sesji playera: pełnoekranowy prompt „Oglądam dalej”; bez potwierdzenia nie startuje 6. odcinek; Back na pilocie wyjście jak zwykle
- Wskaźnik ±10 s przy seeku z pilota (ukryty i widoczny overlay)
- D-pad L/R na TV = zawsze live ±10 s (bez trybu scrub + OK). Scrub/Trickplay pozostaje dla innych ścieżek UI.

### Test manualny — player TV (D-pad)

- [ ] Start odtwarzania → overlay znika po ~5 s
- [ ] OK → pauza + overlay, fokus na Play; drugie OK → wznawia
- [ ] Play na pilocie po pauzie (overlay widoczny) → wznawia odtwarzanie
- [ ] Play/Pause (hardware) → toggle play/pause niezależnie od overlayu (poza menu audio/napisy)
- [ ] L/R → live ±10 s z ukrytym i widocznym overlay (bez OK do zatwierdzenia)
- [ ] Fokus na audio/napisy → OK aktywuje opcję (nie wznawia „ślepo”)
- [ ] Góra/Dół → peek bez pauzy (overlay ukryty)
- [ ] Wstecz → chowa overlay, drugi Wstecz wychodzi
- [ ] Skip Intro → fokus + OK
- [ ] Audio/napisy → panel boczny, Wstecz zamyka
- [ ] Koniec odcinka (ostatnie 15 s) → Next Episode overlay, fokus na „Odtwórz następny”
- [ ] „Oglądaj napisy końcowe” → brak auto-next po końcu odcinka
- [ ] Back podczas odliczania → anulowanie auto-next, napisy grają dalej
- [ ] Autoplay wyłączony w ustawieniach → pill „Pomiń napisy końcowe”, brak odliczania
- [ ] Po 5 auto-odcinkach z rzędu → prompt „Oglądam dalej”; OK startuje 6.; Back wychodzi z playera

## Ustawienia — Kategorie (TV)

- Zakładka **Kategorie** w ustawieniach: Home / Seriale / Filmy (My List bez zmian)
- Domyślnie wypełnione sloty = obecny układ rzędów w aplikacji (14 / 7 / 7)
- Każdy slot: opcjonalna nazwa, typ kategorii (picker z grupami), opcjonalny gatunek, w górę/w dół
- **Brak** w pickerze = wyłączenie rzędu; **Dodaj kategorię** do max 20 slotów
- Zapis odświeża browse bez restartu aplikacji

## Test matrix

- [x] TV — top nav D-pad, trailery na fokus, profile overlay
- [x] Tablet — dolny nav, `MainScreen`, bez TV top nav
- [x] Telefon — ten sam shell co tablet (`MainScreen`)
- [x] Desktop — top nav web-like, Who’s Watching, detail modal, `BrowseController`

## APK

| Artefakt | Package | Build |
|---|---|---|
| TV (Leanback) | `com.finstream.tv` | `scripts/build-tv-apk.ps1` → `dist/` |
| Telefon + tablet | `com.finstream.app` | `:android:app:assembleDebug` / `scripts/build-phone-apk.ps1` |
