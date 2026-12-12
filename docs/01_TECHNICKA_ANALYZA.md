# Android Guardian – technická analýza (etapa 1)

Značky jistoty: **[Jisté]** = ověřeno dokumentací API nebo testem · **[Pravděpodobné]** = silný úsudek, ověřit na reálném zařízení · **[Odhad]** = doplněná mezera.

## 0. Co je potřeba vědět předem

1. **Zadání slibuje víc, než běžná aplikace na Androidu umí.** Nejdůležitější otázky z modulu G („s kým sdílím polohu“, „která zařízení čtou můj WhatsApp“, „kdo je přihlášen k mému Google účtu“) **nelze zjistit automaticky žádnou veřejnou cestou** [Jisté]. Google Maps, WhatsApp ani účet Google tyto údaje jiným aplikacím neposkytují. Hlavní prioritu aplikace proto pokrývají *řízené ruční kontroly*, ne skenování. Aplikace to uživateli říká otevřeně.
2. **Nejsilnější automatické signály stalkerwaru** jsou: aktivní služba usnadnění přístupu, přístup k oznámením, správce zařízení, chybějící ikona v launcheru, instalace mimo obchod a poloha na pozadí. To všechno Guardian zjistí [Jisté]. Komerční stalkerware (mSpy, FlexiSPY a podobné) se na Androidu bez rootu prakticky vždy opírá o kombinaci těchto oprávnění [Pravděpodobné].
3. **Profesionální spyware** (Pegasus, Predator) zneužívá zranitelnosti systému a běžná aplikace ho nevidí [Jisté]. V aplikaci se to opakuje na několika místech.
4. **Google Play** omezuje oprávnění `QUERY_ALL_PACKAGES` [Jisté]. Bezpečnostní aplikace jsou výslovně povolená výjimka, ale prochází se schvalováním. Distribuce APK mimo Play (GitHub Releases, F-Droid) je zdarma a bez tohoto omezení.
5. **Room a navigační knihovna se záměrně nepoužívají.** Zadání je jmenuje jako preferenci. Čisté SQLite a vlastní jednoduchá navigace ale znamenají o dvě závislosti a jeden generátor kódu (KSP) méně. Sestavení je tak rychlejší na slabém PC a ubývá chyb. Pokud datový model naroste (etapa 5 a dál), lze přejít na Room bez změny UI.

## 1. Rozdělení funkcí

### A) Plně realizovatelné běžnou aplikací
| Funkce | API | Min. Android |
|---|---|---|
| Model, výrobce, verze, úroveň záplaty | `Build`, `Build.VERSION.SECURITY_PATCH` | 8.0 |
| Seznam všech aplikací a udělených runtime oprávnění | `PackageManager.getInstalledPackages(GET_PERMISSIONS)`, `requestedPermissionsFlags` + `QUERY_ALL_PACKAGES` | 8.0 (od 11 nutné `QUERY_ALL_PACKAGES`) |
| Poloha / mikrofon / kamera / SMS / výpis hovorů / kontakty – kdo má oprávnění | totéž | 8.0 |
| Poloha na pozadí („Povolit vždy“) | `ACCESS_BACKGROUND_LOCATION` granted | 10 (na 8–9 neexistuje – každá poloha = i na pozadí) |
| Aktivní služby usnadnění | `AccessibilityManager.getEnabledAccessibilityServiceList` + `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` | 8.0 |
| Aktivní správci zařízení | `DevicePolicyManager.getActiveAdmins()` | 8.0 |
| Aplikace s přístupem k oznámením | `NotificationManagerCompat.getEnabledListenerPackages` | 8.0 [Pravděpodobné – čte Secure nastavení, na některých nadstavbách může vrátit prázdné] |
| Výchozí SMS a telefonní aplikace | `Telephony.Sms.getDefaultSmsPackage`, `TelecomManager.defaultDialerPackage` | 8.0 |
| Aktivní VPN (ano/ne) | `NetworkCapabilities.TRANSPORT_VPN` | 8.0 |
| Aplikace schopné vytvořit VPN | `queryIntentServices("android.net.VpnService")` | 8.0 |
| Zámek obrazovky | `KeyguardManager.isDeviceSecure` | 8.0 |
| Ladění USB / možnosti vývojáře | `Settings.Global.ADB_ENABLED`, `DEVELOPMENT_SETTINGS_ENABLED` | 8.0 |
| Zdroj instalace aplikace | `getInstallSourceInfo` (11+), `getInstallerPackageName` (8–10) | 8.0 |
| Skrytá ikona (aplikace bez spouštěcí aktivity) | `queryIntentActivities(MAIN/LAUNCHER)` | 8.0 |
| Stav SIM, operátor, změna operátora mezi kontrolami | `TelephonyManager.simState/simOperator` (bez oprávnění) | 8.0 |
| Pracovní profil | `UserManager.getUserProfiles` | 8.0 |
| Porovnání stavu s minulou kontrolou, historie, export | lokální SQLite, SAF `CreateDocument` | 8.0 |
| Plánované kontroly | WorkManager (periodické, min. 15 min) | 8.0 |
| Otevření telefonu s MMI kódem bez vytočení | `Intent.ACTION_DIAL` (bez oprávnění) | 8.0 |

