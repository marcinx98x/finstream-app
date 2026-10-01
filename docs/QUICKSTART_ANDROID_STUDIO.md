# Szybki start — Android Studio

## 1. Sync (jednorazowo)

1. **File → Settings → Build, Execution, Deployment → Build Tools → Gradle**
2. **Gradle JDK** → wybierz **Embedded JDK** (jbr z Android Studio, np. jbr-21)  
   Projekt kompiluje kod do **Java 17**, ale Gradle może działać na JDK 17 lub 21 — ważne, żeby wybrany JDK **istniał** w IDE.
3. **Apply → OK**
4. **File → Sync Project with Gradle Files**

Katalog `.idea/` nie jest w repozytorium (gitignore) — ustawienie Gradle JDK z kroku 2 trzeba wybrać raz na świeżym klonie. Wymagane Android Studio **Narwhal 3 Feature Drop (2025.1.3)** lub nowsze (AGP 8.13) oraz Android SDK Platform 36.

Jeśli sync nadal pada: **File → Invalidate Caches → Invalidate and Restart**, potem powtórz kroki 1–4.

## 2. Uruchom aplikację

### Konfiguracje Run — co wybrać

Konfiguracje Run nie są w repozytorium. Po udanym Gradle Sync Android Studio tworzy je automatycznie:

| Konfiguracja | Moduł Gradle | Kiedy używać |
|---|---|---|
| **`android.app`** | `:android:app` | telefon / tablet (mobilna) |
| **`android.tv`** | `:android:tv` | Android TV |

Jeśli ich brak: **Run → Edit Configurations → + → Android App**, nazwa dowolna (np. `app` / `tv`), moduł `FinStream.android.app` lub `FinStream.android.tv` (w części wersji AS z sufiksem `.main`), Launch: *Default Activity*.

Przycisk **Run ▶** jest **szary**, dopóki Gradle Sync się nie powiedzie.

### Mobile (`android.app`)

1. Konfiguracja Run: **`android.app`**
2. Emulator: **Tools → Device Manager → Create Device → Pixel 8 → API 34+**
3. Wybierz emulator na liście urządzeń obok konfiguracji Run
4. **Run ▶** (Shift+F10)

### Android TV (`android.tv`)

1. Konfiguracja Run: **`android.tv`**
2. Emulator TV: **Tools → Device Manager → Television (4K)** lub podobny AVD z leanback
3. Wybierz emulator TV na liście urządzeń
4. **Run ▶**

## 3. Pierwsze logowanie Jellyfin

1. Wpisz URL serwera, np. `http://192.168.0.10:8096`
2. Self-signed HTTPS → zaznacz **Zezwól na niezaufane certyfikaty SSL**
3. Kliknij **Połącz** → zaloguj się
4. Powinien pojawić się ekran Home z rzędami treści

## 4. APK (alternatywa bez Run)

Gotowy plik po buildzie:

```
android/app/build/outputs/apk/debug/app-debug.apk
android/tv/build/outputs/apk/debug/finstream-tv-<wersja>-vc<kod>.apk
dist/finstream-app-<wersja>-vc<kod>.apk   # telefon/tablet (scripts/build-phone-apk.ps1)
dist/finstream-tv-<wersja>-vc<kod>.apk    # TV, gotowy plik do pendrive (scripts/build-tv-apk.ps1)
```

