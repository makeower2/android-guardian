# Android Guardian

Česká aplikace pro Android 8.0+. Pomáhá zjistit, zda k telefonu, poloze, účtům nebo zprávám uživatele nemá přístup jiná osoba, a od verze 0.3 také, kde se na internetu objevují jeho osobní údaje. Vše zpracovává lokálně, bez reklam a bez analytiky. Internet používá jen ke kontrole aktualizací. Je zdarma.

**Stav: verze 0.3.0 – přidán modul Ochrana digitální identity a kontrola aktualizací. 62 testů prochází v simulaci Androidu 8, 10 a 13. Verze 0.3.0 na skutečném telefonu zatím netestována – viz [docs/04_TESTY.md](docs/04_TESTY.md).**

## Stažení
**[⬇ Stáhnout nejnovější verzi (APK)](https://github.com/makeower2/android-guardian/raw/main/download/AndroidGuardian.apk)**

1. Otevři odkaz v prohlížeči telefonu a stáhni soubor `AndroidGuardian-…apk`.
2. Otevři ho. Telefon se zeptá na povolení instalace z prohlížeče – povol.
3. **Po instalaci povolení zase vypni** (Nastavení → Aplikace → Speciální přístup → Instalace neznámých aplikací). Guardian ho jinak správně nahlásí jako riziko.

Pravost APK si můžeš ověřit otiskem podpisového certifikátu (SHA-256):
`F0:FE:BF:A8:3C:72:87:04:C6:85:70:94:35:52:11:C0:8E:75:6D:BA:C8:5E:92:AC:D9:E4:1D:5A:FB:7E:37:62`

> Aktualizace: novou verzi stačí nainstalovat přes starou, data zůstanou zachována (stejný podpisový klíč).

## Co umí
- Detekci zařízení (výrobce, model, Android, záplata, nadstavba) a přehled dostupných kontrol.
- 20 automatických kontrol: poloha a poloha na pozadí, mikrofon, kamera, SMS, hovory a kontakty, přístup k oznámením, služby usnadnění, správci zařízení, rizikové kombinace oprávnění, nástroje vzdáleného přístupu, VPN, instalace mimo obchod, ladění USB, zámek obrazovky, stáří záplat, SIM, pracovní profil…
- Centrum přístupů třetích osob s ručními návody (Google Maps, účet Google, WhatsApp, Telegram, Signal, Messenger, Samsung, přesměrování hovorů přes MMI kódy, ochrana SIM).
- Skóre se srážkami a pokrytím, které počítá jen provedené kontroly.
- Lokální historii, porovnání změn mezi kontrolami, export a sdílení (jen po potvrzení).
- Plánované kontroly (WorkManager) ve třech režimech dohledu a upozornění.
- **Aktivní ochranu (0.2.0, vše volitelné):**
  - *Hlídání přihlášení:* okamžitý poplach, když Google, WhatsApp, Telegram, Signal nebo Meta oznámí nové přihlášení či propojené zařízení, nebo když přijde nevyžádaný ověřovací kód v SMS. Text oznámení se neukládá.
  - *Okamžitý dohled:* do pár sekund zachytí instalaci aplikace, zapnutí služby usnadnění, přístupu k oznámením nebo ladění USB.
  - *Firewall:* lokální VPN, která odřízne od internetu podezřelé aplikace a nástroje vzdáleného ovládání. Volitelně umí karanténu nových aplikací a režim uzamčení. Data nikam neposílá.
  - *Úklid přístupů:* průvodce, který odhlásí všechna ostatní zařízení ze všech účtů a pomůže změnit hesla. Řeší i dávná cizí přihlášení. Po 30 dnech připomene opakování.
- Před odblokováním aplikace ve firewallu vede k vymazání jejích dat a odebrání oprávnění a odebrání oprávnění ověří (0.2.1).
- **Ochranu digitální identity (0.3.0):** kontrola vlastního čísla, e-mailu a jména (dotazy pro Google, Seznam, Bing a DuckDuckGo se otevřou v prohlížeči), uložení nálezů přes Sdílet → Guardian, katalog služeb typu ClarityCheck, šablony žádostí o výmaz, opravu a vyřazení z vyhledávače podle GDPR, evidence žádostí s připomínkou, samostatné hodnocení identity. Podrobnosti: [docs/06_OCHRANA_IDENTITY.md](docs/06_OCHRANA_IDENTITY.md).
- **Kontrolu aktualizací (0.3.0):** jediné použití internetu, a to jen na vyžádání nebo po zapnutí. Stáhne malý soubor s číslem verze z GitHubu, nic neodesílá.
- Rozpoznává aplikace, které umí číst i odesílat SMS (možné přeposílání ověřovacích kódů).

## Dokumentace
- [Technická analýza, matice kompatibility, knihovny, oprávnění, omezení](docs/01_TECHNICKA_ANALYZA.md)
- [Sestavení na Lubuntu](docs/02_SESTAVENI_LUBUNTU.md)
- [Uživatelská příručka](docs/03_UZIVATELSKA_PRIRUCKA.md)
- [Ochrana digitální identity – změny, návod, zdroje, omezení, testy](docs/06_OCHRANA_IDENTITY.md)
- [Testy](docs/04_TESTY.md)

## Rychlé sestavení
```bash
./gradlew assembleDebug
```

## Licence
Apache License 2.0 – viz [LICENSE](LICENSE).
