# Świąteczne bingo

Bingo 3 × 3 na święta dla 2 osób w jednej sieci Wi‑Fi. Serwer działa na komputerze, a gra się na telefonach z Androidem i na iPhone'ach.

<p>
<img src="zrzuty/1-pusta-plansza.png" width="240" alt="Pusta plansza">
<img src="zrzuty/3-w-trakcie.png" width="240" alt="Plansza w trakcie wypełniania">
<img src="zrzuty/4-pelna-plansza.png" width="240" alt="Wypełniona plansza">
</p>

## Zasady

- Do ustalonej godziny każdy wpisuje na swoją planszę dziewięć rzeczy, które jego zdaniem się wydarzą.
- Gdy coś się wydarzy, gracz dotyka pola. Pole zalicza się, gdy potwierdzi to druga osoba.
- Wygrywa pierwsza pełna plansza. Jeśli do końca gry nikt jej nie ma, wygrywa największa liczba linii, a przy remisie liczba zaliczonych pól.
- Cudze wpisy są ukryte. Widać tylko treść pola, które czeka na potwierdzenie.
- Godziny, start, usuwanie graczy i nową grę ustawia się tylko na komputerze z serwerem, pod adresem `http://localhost:8765/gospodarz`. Panel podpowiada wpisywanie do 16:00, gra od 16:00 do 19:45.

## Serwer

Potrzebny jest [Node.js](https://nodejs.org) 18 lub nowszy. W Windowsie uruchom `URUCHOM-SERWER.bat`, a na Macu lub Linuksie:

```
node serwer/serwer.js
```

W oknie pojawi się adres, który w razie potrzeby wpisuje się w aplikacji. Serwer nie ma szyfrowania ani haseł, więc używaj go tylko w sieci domowej.

## iPhone

1. Na Macu z Xcode 15 lub nowszym otwórz `ios/SwiateczneBingo.xcodeproj`.
2. W **Signing & Capabilities** celu SwiateczneBingo wybierz swój zespół (Team). Wystarczy zwykłe konto Apple. Jeśli Xcode zgłosi, że identyfikator jest zajęty, zmień **Bundle Identifier** na własny.
3. Podłącz iPhone'a, włącz na nim Tryb programisty (Ustawienia > Prywatność i ochrona) i naciśnij **Run**.
4. Jeśli iPhone zablokuje aplikację, zaufaj swojemu kontu w Ustawienia > Ogólne > VPN i zarządzanie urządzeniem.
5. Po uruchomieniu zezwól aplikacji na dostęp do sieci lokalnej.

Przy darmowym koncie Apple aplikacja działa 7 dni, potem trzeba ją zainstalować ponownie. Wymagany jest iOS 16 lub nowszy.

## Android

Gotowa aplikacja to plik [swiateczne-bingo.apk](swiateczne-bingo.apk). Żeby zbudować ją samodzielnie:

otwórz folder `android` w Android Studio albo uruchom w nim:

```
./gradlew :app:assembleRelease
```

Powstanie plik `swiateczne-bingo.apk`. Gdy serwer działa, telefony mogą go pobrać spod adresu widocznego w oknie serwera.

## Testy

- Zasady gry: `node --test` w folderze `serwer`
- Android: `./gradlew :app:testDebugUnitTest` w folderze `android`
- iPhone: test w symulatorze uruchamia się na GitHubie po każdej zmianie
