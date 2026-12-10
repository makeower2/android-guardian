# Testovací plán a výsledky

## Výsledky k verzi 0.1.0 (prosinec 2026)

| Co | Stav | Poznámka |
|---|---|---|
| Unit testy jádra (RiskEngine, ScoreCalc, InstallSource, Guides) – 18 testů | **PROŠLO** | Spuštěno na JVM (Kotlin 2.0.21, JUnit 4) samostatně, bez Android SDK |
| Sestavení APK (`./gradlew assembleDebug`) | **NEPROVEDENO** | Vývojové prostředí nemělo k dispozici Android SDK. Kód nebyl zkompilován proti android.jar. |
| Instrumentační / UI testy | **NEPROVEDENO** | Nebyl k dispozici emulátor ani zařízení |
| Testy na fyzických zařízeních | **NEPROVEDENO** | – |

Dokud neproběhne první sestavení, považuj verzi 0.1.0 za **neověřený zdrojový kód**, ne za hotové APK.

## Plán (etapa 7)
| Oblast | Jak | Zařízení / emulátor |
|---|---|---|
| Android 8.0, 9, 10, 11, 12, 13, 14, 15 | spuštění, kompletní kontrola, každá obrazovka | emulátory AOSP API 26, 28, 29, 30, 31, 33, 34, 35 (označit „jen emulátor“) |
| Nadstavby | odkazy do nastavení, notification listeners, WorkManager po 24 h | fyzicky: Samsung, Xiaomi/Redmi, Pixel/Motorola (dle dostupnosti) |
| Displeje | 320 dp široký, tablet, velikost písma 200 % | emulátor |
| Slabé zařízení | 2 GB RAM, 300+ aplikací – doba kontroly | emulátor s omezenou RAM |
| Úspora baterie | Doze (`adb shell dumpsys deviceidle force-idle`), zda se kontrola odloží a neselže | emulátor |
| Chybějící oprávnění | zamítnutí upozornění, odebrání během běhu | Android 13+ |
| Vypnuté služby | vypnutá poloha, bez SIM, režim letadlo | emulátor |
| Instalace, aktualizace, odinstalace | `adb install -r` přes starou verzi – data zůstanou; odinstalace smaže vše | emulátor |
| Ztráta dat | „Smazat všechna data“ → onboarding, žádné pády | emulátor |
| Soukromí | ověřit `aapt dump permissions` – žádné INTERNET; `adb shell dumpsys netstats` – žádný provoz | emulátor |
| Pravdivost | nainstalovat testovací APK s usnadněním + skrytou ikonou → musí být „Podezřelá konfigurace“; zapnout ladění USB → nález | emulátor |