### B) Realizovatelné s omezeními
| Funkce | Omezení |
|---|---|
| „Vždy“ vs. „jen při používání“ u mikrofonu/kamery | Stav AppOps cizí aplikace vyžaduje systémové oprávnění. **Nelze ověřit**, aplikace to tak i hlásí [Pravděpodobné – `checkOpNoThrow` pro cizí UID vyžaduje `UPDATE_APP_OPS_STATS`]. |
| Přístup k údajům o používání, zobrazení přes aplikace, instalace z neznámých zdrojů | Jde o AppOps oprávnění. Vidíme, kdo o ně **žádá**, ale ne, kdo je **má**. Zobrazuje se jako „nelze ověřit“ s odkazem do nastavení. |
| Bezdrátové ladění (`adb_wifi_enabled`), trvalá VPN (`always_on_vpn_app`) | Skryté klíče nastavení. Na Androidu 12+ s targetSdk ≥ 31 bývají nečitelné, pak výsledek „nelze ověřit“ [Pravděpodobné]. |
| Která aplikace provozuje aktivní VPN | Veřejně nedostupné. Hlásí se jen „VPN je aktivní“. |
| Historie použití mikrofonu, kamery a polohy | Jen systémový přehled ochrany soukromí (Android 12+). Guardian ho otevře, sám ho číst nemůže. |
| Plánované kontroly | WorkManager nezaručuje interval. Xiaomi, Huawei, Oppo, Vivo a Samsung úlohy často ruší. Aplikace zobrazuje návod podle výrobce. |
| Upozornění | Na Androidu 13+ jen po souhlasu (`POST_NOTIFICATIONS`). |
| Detekce nové aplikace | Implicitní broadcast `PACKAGE_ADDED` se na Androidu 8+ v manifestu nedoručí. Nové aplikace se tedy zjistí až při další kontrole (porovnání snímků). |
| Lokální firewall (VpnService) | Proveditelné (vzor NetGuard). Jen jedna VPN najednou, bez dešifrování HTTPS. Pro přeposílání paketů je nutné oprávnění `INTERNET`. Odloženo na etapu 6. |

### C) Vyžaduje ruční kontrolu uživatele
- Sdílení polohy v Google Maps, Family Link, Life360 a dalších.
- Zařízení přihlášená k účtu Google, bezpečnostní události, aplikace s přístupem k účtu.
- WhatsApp (propojená zařízení), Telegram (aktivní relace), Signal, Messenger, účet Samsung.
- Přesměrování hovorů: MMI kódy `*#21#`, `*#61#`, `*#62#`, `*#67#`. Odpověď vrací operátor, aplikace ji nemůže přečíst.
- Zabezpečení SIM u operátora a účty chráněné SMS kódem.

U každé ruční kontroly může uživatel označit „v pořádku / problém“. Označení se zapíše do historie a započítá do skóre. Neoznačená kontrola je šedá a do skóre se nepočítá.

