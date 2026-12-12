# Ochrana digitální identity – analýza a návrh začlenění (před implementací)

Stav: **implementováno ve verzi 0.3.0** – výsledky viz [06_OCHRANA_IDENTITY.md](06_OCHRANA_IDENTITY.md). Uživatel rozhodl přidat oprávnění INTERNET, ale **jen pro kontrolu aktualizací**; modul identity internet nepoužívá. Záloha: větev `zaloha-0.2.1` na GitHubu (commit 132f979) a archiv `android-guardian-0.2.1-zdroj.zip`.

Značky jistoty: [Jisté] = ověřeno nebo pevně dané, [Pravděpodobné] = silný úsudek, [Odhad] = doplněno bez ověření.

---

## 0. Zásadní omezení, které určuje celý návrh

**Automaticky a zdarma „prohledat internet“ podle telefonu, e-mailu nebo jména aplikace nedokáže.**

1. **Neexistuje bezplatné a legální vyhledávací API pro celý web.**
   - Bing Web Search API Microsoft v roce 2025 ukončil [Pravděpodobné].
   - Google Programmable Search JSON API (100 dotazů denně zdarma, vlastní API klíč) Google omezuje. Hledání v celém webu má skončit k 1. 1. 2027 [Pravděpodobné].
   - DuckDuckGo ani Seznam veřejné API pro webové výsledky nemají [Pravděpodobné].
   - Strojové stahování výsledků vyhledávačů porušuje jejich podmínky a narazí na CAPTCHA. Zadání obcházení zakazuje [Jisté].
2. **Kontrola e-mailu v únicích dat (Have I Been Pwned) je přes API placená** [Jisté]. Zdarma je jen ruční kontrola na webu. Bezplatný seznam všech úniků neříká, zda je v nich tvůj e-mail.
3. **Weby pro vyhledávání osob (ClarityCheck a podobné) výsledky ukazují jen v prohlížeči**, většinou za poplatek nebo po CAPTCHA. Jejich automatické dotazování by porušilo podmínky [Pravděpodobné].
4. **Guardian nemá oprávnění INTERNET.** To je jeho hlavní bezpečnostní záruka: technicky nemůže nic odeslat [Jisté]. Přidat INTERNET kvůli tomuto modulu by podle bodů 1–3 nepřineslo žádnou automatizaci navíc. Zároveň by se tím ztratila záruka, kterou si dnes může ověřit kdokoli.

**Navrhované řešení: „asistované hledání“.**
- Guardian sestaví přesné dotazy (různé zápisy čísla, uvozovky, operátory) a otevře je **v prohlížeči uživatele**.
- Uživatel výsledky vidí sám. Zajímavý odkaz pošle do Guardianu přes **Sdílet → Guardian**.
- Guardian nález zařadí, vysvětlí, uloží lokálně a pomůže s žádostí o odstranění.
- Otevření prohlížeče oprávnění INTERNET nevyžaduje [Jisté].
- Data dostane jen vyhledávač, který uživatel vědomě otevřel. Před prvním použitím to Guardian vysvětlí.

---

## 1. Současný stav projektu (zjištěno z kódu)

| Oblast | Stav |
|---|---|
| Jazyk / UI | Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material3, vlastní tmavý motiv `G` |
| Navigace | vlastní: 6 záložek (`Tab`: Domů, Kontroly, Přístupy, Aplikace, Historie, Nastavení) + zásobník tras (`Route`) |
| Stav | jeden `GuardianViewModel` + `UiState` (StateFlow) |
| Data | `SQLiteOpenHelper` (`GuardianDb`: events, scans, app_snapshot, known_findings, manual_checks), `SharedPreferences` (`Prefs`, firewall) |
| Na pozadí | WorkManager (`ScanWorker`), `WatchService`, `GuardianVpnService`, `SecurityAlertListener`, `BootReceiver` |
| Logika | čisté objekty bez Androidu (`RiskEngine`, `ScoreCalc`, `AlertMatcher`, `FirewallPolicy`, `Cleanup`) → testovatelné na JVM |
| Testy | 41 (JUnit + Robolectric, Android 8/10/13), lint 0 chyb |
| Rozsah | ~5 150 řádků Kotlinu |
| Oprávnění | bez INTERNET; QUERY_ALL_PACKAGES, POST_NOTIFICATIONS, FGS, BOOT |

---

## 2. Rozdělení funkcí podle proveditelnosti

