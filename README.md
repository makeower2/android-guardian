# Android Guardian

Česká aplikace pro Android 8.0+. Pomáhá zjistit, zda k telefonu, poloze, účtům nebo zprávám uživatele nemá přístup jiná osoba. Funguje plně lokálně, bez internetu, bez reklam a bez analytiky. Je zdarma.

**Stav: verze 0.1.0 – první funkční verze (etapy 1–4 a základ etapy 5). APK se sestavuje, 23 testů prochází (včetně simulace Androidu 8, 10 a 13). Na skutečném telefonu zatím netestováno – viz [docs/04_TESTY.md](docs/04_TESTY.md).**

## Stažení
**[⬇ Stáhnout nejnovější verzi (APK)](https://github.com/makeower2/android-guardian/releases/latest)**

1. Otevři odkaz v prohlížeči telefonu a stáhni soubor `AndroidGuardian-…apk`.
2. Otevři ho. Telefon se zeptá na povolení instalace z prohlížeče – povol.
3. **Po instalaci povolení zase vypni** (Nastavení → Aplikace → Speciální přístup → Instalace neznámých aplikací). Guardian ho jinak správně nahlásí jako riziko.

Pravost APK si můžeš ověřit otiskem podpisového certifikátu (SHA-256):
`F0:FE:BF:A8:3C:72:87:04:C6:85:70:94:35:52:11:C0:8E:75:6D:BA:C8:5E:92:AC:D9:E4:1D:5A:FB:7E:37:62`

> Verze 0.1.0 zatím nebyla testována na fyzickém telefonu – jen v simulaci Androidu 8, 10 a 13.

## Co umí
- Detekci zařízení (výrobce, model, Android, záplata, nadstavba) a přehled dostupných kontrol.
- 20 automatických kontrol: poloha a poloha na pozadí, mikrofon, kamera, SMS, hovory a kontakty, přístup k oznámením, služby usnadnění, správci zařízení, rizikové kombinace oprávnění, nástroje vzdáleného přístupu, VPN, instalace mimo obchod, ladění USB, zámek obrazovky, stáří záplat, SIM, pracovní profil…
- Centrum přístupů třetích osob s ručními návody (Google Maps, účet Google, WhatsApp, Telegram, Signal, Messenger, Samsung, přesměrování hovorů přes MMI kódy, ochrana SIM).
- Skóre se srážkami a pokrytím, které počítá jen provedené kontroly.
- Lokální historii, porovnání změn mezi kontrolami, export a sdílení (jen po potvrzení).
- Plánované kontroly (WorkManager) ve třech režimech dohledu a upozornění.

## Dokumentace
- [Technická analýza, matice kompatibility, knihovny, oprávnění, omezení](docs/01_TECHNICKA_ANALYZA.md)
- [Sestavení na Lubuntu](docs/02_SESTAVENI_LUBUNTU.md)
- [Uživatelská příručka](docs/03_UZIVATELSKA_PRIRUCKA.md)
- [Testy](docs/04_TESTY.md)

## Rychlé sestavení
```bash
./gradlew assembleDebug
```

## Licence
Apache License 2.0 – viz [LICENSE](LICENSE).
