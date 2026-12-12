# Ochrana digitální identity – verze 0.3.0

Návrh a analýza: [05_ANALYZA_OCHRANA_IDENTITY.md](05_ANALYZA_OCHRANA_IDENTITY.md). Záloha před úpravami: větev `zaloha-0.2.1` (commit 132f979).

## 1. Přehled změn

**Nové**
- Záložka **Identita** (mezi Přístupy a Aplikace) s obrazovkami:
  - Moje údaje
  - Zkontrolovat moje telefonní číslo
  - Zkontrolovat můj e-mail
  - Najít moje veřejné údaje
  - Kde se objevují moje informace
  - Služby typu ClarityCheck
  - Jak odstranit moje údaje
  - Historie kontrol
- **Domů** je rozdělena na **A. Ochrana telefonu**:
  - původní skóre beze změny výpočtu;
  - nový přehled 9 oblastí, každá s vlastním stavem;
  - aktivní ochrana a podrobnosti.

  a na **B. Ochrana digitální identity**: samostatný stav (Nezačato / V pořádku / Vyžaduje pozornost / Otevřená rizika) s průhlednými čísly a 6 vstupy. Hodnocení identity se do skóre telefonu nezapočítává.
- **Příjem sdílených odkazů:** v prohlížeči Sdílet → Android Guardian otevře formulář nového nálezu.
- **Kontrola aktualizací** (Nastavení → Aktualizace): ruční, nebo automatická jednou denně, pokud ji zapneš. Při nové verzi přijde upozornění.
- **Připomínky:**
  - nová kontrola digitální stopy po 30, 90 nebo 180 dnech;
  - kontrola žádostí po uplynutí 30 dní.

  Obě běží v rámci plánované kontroly.

**Změněné**
- Nastavení se přesunulo do ikony ⚙ vpravo nahoře na Domů. Dolní lišta má dál 6 položek.
- Manifest: přibylo oprávnění `INTERNET` (jen aktualizace), `networkSecurityConfig` (jen HTTPS) a filtr pro sdílení textu.
- Databáze verze 2: jen **přidané** tabulky `id_items`, `id_searches`, `id_findings`, `id_requests`, `id_verified`. Stávající data se nemění, ověřeno testem upgradu.
- Firewall: Guardian už nepřidává sám sebe do VPN, pokud je co blokovat. Kontrola aktualizací navíc jde přes fyzickou síť, takže funguje i při zapnutém firewallu.
- Zaškrtávací políčka v dialozích se zaškrtnou i klepnutím na text (oprava chyby z 0.2.x).

**Nové soubory:** `identity/` (IdentityModels, Variants, Queries, Catalog, Templates, IdentityScore, IdentityStore), `update/Updater.kt`, `ui/screens/IdentityScreens.kt`, `res/xml/network_security_config.xml`, `download/version.json`.

## 2. Návod k používání
1. **Identita → Začít.** Potvrď, že prověřuješ pouze své údaje.
2. **Moje údaje:** přidej telefon, e-mail a jméno a příjmení. Volitelně vyplň podpis (jméno a kontakt) do žádostí.
3. **Zkontrolovat moje telefonní číslo:**
   - Guardian ukáže varianty zápisu (+420 777 123 456, 777123456…).
   - Vyber vyhledávač a u každé oblasti klepni na „Hledat v …“: celý web, weby pro vyhledávání osob, sociální sítě, dokumenty, katalogy a „kdo volal“.
   - Před prvním hledáním Guardian vysvětlí, co se předá a komu.
4. **Zkontrolovat můj e-mail:** totéž, navíc:
   - odkazy na Have I Been Pwned a Mozilla Monitor (úniky dat);
   - tlačítko „Zapsat výsledek: e-mail je v úniku“;
   - doporučení k zabezpečení účtů.
5. **Uložení nálezu:** v prohlížeči Sdílet → Android Guardian, nebo „Přidat nález“. Vyplň kategorii a co jsi skutečně viděl(a). Po uložení nabídne Guardian další kroky: podrobnosti, otevřít stránku, prověřit odstranění, nerelevantní.
6. **Kde se objevují moje informace:** nálezy podle kategorií. U každého vidíš web, co bylo nalezeno, proč je to důležité, zdroj a data. Nález můžeš označit jako relevantní nebo nerelevantní, nebo jako vyřešený.
7. **Jak odstranit moje údaje:**
   - Vyber typ žádosti: výmaz (čl. 17), oprava (čl. 16), námitka (čl. 21), nebo vyřazení z vyhledávače.
   - Text uprav, zkopíruj nebo předej e-mailové aplikaci (odesíláš ty).
   - Pak klepni na „Žádost jsem odeslal/a“. Guardian za 30 dní připomene kontrolu.
   - Stavy žádosti: odpověď přišla / vyřízeno / odmítnuto. Při odmítnutí nabídne odkaz na ÚOOÚ.
