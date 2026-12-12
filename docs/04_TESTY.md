# Testovací plán a výsledky

## Verze 0.3.0 (12. 12. 2026)
| Co | Stav | Poznámka |
|---|---|---|
| Unit a Robolectric testy | **62/62 PROŠLO** (2× po sobě, druhý běh vynucený `--rerun`) | nové: `IdentityLogicTest` (13), `IdentityDbTest` (4: upgrade DB v1 → v2 bez ztráty historie, CRUD, smazání identity nesmaže historii telefonu), UI testy modulu Identita a příjmu sdíleného odkazu |
| Původní testy | **všechny prošly beze změny logiky** | upraven jen UI test: Nastavení se otevírá ikonou ⚙ a text o internetu se změnil |
| Lint | **0 chyb** | |
| Manifest | **OVĚŘENO** | přibylo `INTERNET` (jen aktualizace); `networkSecurityConfig` zakazuje nešifrovaný provoz |
| Release APK | **PROŠLO** | 1,45 MB, stejný podpis (aktualizace přes 0.2.x zachová data) |
| Skutečný telefon | **NEOTESTOVÁNO** | |

Opraveno díky testům: klepnutí na text u zaškrtávacího políčka ho nezaškrtlo (souhlas v modulu Identita, vyčištění aplikace, úklid přístupů).

## Verze 0.2.1 (11. 12. 2026)
Přidáno vyčištění aplikace před odblokováním. Nový test `AppAccessTest` (Android 8 a 13): odinstalovaná aplikace, hlášení jen skutečně povolených citlivých oprávnění. Celkem **41/41 PROŠLO**, lint 0 chyb. Při souběhu s lintem a sestavením jednou vypršel časový limit UI testu; samostatné spuštění prošlo.

## Výsledky k verzi 0.2.0 (11. 12. 2026)

| Co | Stav | Poznámka |
|---|---|---|
| `assembleDebug`, `assembleRelease` (podepsané) | **PROŠLO** | 1,37 MB, otisk certifikátu shodný s 0.1.0 (aktualizace přes starou verzi funguje) |
| Lint | **0 chyb** | jen varování o novějších verzích knihoven |
| Manifest | **OVĚŘENO** | INTERNET stále chybí; přibyly FOREGROUND_SERVICE(_SPECIAL_USE), RECEIVE_BOOT_COMPLETED |
| Unit testy celkem | **37/37 PROŠLO** | z toho nové: `ProtectionLogicTest` (12) – AlertMatcher (Telegram, WhatsApp, Google, Gmail, SMS kód, ignorování zpráv od lidí), FirewallPolicy (výchozí pravidla, systémové aplikace, ruční výjimky, karanténa, uzamčení), Cleanup, přeposílání SMS |
| UI: Domů → Aktivní ochrana → Firewall → Úklid přístupů | **PROŠLO** (Android 8.0 a 13) | Robolectric |
| Skutečná VPN, listener oznámení, služba v popředí | **NEOTESTOVÁNO** | Robolectric je neumí spustit doopravdy – nutný test na telefonu |

### Ruční test na telefonu (0.2.0)
1. Aktivní ochrana → Firewall → Zapnout → potvrdit dialog VPN. V liště se objeví klíček VPN.
2. U libovolné neškodné aplikace (např. prohlížeč) přepnout „internet“ na blokováno → stránka se nenačte. Přepnout zpět → načte se.
3. Zapnout jinou VPN → Guardian musí poslat upozornění „Firewall byl vypnut“.
4. Zapnout Okamžitý dohled → nainstalovat libovolnou aplikaci → do ~5 s upozornění.
5. Povolit hlídání přihlášení → přihlásit se do Telegramu/WhatsApp Web z jiného zařízení → poplach.
6. Restart telefonu → dohled i firewall se samy obnoví.

## Výsledky k verzi 0.1.0 (10. 12. 2026)

| Co | Stav | Poznámka |
|---|---|---|
| Sestavení debug APK (`assembleDebug`) | **PROŠLO** | AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, minSdk 26. Kompilace bez chyb napoprvé. |
| Sestavení release APK (`assembleRelease`, R8) | **PROŠLO** | 1,3 MB, nepodepsané (podpis viz návod) |
| Lint (`lintDebug`) | **0 chyb**, 29 varování | Varování: dostupné novější verze knihoven (27), 1× zbytečná kontrola SDK, 1× nepoužitý prostředek |
| Výsledný manifest | **OVĚŘENO** | `aapt dump permissions`: oprávnění INTERNET v APK není |
| Unit testy jádra (RiskEngine, ScoreCalc, InstallSource, Guides) | **18/18 PROŠLO** | čistý JVM |
| Kompletní kontrola (`Scanner.run`) na simulovaném Androidu 8.0, 10 a 13 | **3/3 PROŠLO** | Robolectric 4.14.1. Žádná kontrola neskončila chybou. Skrytá aplikace s polohou na pozadí je rozpoznána. Nová aplikace se objeví v protokolu změn. |
| UI: onboarding → všech 6 záložek → detail kontroly → ruční návod s MMI kódy → označení → změna režimu | **2/2 PROŠLO** (Android 8.0 a 13) | Robolectric + Compose UI test |
| Android 15 (API 35) v Robolectricu | **NEOTESTOVÁNO** | Jádro Android 15 pro Robolectric nešlo stáhnout (Maven Central HTTP 429). Test je omezen souborem `CachedSdkProvider.kt`. |
| Skutečný emulátor | **NEPROVEDENO** | Vývojový kontejner nemá KVM |
| Fyzická zařízení (Samsung, Xiaomi…) | **NEPROVEDENO** | – |

**Co Robolectric neověří:** chování nadstaveb výrobců, skutečné obrazovky Nastavení, plánování WorkManageru v čase, úsporu baterie a skutečné systémové služby. Robolectric je simuluje, takže výsledky kontrol na skutečném telefonu se mohou lišit. Kód nespadne, ale některé údaje mohou být „nelze ověřit“. První test na skutečném telefonu je proto stále nutný.

Spuštění všech testů:
```bash
./gradlew testDebugUnitTest
```
První spuštění stahuje jádra Androidu pro Robolectric (~400 MB).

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
| Soukromí | `aapt dump permissions` – INTERNET jen kvůli aktualizacím; `adb shell dumpsys netstats` – provoz jen při kontrole aktualizace | emulátor |
| Pravdivost | nainstalovat testovací APK s usnadněním + skrytou ikonou → musí být „Podezřelá konfigurace“; zapnout ladění USB → nález | emulátor |
