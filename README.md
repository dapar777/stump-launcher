# Stump Launcher

Jednoduchý launcher pro Android pro babičku – velké písmo, málo tlačítek, vzhled podle manuálu
[solarqt](https://github.com/dapar777/solarqt) (Solarized, světlé i tmavé téma).

## Co umí

- **Domovská obrazovka:** čas, baterie velkým číslem, čtyři oblíbení lidé k zavolání jedním klepnutím
  (podržením se změní), Zprávy s počtem nepřečtených, Fotoaparát, Fotky, Aplikace, Vytočit číslo.
- **Velká zamknutá obrazovka:** po rozsvícení displeje se přes systémový zámek ukáže velký čas, baterie,
  zmeškané hovory (s tlačítkem Zavolat zpět) a nové SMS; displej svítí nastavitelnou dobu
  (30 s – 5 min od posledního dotyku). Dole decentní logo Stump Labs.
- **Čtení zprávy** velkým písmem i přes zámek, Zavolat zpět, Napsat odpověď.
- **Znělka Stump Labs** při spuštění (klepnutím se přeskočí).
- **Nastavení** (podržet čas na domovské obrazovce, nebo Aplikace → Nastavení): oprávnění,
  výchozí domovská obrazovka, zapnutí zamknuté obrazovky a znělky.

## Sestavení

Push do `main` spustí GitHub Actions (`.github/workflows/build.yml`): sestaví podepsané APK
a uloží ho do `apk/`, záznam sestavení do `sestaveni/`.

Lokálně: `./gradlew assembleRelease` → `app/build/outputs/apk/release/Stump-Launcher-v<verze>.apk`.

APK je podepsané klíčem `app/stump.keystore` (soukromé repo, jen pro rodinu), takže nové verze
jdou instalovat přes staré.