### A) Automaticky, zdarma, lokálně
- Uložení vlastních údajů (jméno, telefon, e-maily, volitelně přezdívky a adresa) jen v telefonu, se smazáním jedním tlačítkem.
- Generování variant zápisu: `+420 777 123 456`, `777 123 456`, `777123456`, `00420777123456`, jméno s diakritikou i bez.
- Sestavení vyhledávacích dotazů pro Google, Seznam, Bing a DuckDuckGo, včetně omezení na konkrétní weby (`site:`).
- Evidence nálezů: kategorie, co bylo nalezeno, proč je to důležité, relevantní/nerelevantní, datum.
- Katalog služeb pro vyhledávání osob a postupy odstranění.
- Šablony žádostí (GDPR výmaz, oprava, námitka, žádost o vyřazení z vyhledávače): úprava, kopírování, evidence, připomenutí po 30 dnech.
- Historie kontrol a přehled změn (nové a vyřešené nálezy).
- Hodnocení identity oddělené od skóre telefonu.
- Připomínky opakované kontroly (WorkManager už v aplikaci je).

### B) S omezeními
| Funkce | Omezení |
|---|---|
| „Vyhledávání telefonu/e-mailu/jména na internetu“ | Hledá uživatel v prohlížeči. Guardian připraví dotazy a nálezy zpracuje. Výsledky stránek sám nečte. |
| Kontrola úniků e-mailu | Odkaz na ruční kontrolu (Have I Been Pwned, Mozilla Monitor) a zapsání výsledku. API je placené. |
| Kontrola služeb typu ClarityCheck | Guardian otevře vyhledání na webu služby nebo dotaz `site:`. Zda tam údaje skutečně jsou, potvrzuje uživatel. |
| Upozornění na nový výskyt | Jen z nálezů, které uživatel zapsal, nebo jako připomínka „čas na kontrolu“. Bezplatně automaticky hlídá jen nástroj Google „Výsledky o vás“ (upozornění posílá Google, ne Guardian) [Pravděpodobné]. Guardian ho pomůže nastavit. |
| Plánované kontroly | Plánovaná je jen připomínka. Samotné hledání je vždy ruční. |
| Odeslání žádosti | Guardian ji připraví a předá e-mailové aplikaci nebo otevře formulář. Odeslání vždy potvrzuje uživatel. |

### C) Vyžaduje ruční kontrolu
- Posouzení, zda nález patří opravdu uživateli. Stejné jméno nebo převedené číslo může patřit někomu jinému.
- Vyplnění webových formulářů provozovatelů (často s CAPTCHA nebo ověřením e-mailu).
- Ověření, že údaje byly skutečně odstraněny.

### D) Nerealizovatelné zdarma a legálně
- Nepřetržité automatické prohledávání internetu.
- Automatické dotazy do placených nebo chráněných databází osob.
- Automatická kontrola e-mailu v únicích přes API (je placené). Alternativa: ruční kontrola.
- Zaručený výsledek žádosti o výmaz. Provozovatel může odmítnout nebo sídlit mimo EU.

---

## 3. Externí zdroje a předávaná data

Guardian sám nic neodesílá. Data dostane jen služba, kterou uživatel vědomě otevře v prohlížeči.

| Zdroj | Co se mu předá | Kdy | Cena |
|---|---|---|---|
| Google / Seznam / Bing / DuckDuckGo | hledaný údaj (číslo, e-mail, jméno) jako dotaz | po klepnutí na „Hledat“ | zdarma |
| Have I Been Pwned (web) | e-mail, zadává ho uživatel na webu | ruční | zdarma |
| Mozilla Monitor | e-mail, vyžaduje účet Mozilla | ruční | základ zdarma [Pravděpodobné] |
| Google „Výsledky o vás“ | údaje zadané v Google účtu | ruční nastavení | zdarma [Pravděpodobné] |
| Formuláře provozovatelů | údaje nutné k žádosti o výmaz | ruční | zdarma |
| Úřad pro ochranu osobních údajů (ÚOOÚ) | stížnost, jen pokud ji uživatel podá | ruční | zdarma |

**Placené služby, API, servery ani hosting: žádné.**

---

## 4. Katalog služeb pro vyhledávání osob

Pro každou službu se eviduje: název, oficiální web, zpracovávané údaje, zda nabízí odstranění, odkaz na zásady soukromí, odkaz na žádost o odstranění, datum posledního ověření.

**Omezení:** Z vývojového prostředí se na tyto weby nelze připojit (síťová politika). Odkazy proto nemohu ověřit. Každá položka se dodá se stavem **„Neověřeno“** a bez data ověření. Uživatel ji v aplikaci může jedním klepnutím označit jako ověřenou k dnešnímu dni.