8. **Služby typu ClarityCheck:** katalog s údaji, možností odstranění, odkazy a stavem ověření. Po kontrole odkazů je označ jako ověřené.
9. **Doporučení:** nastav si Google „Výsledky o vás“. Je to jediné bezplatné automatické hlídání a upozornění posílá Google.

## 3. Použité externí zdroje
| Zdroj | Použití | Předávaná data | Cena |
|---|---|---|---|
| raw.githubusercontent.com (repozitář projektu) | kontrola aktualizací (`version.json`) | nic kromě IP adresy a času dotazu | zdarma |
| github.com | stažení APK v prohlížeči | IP adresa | zdarma |
| Google, Seznam, Bing, DuckDuckGo | vyhledávání otevřené v prohlížeči uživatele | hledaný údaj, IP adresa, údaje prohlížeče | zdarma |
| Weby v katalogu (ClarityCheck, Truecaller, Sync.ME, Getcontact, Spokeo, Whitepages, Firmy.cz, Zlaté stránky, justice.cz, ARES, Facebook, Instagram, LinkedIn, TikTok, Google Výsledky o vás, Bing, Seznam, HIBP, Mozilla Monitor, ÚOOÚ) | jen odkazy otevřené uživatelem | co uživatel na webu sám zadá | zdarma (některé služby nabízejí placené přehledy – Guardian je nepoužívá) |

Guardian sám nečte výsledky žádného webu a nepoužívá žádné API.

## 4. Omezení
- **Automatické prohledávání internetu není možné zdarma a legálně.** Hledá uživatel v prohlížeči. Guardian připraví dotazy a zpracuje nálezy.
- „Upozornění na nový výskyt“ vychází jen z nálezů, které uložil uživatel. Automaticky hlídat umí jen Google „Výsledky o vás“ (mimo Guardian).
- Kontrola úniků e-mailu je ruční: API Have I Been Pwned je placené.
- **Odkazy v katalogu nebyly ověřeny** z vývojového prostředí, protože síťová politika neumožnila weby otevřít. Všechny jsou ve stavu „Neověřeno“. Kde jsem si adresou nebyl jistý, je místo odkazu návod, kde ho na webu najít.
- Guardian neověřuje, že nález patří uživateli. Shody jmen a převedená čísla jsou běžné.
- Šablony žádostí nejsou právní služba. Výsledek není zaručen: zákonné rejstříky (justice.cz, ARES) výmaz neumožňují a služby mimo EU nemusí GDPR respektovat.
- Připomínky a automatická kontrola aktualizací běží jen při zapnutém automatickém dohledu a Android jejich čas nezaručuje.
- Aktualizace se instaluje přes prohlížeč a systémový instalátor. Guardian sám nic neinstaluje (nemá `REQUEST_INSTALL_PACKAGES`). Android přijme jen APK se stejným podpisem.
- Kontrola aktualizací přes fyzickou síť při zapnutém firewallu je ověřená jen úvahou, ne na zařízení [Pravděpodobné].

## 5. Výsledky testování
Viz [04_TESTY.md](04_TESTY.md), sekce 0.3.0:
- 62/62 testů prošlo, z toho 21 nových;
- lint bez chyb;
- APK podepsané stejným klíčem.

Na fyzickém telefonu zatím netestováno.

## 6. Potvrzení zachování původních funkcí
- Kód kontrol, firewallu, dohledu, hlídání přihlášení a úklidu (`scan/`, `firewall/`, `watch/`) se nezměnil. Výjimky:
  - pravidlo, kdy se Guardian přidává do VPN;
  - doplněná přístupnost zaškrtávacích políček.
- Všech 41 původních testů dál prochází, logika testů se nezměnila. Upravena jen navigace v UI testu (⚙ místo záložky Nastavení) a text o internetu.
- Upgrade databáze z 0.2.x zachová historii (`IdentityDbTest.upgradeFromV1_keepsEvents_addsIdentityTables`).
- „Smazat údaje ochrany identity“ nesmaže data ochrany telefonu (test `crud_andWipe`). „Smazat všechna data“ smaže obojí.

## 7. Potvrzení nulových nákladů
Nepřidány žádné placené služby, API, databáze, servery, hosting ani předplatné. Aktualizace se hostují v bezplatném veřejném repozitáři GitHub. Nové knihovny nepřibyly.
