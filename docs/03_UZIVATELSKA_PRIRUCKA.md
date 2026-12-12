# Android Guardian – uživatelská příručka

## Co aplikace dělá
Prověří tvůj telefon a pomůže najít místa, kde může mít přístup jiná osoba: k poloze, zprávám, účtům nebo k samotnému telefonu. Vše probíhá v telefonu. Aplikace nemá přístup k internetu.

## První spuštění
1. Přečti si, co Guardian umí a co ne, a klepni na **Rozumím, spustit první kontrolu**.
2. Kontrola trvá pár sekund. Žádná oprávnění se při ní nevyžadují.
3. Na Androidu 13+ ti dashboard nabídne povolení upozornění. Je volitelné.

## Záložky
- **Domů:** skóre, pokrytí kontrol, počty nálezů, doporučené kroky a specifika tvého telefonu.
- **Kontroly:** všechny kontroly podle oblastí a jejich stav (provedena, nelze provést, ruční…).
- **Přístupy:** Centrum přístupů třetích osob (poloha, Google účet, komunikační aplikace, vzdálený přístup, telefonní číslo).
- **Aplikace:** aplikace s citlivými oprávněními a jejich hodnocení.
- **Historie:** protokol událostí, export do souboru, sdílení (jen po potvrzení), smazání.
- **Nastavení:** režim dohledu, upozornění, přehled oprávnění Guardianu, smazání všech dat.

## Barvy
🟢 bez zjištěného problému · 🟠 vyžaduje pozornost · 🔴 závažné riziko · ⚪ šedá: neověřeno nebo nelze provést · 🔵 informace.

## Skóre
Začíná na 100 a za nálezy v **provedených** kontrolách se odečítá: vysoká závažnost −15, střední −7, nízká −2, nejvýše −30 za jednu kontrolu. Nedostupné a neprovedené ruční kontroly se nepočítají jako úspěch. Proto se vedle skóre zobrazuje i **pokrytí**. Klepnutím na „Z čeho se skóre skládá“ uvidíš všechny srážky.

**Vysoké skóre neznamená, že telefon je čistý.** Pokročilý spyware může být pro běžnou aplikaci neviditelný.

## Ruční kontroly
U Google Maps, účtu Google, WhatsAppu, Telegramu a u přesměrování hovorů tě Guardian provede krok za krokem. Po kontrole klepni na **Vše v pořádku** nebo **Našel/našla jsem problém**. Výsledek se zapíše do historie.

Kódy pro přesměrování (*#21#, *#61#, *#62#, *#67#) Guardian jen předvyplní v aplikaci Telefon. Vytočení potvrzuješ sám/sama. Odpověď závisí na operátorovi. Přesměrování na hlasovou schránku je běžné.

## Když Guardian něco najde
- „Podezřelá konfigurace“ **není důkaz** špehování. Ověř, zda aplikaci znáš.
- Guardian nemůže sám odebírat oprávnění. Tlačítko „Otevřít nastavení aplikace“ tě vezme na správné místo.
- **Pokud tě někdo ohrožuje:** odstranění sledovací aplikace si může všimnout ten, kdo ji nainstaloval. Nejdřív se poraď s odborníky (Policie ČR 158, linky pomoci obětem násilí).

## Automatický dohled
Výchozí je **Zvýšený dohled** (přibližně každých 6 h). Android interval nezaručuje. U Xiaomi, Huawei, Honor, Oppo, realme, vivo a Samsung povol Guardianu běh na pozadí (odkaz je na dashboardu).

## Aktivní ochrana (Domů → karta „Aktivní ochrana“)
Vše je dobrovolné a lze to kdykoli vypnout.

1. **Hlídání nových přihlášení.** Povol „Guardian – hlídání přihlášení“ v přístupu k oznámením. Na Androidu 13+ může být přepínač šedý. Pak otevři Informace o aplikaci → ⋮ → *Povolit omezená nastavení* a zkus to znovu. Guardian spustí poplach, když Google, WhatsApp, Telegram, Signal nebo Facebook/Instagram ohlásí nové přihlášení, nebo když přijde ověřovací kód, o který jsi nežádal(a). Text oznámení se neukládá.
2. **Okamžitý dohled.** Trvalé oznámení v liště. Nová aplikace nebo zapnutí služby usnadnění, přístupu k oznámením či ladění USB vyvolá kontrolu do několika sekund.
3. **Firewall.** Po zapnutí se Android zeptá na souhlas s VPN. Podezřelé aplikace a nástroje vzdáleného ovládání (TeamViewer, AnyDesk, AirDroid…) ztratí internet. Nemohou tedy nic odeslat ani umožnit ovládání telefonu. U každé aplikace můžeš internet ručně zakázat nebo povolit.
   - *Karanténa nových aplikací:* nová aplikace je bez internetu, dokud ji neschválíš.
   - *Režim uzamčení:* internet mají jen systémové a tebou schválené aplikace.
   - **Odblokování:** Guardian nejdřív nabídne vyčištění aplikace (Úložiště → Vymazat data, Oprávnění → Nepovolit). Během blokace totiž mohla data sbírat a po povolení internetu by je odeslala. Odebrání oprávnění Guardian ověří sám. Vymazání dat ověřit nemůže, to potvrzuješ zaškrtnutím. Nejjistější je aplikaci odinstalovat a znovu stáhnout z obchodu.
   - Firewall nemůže běžet současně s jinou VPN. Doporučujeme zapnout „Trvalá VPN“ pro Guardian.
4. **Úklid přístupů.** Průvodce nejdřív ověří, že telefon nemá nic, co by mohlo odposlechnout nová hesla. Pak tě provede změnou hesla Google, odhlášením cizích zařízení v Googlu, WhatsAppu, Telegramu, Signalu a Facebooku, kontrolou sdílení polohy a přesměrování hovorů. **Tím se odpojí i ten, kdo je přihlášený už dávno.** Za 30 dní Guardian připomene opakování.

**Pozor:** Pokud máš podezření, že telefon je napadený, měň hesla z jiného, důvěryhodného zařízení.

## Ochrana digitální identity (záložka „Identita“)
Podrobný návod: [06_OCHRANA_IDENTITY.md](06_OCHRANA_IDENTITY.md). Stručně:
1. Potvrď, že prověřuješ jen své údaje, a v „Moje údaje“ zadej číslo, e-mail a jméno.
2. „Zkontrolovat moje telefonní číslo“ (nebo e-mail či jméno) → klepni na „Hledat v …“. Otevře se prohlížeč.
3. Když najdeš své údaje, dej v prohlížeči **Sdílet → Android Guardian** a doplň, co jsi viděl(a).
4. U nálezu zvol „Požádat o odstranění“. Guardian připraví text žádosti, ty ji odešleš a označíš jako odeslanou. Za 30 dní připomene kontrolu.

## Nastavení a aktualizace
Nastavení je od verze 0.3.0 v ikoně ⚙ vpravo nahoře na Domů. V části **Aktualizace** zkontroluješ novou verzi a stáhneš ji v prohlížeči.

## Soukromí
Žádné reklamy, žádná analytika. Internet jen pro kontrolu aktualizací (na vyžádání). Hlídání přihlášení čte jen oznámení vyjmenovaných služeb a text neukládá. Data jsou jen v telefonu a nezálohují se do cloudu. **Nastavení → Smazat všechna data** je odstraní.
