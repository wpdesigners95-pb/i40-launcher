# Launcher i40 – instrukcja

## ⬇ [POBIERZ APK](https://github.com/wpdesigners95-pb/i40-launcher/releases/latest/download/I40Launcher.apk)

Własny ekran główny do radia z Androidem w Hyundaiu i40 (1280×720).
Zegar i data po polsku, pogoda, prędkość z GPS, karta radia FM i dok z 6 skrótami, które ustawiasz sam.

## 1. Otwórz projekt w Android Studio

Rób to na prywatnym komputerze, bo służbowy ma blokady instalacji.

1. Zainstaluj Android Studio: https://developer.android.com/studio
2. Rozpakuj ten folder, np. do `C:\Projekty\I40Launcher`.
3. W Android Studio wybierz **File → Open** i wskaż folder `I40Launcher`.
4. Poczekaj, aż na dole skończy się „Gradle sync”. Za pierwszym razem pobiera ok. 1–2 GB, więc może to trwać kilka minut.
   Jeśli zapyta o JDK, wybierz wbudowany (JetBrains Runtime 17 lub nowszy).

## 2. Zbuduj plik APK

**Build → Build App Bundle(s) / APK(s) → Build APK(s)**

Gotowy plik znajdziesz w:
`app/build/outputs/apk/debug/app-debug.apk`
(Android Studio pokaże w rogu link „locate”).

## 3. Zainstaluj w radiu

1. Skopiuj `app-debug.apk` na pendrive i podłącz go do radia.
2. Otwórz plik w menedżerze plików radia i wybierz **Zainstaluj**.
   Za pierwszym razem trzeba zezwolić na instalację z nieznanych źródeł.
3. Uruchom „Launcher i40” i **zezwól na dostęp do lokalizacji** (potrzebny do prędkości i pogody).

## 4. Ustaw jako ekran główny

1. Naciśnij **Home**. Android zapyta, którego launchera użyć: wybierz **Launcher i40 → Zawsze**.
2. Jeśli nie zapyta: **Ustawienia → Aplikacje → Aplikacje domyślne → Aplikacja ekranu głównego**.
   W niektórych radiach ten wybór jest w ustawieniach fabrycznych albo w ustawieniach wyglądu.

**Powrót do starego launchera:** w tym samym miejscu wybierz fabryczny. Nic nie jest kasowane.

## 5. Obsługa

- **Dok (dolny pasek):** krótko klikasz, żeby otworzyć aplikację. Przytrzymujesz, żeby wybrać inną aplikację do tego przycisku.
  Za pierwszym razem launcher sam próbuje dopasować nawigację, telefon, Android Auto / CarPlay, muzykę, wideo i ustawienia.
- **Środkowy trójkąt:** lista wszystkich aplikacji.
- **Karta radia:** kliknięcie otwiera radio, a przytrzymanie wybiera aplikację radia. Strzałki wysyłają „następny / poprzedni”.
- **Prędkość:** z GPS radia, działa bez internetu. Zielona kropka = jest sygnał GPS, szara = brak.
- **Pogoda:** z serwisu Open-Meteo, odświeżana co 30 min. Potrzebuje internetu (SIM w radiu albo hotspot z telefonu).
  Bez sieci pokazuje ostatnie dane.

## Gdyby coś nie działało

- **Błąd podczas budowania w Android Studio:** skopiuj treść błędu (zakładka „Build” na dole) i wklej mi ją.
- **Strzałki radia nie przełączają stacji:** to zależy od aplikacji radia producenta. Wtedy obsługuj stacje w samym radiu.
- **Grafika auta:** plik `app/src/main/res/drawable-nodpi/auto_tyl.png`. Możesz go podmienić na inny PNG o tej samej nazwie.