### D) Nerealizovatelné bez systémových oprávnění nebo rootu
- Číst seznam osob, se kterými se sdílí poloha v jiných aplikacích.
- Vidět relace a přihlášená zařízení ve WhatsAppu, Telegramu nebo účtu Google.
- Automaticky odebírat oprávnění jiným aplikacím nebo vypínat jejich služby.
- Nepřetržitě zaznamenávat každé použití mikrofonu nebo kamery jinými aplikacemi.
- Zjistit identitu osoby podle telefonního čísla. Zadání to zakazuje a aplikace to nedělá.
- Číst ICCID, IMSI nebo vlastní telefonní číslo (od Androidu 10 jen pro systémové aplikace a operátora).
- Odhalit spyware, který zneužívá zranitelnosti jádra nebo systému.
- Dešifrovat HTTPS provoz.

## 2. Matice kompatibility (Android 8–15)

| Kontrola | 8.0–8.1 (26–27) | 9 (28) | 10 (29) | 11 (30) | 12–12L (31–32) | 13 (33) | 14–15 (34–35) |
|---|---|---|---|---|---|---|---|
| Oprávnění aplikací | ✔ | ✔ | ✔ | ✔ (QUERY_ALL_PACKAGES) | ✔ | ✔ | ✔ |
| Poloha na pozadí | ≈ (= jakákoli poloha) | ≈ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Služby usnadnění, správci, oznámení | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Aktivní VPN | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Bezdrátové ladění | – (neexistuje) | – | – | ? | ? | ? | ? |
| Stav eSIM | – | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Systémový přehled soukromí (odkaz) | – | – | – | – | ✔ | ✔ | ✔ |
| Upozornění bez dotazu | ✔ | ✔ | ✔ | ✔ | ✔ | – (souhlas) | – (souhlas) |
| Zdroj instalace | ✔ (starší API) | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |

✔ dostupné · ≈ dostupné s jiným významem · ? záleží na zařízení (skrytý klíč) · – nedostupné

**Rozhodnutí o minSdk 26** [Jisté]: AndroidX Core, Compose, Material 3 a WorkManager podporují minSdk 21. Žádná použitá knihovna minimum 26 nezvyšuje. Pod 26 by chyběly `java.time`, notifikační kanály a `isDeviceSecure` (23). Android 7 má dnes zanedbatelný podíl a jeho podpora by přinesla další větve kódu.

**Výrobci** [Pravděpodobné]: všechny kontroly používají jen AOSP API. Výsledky se mezi značkami liší hlavně v tom, které obrazovky nastavení lze otevřít. Aplikace proto zkouší řetězec záměrů, od přesné obrazovky po obecné Nastavení, a při neúspěchu napíše, co má uživatel najít ručně. Druhý rozdíl je v ukončování práce na pozadí: aplikace zobrazí upozornění podle výrobce a odkaz na automatické spouštění (Xiaomi, Huawei) nebo optimalizaci baterie. Huawei bez Google služeb: automatické kontroly fungují, návody pro účet Google je nutné projít na jiném zařízení.

## 3. Architektura

```
UI (Jetpack Compose, Material 3)   ← jediná Activity, záložky + zásobník detailů
   │  StateFlow<UiState>
GuardianViewModel                   ← orchestrace, akce uživatele, log
   │
Scanner (koordinátor, Mutex)        ← jedna kontrola najednou, Dispatchers.IO
   ├─ DeviceInfo      – profil zařízení, nadstavba, poznámky výrobce
   ├─ AppInventory    – PackageManager → AppInfo (čistá data)
   ├─ SystemProbe     – usnadnění, správci, oznámení, VPN, ADB, SIM… (null = nelze zjistit)
   ├─ RiskEngine      – kombinace oprávnění → úroveň rizika (čistý Kotlin, testovaný)
   ├─ Checks          – 20 automatických kontrol → CheckResult
   ├─ Guides          – ruční kontroly → CheckResult (MANUAL / DONE)
   ├─ ScoreCalc       – skóre + pokrytí (čistý Kotlin, testovaný)
   └─ GuardianDb      – SQLite: události, kontroly, snímek aplikací, ruční označení
WorkManager ScanWorker → Scanner → Notifier (jen nové změny nad prahem režimu)
   (WorkManager se inicializuje na vyžádání přes Configuration.Provider, ne přes App Startup)
```