První verze katalogu [Odhad – nutno ověřit]:
- **ClarityCheck** (zpětné vyhledání podle čísla a e-mailu)
- mezinárodní služby pro zpětné vyhledání telefonu a vyhledávání osob
- české katalogy (Zlaté stránky, Firmy.cz) a weby typu „kdo mi volal“
- sociální sítě (Facebook, Instagram, LinkedIn, TikTok): nastavení dohledatelnosti podle čísla nebo e-mailu
- vyhledávače: Google (formulář pro odstranění osobních údajů, „Výsledky o vás“), Seznam, Bing (formulář pro odstranění výsledků)

Guardian nikdy netvrdí, že služba údaje uživatele obsahuje. Ukazuje jen „zkontroluj zde“ a stav, který zadá uživatel.

---

## 5. Odstranění údajů

Dva oddělené postupy, v aplikaci viditelně rozlišené:
1. **Odstranění u zdroje** (provozovatel webu): GDPR čl. 17 (výmaz), čl. 16 (oprava), čl. 21 (námitka). Lhůta pro odpověď je zpravidla 1 měsíc (čl. 12 odst. 3) [Jisté].
2. **Odstranění z výsledků vyhledávače**: stránka dál existuje, jen se nezobrazí ve výsledcích.

Šablony v češtině a angličtině se doplní z nálezu. Uživatel je může upravit, zkopírovat nebo předat e-mailové aplikaci. Guardian eviduje stav (připraveno → odesláno uživatelem → odpověď → vyřízeno/odmítnuto) a připomene kontrolu po 30 dnech. Při odmítnutí nabídne stížnost u ÚOOÚ. Nikde neslibuje zaručený výsledek.

---

## 6. Začlenění do aplikace

**Navigace**
- Návrh: nová záložka **„Identita“** mezi „Přístupy“ a „Aplikace“. Aby dolní lišta měla dál 6 položek, přesune se „Nastavení“ do ikony ⚙ v záhlaví Domů. Tato změna navigace čeká na schválení.
- Alternativa: nechat 6 záložek beze změny a Identitu otevírat jen z Domů.

**Domů** se rozdělí na dvě oblasti, každá s vlastním hodnocením:
- **A. Ochrana telefonu:** dnešní skóre a pokrytí beze změny výpočtu, karta Aktivní ochrana, přehled kategorií.
- **B. Ochrana digitální identity:** stav (zelená/oranžová/červená) s průhlednými čísly:
  - kolik vyhledání je provedeno z doporučených a kdy naposledy;
  - kolik je otevřených relevantních nálezů;
  - kolik žádostí čeká na odpověď nebo je po lhůtě.

  Hodnocení se nikdy nesčítá se skóre telefonu.

**Nové obrazovky** (styl `GCard`, `SectionTitle`, barvy `G`):
- Moje údaje
- Zkontrolovat moje telefonní číslo / Zkontrolovat můj e-mail / Najít moje veřejné údaje
- Kde se objevují moje informace (nálezy podle kategorií)
- Služby pro vyhledávání osob (katalog)
- Jak odstranit moje údaje (žádosti)
- Historie kontrol

**Příjem odkazů:** MainActivity dostane intent-filter `ACTION_SEND text/plain`. Odkaz sdílený z prohlížeče otevře formulář nového nálezu. Nové oprávnění to nevyžaduje [Jisté].

**Data:** `GuardianDb` verze +1, pouze **přidané** tabulky (`id_profile`, `id_searches`, `id_findings`, `id_requests`). Stávající tabulky a data zůstanou beze změny. Mazání: samostatné tlačítko „Smazat údaje identity“ a také součást „Smazat všechna data“. Export identity jen na výslovnou volbu.

---

## 7. Jak zůstanou zachovány současné funkce
- Žádný zásah do `scan/`, `firewall/`, `watch/`, `work/` kromě přidání připomínky identity do `ScanWorker`.
- Nový kód je v balíčku `identity/` (čistá logika + data) a `ui/screens/IdentityScreens.kt`.
- Migrace databáze jen přidává tabulky. Test ověří upgrade z verze 0.2.1 s existujícími daty.
- Všech 41 současných testů musí dál procházet. Přidají se testy nové logiky a UI test.
- Oprávnění INTERNET zůstane odstraněné. Ověří se `aapt dump permissions`.
- Stejný podpisový klíč, aktualizace přes verzi 0.2.1 bez ztráty dat.

---

## 8. Plán etap
1. Datová vrstva, profil, varianty zápisu, generátor dotazů, katalog + unit testy.
2. Obrazovky kontroly telefonu, e-mailu a jména, souhlas před otevřením vyhledávače, příjem sdílených odkazů, evidence nálezů.
3. Katalog služeb, šablony žádostí, editor, kopírování a předání do e-mailu, evidence a připomínky.
4. Domů A/B, hodnocení identity, historie a přehled změn, upozornění, mazání.
5. Testy, lint, APK, dokumentace (příručka, zdroje, omezení, výsledky testů).