Skrypty `build-phone-apk.ps1` / `build-tv-apk.ps1` podbijają wersję (zapisują ją w `build.gradle.kts` modułu), budują wariant debug z sufiksem `-RC` i kopiują APK do `dist\`, np. `finstream-app-2.0.20-RC-vc145.apk`, `finstream-tv-7.0.40-RC-vc504.apk`.

Instalacja przez Gradle (emulator lub telefon pod USB):

```powershell
# w katalogu głównym repozytorium
.\gradlew.bat :android:app:installDebug
.\gradlew.bat :android:tv:installDebug
```

Instalacja gotowego APK:

```powershell
adb install android\app\build\outputs\apk\debug\app-debug.apk
adb install -r dist\finstream-tv-7.0.40-RC-vc504.apk   # podstaw najnowszy plik z dist\
```

## 5. Aktualizacja na Android TV (adb)

Zalecany sposób — skrypt buduje APK (`assembleDebug`, bez podbijania wersji) i instaluje z fallbackiem (gdy podpis się nie zgadza). `adb` musi być w `PATH`:

```powershell
# w katalogu głównym repozytorium
.\scripts\install-tv-debug.ps1
```

TV po Wi‑Fi (debug sieciowy włączony na urządzeniu):

```powershell
.\scripts\install-tv-debug.ps1 -Device "192.168.0.50:5555"
```

Ręczna aktualizacja (gdy skrypt nie wchodzi):

```powershell
.\gradlew.bat :android:tv:assembleDebug
adb uninstall com.finstream.tv
adb install android\tv\build\outputs\apk\debug\finstream-tv-<wersja>-vc<kod>.apk
```

Na TV instaluj wyłącznie APK modułu TV (**`finstream-tv-*.apk`**, `com.finstream.tv`), nie `app-debug.apk` / `finstream-app-*.apk`.

## 6. Instalacja / aktualizacja z pendrive (bez adb)

APK modułu TV jest podpisywany **stałym kluczem lokalnym**
(`android/tv/keystore/finstream-debug.keystore`, poza repozytorium — wygeneruj go raz poleceniem
`keytool` z README, sekcja „TV signing key”), więc kolejne wersje budowane na tym komputerze mają
**ten sam podpis** i aktualizują się z pendrive bez odinstalowywania. Bez pliku build używa domyślnego
klucza debug Androida.

1. Na PC zbuduj APK:

```powershell
# w katalogu głównym repozytorium
.\scripts\build-tv-apk.ps1
```

2. Skopiuj plik z folderu **`dist\`** na pendrive (plik z najwyższym `vc`, np. `finstream-tv-7.0.40-RC-vc504.apk`). Skrypt `build-tv-apk.ps1` tworzy go automatycznie — **nie** używaj starego pliku z pendrive.
3. Na TV: menedżer plików → otwórz APK → zainstaluj (włącz instalację z nieznanych źródeł, jeśli zapyta).
4. Na ekranie profili sprawdź wersję (np. `v7.0.40-RC`) — potwierdza, że zainstalowałeś nowy build.

### „App not installed” — checklista

| Przyczyna | Co zrobić |
|-----------|-----------|
| **Inny podpis** (najczęstsze) | **Ustawienia → Aplikacje →** `com.finstream.tv` → **Odinstaluj**, potem zainstaluj APK ponownie (jednorazowo) |
| **Stary plik na pendrive** | Zbuduj na PC: `.\scripts\build-tv-apk.ps1` i skopiuj **nowy** plik z `dist\` (sprawdź `vc` w nazwie) |
| **Zła aplikacja** | Tylko moduł TV (`com.finstream.tv`), nie `app-debug.apk` |

Pierwsza instalacja z **nowym** podpisem koliduje ze starą wersją (zbudowaną innym kluczem) — trzeba ją **raz** odinstalować:

1. **Ustawienia → Aplikacje →** znajdź aplikację (pakiet `com.finstream.tv`)
2. **Odinstaluj** (usuwa lokalną sesję Jellyfin na urządzeniu)
3. Zainstaluj plik z `dist\` ponownie

Od tej pory kolejne aktualizacje z pendrive przejdą **bez** odinstalowywania
(o ile `versionCode` w [`android/tv/build.gradle.kts`](../android/tv/build.gradle.kts) rośnie).

## Problemy?

| Objaw | Co zrobić |
|---|---|
| **Run szary** | Sync failed → napraw **Gradle JDK** (sekcja 1), potem Sync |
| `Invalid Gradle JDK configuration found` | Settings → Gradle → **Embedded JDK** / jbr-21, nie `jbr-17` |
| Brak `android.app` / `android.tv` na liście Run | Najpierw udany Sync; potem Run → Edit Configurations → + → Android App z modułem `FinStream.android.app` / `FinStream.android.tv` (sekcja 2) |
| Gradle sync failed (inne) | Build → Clean Project, potem Sync |
| Emulator nie startuje | Device Manager → pobierz system (Download) |
| Mobile app na emulatorze TV | Utwórz AVD telefonu (Pixel) — TV launcher nie pokazuje app z `LAUNCHER` |
| Brak połączenia z Jellyfin | Ten sam Wi‑Fi co serwer; poprawny URL z `http://` lub `https://` |
| **App not installed** (pendrive) | Checklista sekcji 6: odinstaluj `com.finstream.tv` (inny podpis) **lub** skopiuj świeży plik z `dist\` (stary APK na pendrive) |
| **App not installed** (adb) | `.\scripts\install-tv-debug.ps1 -Fresh` (odinstaluje i zainstaluje od nowa) |
| Zła aplikacja na TV | Tylko **`finstream-tv-*.apk`**, nie `app-debug.apk` / `finstream-app-*.apk` |
| TV po Wi‑Fi (adb) | Ustawienia deweloperskie → Debug sieciowy → `adb connect IP:5555` |