Principy:
- **Pravdivost na úrovni typů.** `SystemState` používá `null` pro „nelze zjistit“. Každý `CheckResult` nese `status`, `source`, `timestamp` a `limits`. Skóre počítá jen `DONE`.
- **Čisté jádro.** Rozhodovací logika (RiskEngine, ScoreCalc, Guides, modely) nemá závislost na Androidu, takže se testuje na JVM bez emulátoru.
- **Internet jen pro aktualizace (od 0.3.0).** Verze 0.1–0.2 oprávnění `INTERNET` neměly. Od 0.3.0 se používá výhradně v `update/Updater.kt` pro dotaz na `version.json` (šifrovaně, bez odesílání dat). Žádný jiný kód síť nepoužívá. Odkazy na myaccount.google.com otevírá prohlížeč na pokyn uživatele.

## 4. Struktura projektu

```
android-guardian/
├─ app/src/main/java/cz/guardian/android/
│  ├─ GuardianApp.kt, MainActivity.kt, BuildConfigInfo.kt
│  ├─ data/      GuardianDb.kt (SQLite), Prefs.kt
│  ├─ device/    DeviceInfo.kt
│  ├─ scan/      Models, AppModel, AppInventory, SystemProbe, RiskEngine, Checks,
│  │             Guides, ScoreCalc, Scanner, Report
│  ├─ work/      Monitoring.kt (WorkManager, notifikace)
│  └─ ui/        Root, Components, Actions, GuardianViewModel, theme/, screens/
├─ app/src/test/…   JVM unit testy jádra
├─ docs/            analýza, sestavení, příručka, testy
└─ gradle/libs.versions.toml
```

## 5. Bezplatné nástroje pro Lubuntu
OpenJDK 17, Android SDK Command-line Tools, Gradle (přes wrapper), libovolný editor (VS Code / VSCodium, Kate, vim). Android Studio je volitelné. Postup je v `02_SESTAVENI_LUBUNTU.md`.

## 6. Minimální parametry PC
| | Bez Android Studia (doporučeno pro slabý PC) | S Android Studiem |
|---|---|---|
| RAM | 4 GB (8 GB pohodlně) | 8 GB min., 16 GB doporučeno |
| Disk | ~6 GB (SDK ~3 GB + cache Gradle ~2 GB) | ~15 GB |
| CPU | 64bit, 2 jádra | 4 jádra |
| Emulátor | potřebuje KVM a ≥ 8 GB RAM; na slabém PC raději skutečný telefon přes USB | |

První sestavení na slabém PC trvá 5–15 minut, další 1–3 minuty [Odhad].

## 7. Pořadí implementace (podle přínosu)
1. ✅ Inventář aplikací a oprávnění, usnadnění, správci, oznámení: nejsilnější signály stalkerwaru.
2. ✅ Centrum přístupů osob s ručními návody: hlavní priorita zadání, kterou jinak pokrýt nelze.
3. ✅ Dashboard, skóre s pokrytím, historie, export.
4. ✅ WorkManager, porovnání snímků, upozornění, režimy dohledu (základ etapy 5).
5. ⏳ Přístup k údajům o používání (UsageStats, volitelný). Ukáže, které podezřelé aplikace v posledních dnech skutečně běžely.
6. ⏳ Lokální VPN firewall (etapa 6). Vysoká složitost, nízký přínos pro odhalení přístupu osob, a konflikt s jinými VPN.
7. ⏳ Instrumentační testy na emulátorech API 26/29/33/35, přesun textů do `strings.xml`.

## 8. Rizika
| Riziko | Dopad | Opatření |
|---|---|---|
| Uživatel považuje „zelenou“ za důkaz čistého telefonu | Falešný pocit bezpečí | Pokrytí vedle skóre, odstavec „Co Guardian nevidí“ u každé kontroly |
| Stalkerware si všimne odinstalace a útočník eskaluje | Fyzické ohrožení uživatele | Upozornění v onboardingu a u podezřelé aplikace: nejprve plán bezpečí |
| Výrobce změní obrazovky nastavení | Odkaz neotevře správné místo | Řetězec záměrů + Toast s ručním postupem |
| Google Play odmítne `QUERY_ALL_PACKAGES` | Nelze publikovat v Play | Distribuce přes GitHub Releases / F-Droid; žádost do Play jako „device security“ |
| Skryté klíče Settings se stanou nečitelnými | Kontrola ADB přes Wi-Fi nebo trvalé VPN = „nelze ověřit“ | Už ošetřeno (null → RESTRICTED) |
| WorkManager zabit nadstavbou | Plánované kontroly neproběhnou | Návod pro výrobce, poslední kontrola viditelná na dashboardu |
| Falešně pozitivní nálezy (hodinky, správci hesel s usnadněním) | Zbytečný strach | Severity střední, ne vysoká; „vysoká“ jen u kombinací (skrytá ikona, mimo obchod) |
| Cesty v menu Google, WhatsApp a Telegram se mění | Návod zastará | Návody jsou v jednom souboru (`Guides.kt`) a dají se snadno aktualizovat |
| Netestováno na skutečném telefonu | Rozdíly mezi nadstavbami výrobců | Viz `04_TESTY.md`: Robolectric ověřil Android 8, 10 a 13; další krok je fyzické zařízení |

## 9. Knihovny a licence
| Knihovna | Verze | Licence | Síť |
|---|---|---|---|
| Kotlin stdlib + coroutines | 2.0.21 | Apache 2.0 | ne |
| AndroidX Core KTX | 1.15.0 | Apache 2.0 | ne |
| AndroidX Activity Compose | 1.9.3 | Apache 2.0 | ne |
| AndroidX Lifecycle (runtime, compose, viewmodel) | 2.8.7 | Apache 2.0 | ne |
| Jetpack Compose (BOM) + Material 3 + Material Icons Core | 2024.12.01 | Apache 2.0 | ne |
| AndroidX WorkManager | 2.10.0 | Apache 2.0 | ne (`ACCESS_NETWORK_STATE` jen pro omezení úloh) |
| JUnit (jen testy) | 4.13.2 | EPL 1.0 | ne |
| Robolectric (jen testy) | 4.14.1 | MIT | stahuje jádra Androidu z Maven Central při prvním testu |
| AndroidX Test Core, Compose UI Test (jen testy) | 1.6.1 / BOM | Apache 2.0 | ne |

Nepoužívá se žádné reklamní ani analytické SDK, Firebase ani Google Play Services. Všechny knihovny jsou zdarma.

## 10. Oprávnění Guardianu
| Oprávnění | Proč | Typ |
|---|---|---|
| `QUERY_ALL_PACKAGES` | Bez něj Android 11+ vrátí jen malou část aplikací | instalační |
| `ACCESS_NETWORK_STATE` | Zjištění aktivní VPN | instalační |
| `POST_NOTIFICATIONS` | Volitelná upozornění (Android 13+ se ptá) | runtime |
| `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK` | Plán kontrol, dohled a firewall přežijí restart | instalační |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Okamžitý dohled (jen po zapnutí, vždy s viditelným oznámením) | instalační |
| `BIND_VPN_SERVICE` (služba) | Firewall – systém se před zapnutím zeptá na souhlas | systémový dialog |
| `BIND_NOTIFICATION_LISTENER_SERVICE` (služba) | Hlídání přihlášení – uživatel povoluje ručně v Nastavení | zvláštní přístup |
| `INTERNET` (od 0.3.0) | Jen kontrola aktualizací: GET na raw.githubusercontent.com, na vyžádání nebo po zapnutí automatické kontroly | instalační |

## 11. Aktivní ochrana (verze 0.2.0)

**Změna pravidla zadání.** Zadání říká, že Guardian „nesmí zaznamenávat obsah oznámení“. Hlídání přihlášení musí obsah oznámení *číst*, jinak upozornění nerozpozná. Uživatel tuto změnu odsouhlasil. Platí tyto zásady:
- Služba čte jen oznámení balíčků Google (gms, Gmail), WhatsApp, Telegram, Signal, Messenger, Facebook, Instagram a výchozí SMS aplikace. Ostatní oznámení ignoruje hned na prvním řádku.
- Text se zpracuje v paměti (`AlertMatcher`, čistá funkce) a zahodí se. Do databáze se uloží jen kategorie, např. „Bezpečnostní upozornění: Telegram“.
- Text se nikam neodesílá. Jediný síťový kód (`Updater`) stahuje jen číslo verze a žádná data nepřijímá od listeneru.
- U komunikačních aplikací se reaguje jen na oznámení, jejichž titulek je název služby. Zprávy od lidí se tak nevyhodnocují.

| Modul | Technika | Co nezvládne |
|---|---|---|
| Hlídání přihlášení | `NotificationListenerService` | Přihlášení, která vznikla před zapnutím. Služby, které upozornění posílají jen e-mailem na jiné zařízení. Změny formulací (vzory jsou v jednom souboru). Android 13+ u aplikace instalované mimo obchod vyžaduje „Povolit omezená nastavení“. |
| Okamžitý dohled | služba v popředí, `ACTION_PACKAGE_ADDED/REPLACED`, `ContentObserver` na `Settings.Secure` / `Global` | Změny správců zařízení a oprávnění se zachytí až plánovanou kontrolou. Agresivní správa baterie (Xiaomi, Huawei) může službu ukončit. |
| Firewall | `VpnService` jen s `addAllowedApplication` pro blokované aplikace, pakety se zahazují. Guardian sám síť nepoužívá (kromě kontroly aktualizací přes fyzickou síť). | Současně běží jen jedna VPN. Neblokuje SMS ani přesměrování u operátora. Zablokovaná aplikace může data sbírat a odeslat je později. Spyware se službou usnadnění může VPN vypnout. To Guardian zaznamená (`onRevoke`) a ohlásí. |
| Vyčištění před odblokováním | `AppAccess.residual()` čte povolená oprávnění (`requestedPermissionsFlags`), služby usnadnění, přístup k oznámením a správce zařízení | Odebrat oprávnění nebo vymazat data jiné aplikace smí jen systém (`REVOKE_RUNTIME_PERMISSIONS`, `CLEAR_APP_USER_DATA` jsou podpisová oprávnění). Vymazání dat nelze ověřit. |
| Úklid přístupů | průvodce s odkazy (`Cleanup.kt`), stav v nastavení | Nic neprovádí sám. Kroky dělá uživatel v nastavení služeb. |
| Přeposílání SMS | pravidlo v `RiskEngine`: čtení/příjem SMS + odesílání SMS + (mimo obchod, skrytá nebo se silným přístupem) = Podezřelá | Odeslání SMS jinou aplikací nelze zablokovat. |

„Zablokovat přeposílání hesel a ovládání na dálku“ je tedy řešeno nepřímo: firewall odřízne podezřelé aplikace a nástroje vzdáleného přístupu od internetu, hlídání odhalí převzetí účtu a úklid zneplatní uniklá hesla i relace.

## 12. Známá omezení verze 0.2.0
- Texty jsou zatím přímo v kódu, ne v `strings.xml`. Aplikace je jen česká, ale lokalizace bude vyžadovat přesun textů.
- Kontrola „jednotlivého modulu“ spustí celou kontrolu (trvá sekundy), aby výsledky byly konzistentní.
- Bez UsageStats (etapa 5b).
- Android Keystore se v této verzi nepoužívá. Aplikace neukládá žádné tajemství (hesla, tokeny), které by bylo co šifrovat. Databáze je v soukromém úložišti aplikace a je vyřazena ze zálohování. Šifrování databáze (SQLCipher) by přidalo ~3 MB nativních knihoven a ochrana by stejně stála na stejném zámku telefonu.
- Vydavatele aplikace Android běžné aplikaci spolehlivě nesděluje. Místo něj se zobrazuje zdroj instalace.
