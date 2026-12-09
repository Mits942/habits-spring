# Szokáskövető alkalmazás – Követelmények

Ez a dokumentum a szokáskövető (habits) alkalmazás felhasználói történeteit tartalmazza elfogadási feltételekkel. A történetek két csoportba tartoznak: **MVP** (az első működő verzió) és **Később** (a későbbi fejlesztések).

## Fogalmak

| Fogalom | Jelentés |
| --- | --- |
| Szokás (Habit) | Egy követett tevékenység, pl. „Futás”, „Olvasás”, „Max. 2 kávé”. |
| Teljesítés (HabitEntry) | Egy szokáshoz egy adott napra rögzített érték (pl. 30 perc, 5 km, igen). Egy szokáshoz egy napon több teljesítés is lehet; a napi teljesítés ezek összege. |
| goalType | A cél típusa. Meghatározza, hogyan dől el, hogy egy nap vagy hét teljesítettnek számít-e. |
| Időszak | Egy nap (napi szokásnál) vagy egy naptári hét (heti N alkalmas szokásnál). |
| Sorozat (streak) | Egymást követő teljesített időszakok száma. |

### goalType értékek és számítási szabályuk

Minden goalType saját számítási metódussal rendelkezik, amely egy időszak teljesítéseiből eldönti, hogy az időszak teljesített-e.

| goalType | Szabály | Példa |
| --- | --- | --- |
| `IGEN_NEM` | Teljesített, ha az időszakban van „igen” (érték > 0) bejegyzés. Több bejegyzés is csak egyszeri „igen”-nek számít. A célérték automatikusan 1. | Meditáltam ma? |
| `MINIMUM` | Teljesített, ha az időszak értékeinek összege ≥ célérték. | Legalább 30 perc olvasás |
| `MAXIMUM` | Teljesített, ha az időszak értékeinek összege ≤ célérték. Bejegyzés nélküli nap 0-nak számít, tehát teljesített. | Legfeljebb 2 kávé |

A lista bővíthető: új goalType felvételekor új számítási metódust kell hozzá írni, a meglévő kód módosítása nélkül.

---

## MVP

### 1. Felület

**1.1 Menüsáv és adatpanel**
Felhasználóként szeretnék egy bal oldali menüsávot és mellette egy jobb oldali adatpanelt, hogy mindig lássam, hol vagyok, és gyorsan válthassak a funkciók között.

Elfogadási feltételek:
- A bal oldali menü pontjai: **Ma**, **Szokások**, **Napló**, **Riportok**, **Profil**.
- Menüpontra kattintva a jobb oldali panel a kiválasztott menü tartalmát mutatja.
- Az aktív menüpont kiemelve jelenik meg.
- A menü minden bejelentkezett oldalon látható.

**1.2 Mobil nézet**
Felhasználóként szeretném, hogy mobilon a menü hamburger menüvé csukódjon, hogy kis képernyőn is kényelmesen használhassam az alkalmazást.

Elfogadási feltételek:
- Keskeny képernyőn (pl. < 768 px) a menü rejtett, helyette hamburger ikon látszik.
- Az ikonra kattintva a menü kinyílik, menüpont választása után bezárul.
- Az adatpanel a teljes szélességet kitölti.

**1.3 Kezdőlap**
Felhasználóként szeretném, hogy belépés után a **Ma** oldal fogadjon, hogy azonnal bejelölhessem a mai teljesítéseimet.

Elfogadási feltételek:
- Sikeres belépés után a felhasználó a Ma oldalra kerül.
- A gyökér URL (`/`) bejelentkezett felhasználónál a Ma oldalra visz.

### 2. Hitelesítés

**2.1 Belépés**
Felhasználóként szeretnék e-mail címmel és jelszóval belépni, hogy csak én férjek hozzá a saját adataimhoz.

Elfogadási feltételek:
- A belépés session alapú Spring Security-vel történik.
- A jelszó BCrypt hash-sel van tárolva, nyílt szövegként sehol nem jelenik meg.
- Hibás e-mail vagy jelszó esetén általános hibaüzenet jelenik meg (nem derül ki, melyik volt hibás).
- Bejelentkezés nélkül egyetlen védett oldal vagy API végpont sem érhető el; ilyenkor a belépő oldalra irányít az alkalmazás.

**2.2 Kilépés**
Felhasználóként szeretnék kilépni, hogy megosztott gépen se férjen hozzá más az adataimhoz.

Elfogadási feltételek:
- Kilépés után a session érvénytelen, és a belépő oldal jelenik meg.
- A vissza gombbal nem érhető el védett tartalom.

**2.3 Tesztfelhasználó**
Fejlesztőként / kipróbálóként szeretnék egy előre feltöltött tesztfelhasználóval belépni, hogy regisztráció nélkül is kipróbálhassam az MVP-t.

Elfogadási feltételek:
- Az adatbázisban Liquibase changeset hoz létre egy tesztfelhasználót (e-mail + BCrypt jelszó).
- A tesztfelhasználó adatai a README-ben szerepelnek.

**2.4 Adatok elkülönítése**
Felhasználóként szeretném, hogy minden adatom csak hozzám tartozzon, hogy más ne lássa és ne módosíthassa a szokásaimat.

Elfogadási feltételek:
- Minden Habit és HabitEntry a bejelentkezett felhasználóhoz kötődik.
- Listák, riportok és sorozatok csak a bejelentkezett felhasználó adataiból készülnek.
- Más felhasználó szokásának vagy teljesítésének ID-jával indított kérés 404-et ad (nem árulja el, hogy létezik).

### 3. Szokások kezelése (Habit)

**3.1 Szokás létrehozása**
Felhasználóként szeretnék új szokást felvenni, hogy elkezdhessem követni.

Elfogadási feltételek:
- Mezők: **név** (kötelező), leírás, ikon, szín, goalType, mértékegység (pl. perc, km), célérték, gyakoriság, kezdő dátum.
- A létrehozás és a módosítás a jobb oldalon kinyíló űrlapon történik.
- A gyakoriság lehet: **napi**, **heti N alkalom**, **adott napokon** (pl. hétfő, szerda, péntek).
- A goalType egy előre feltöltött listából választható (`IGEN_NEM`, `MINIMUM`, `MAXIMUM`); alapértéke `IGEN_NEM`. A gyakoriság alapértéke napi.
- `MINIMUM` és `MAXIMUM` esetén a mértékegység és a célérték kötelező, a célérték nem negatív; `IGEN_NEM` esetén egyik sem jelenik meg az űrlapon, a célérték automatikusan 1.
- Heti N alkalomnál N 1 és 7 között van; adott napokon gyakoriságnál legalább egy nap kiválasztandó.
- A kezdő dátum alapértéke a mai nap.
- Üres név esetén mentés nem történik, és a mező mellett hibaüzenet jelenik meg.
- Az új szokás aktív állapotban jön létre.

**3.2 Szokások listázása**
Felhasználóként szeretném a Szokások menüben látni a szokásaimat, hogy áttekintsem őket.

Elfogadási feltételek:
- A lista csak olvasható és szűrhető (állapot, név).
- Alapértelmezetten az aktív szokások látszanak; szűrővel az archiváltak is megjeleníthetők.
- Minden sorban látszik az ikon, a szín, a név, a goalType, a gyakoriság, a célérték mértékegységgel és az aktuális sorozat.
- Soronként gyorsgombok: Szerkesztés (megnyitja az űrlapot), Archiválás, archivált sornál Visszaállítás.

**3.3 Szokás szerkesztése**
Felhasználóként szeretném módosítani egy szokás adatait, hogy a céljaim változásához igazíthassam.

Elfogadási feltételek:
- Ugyanazok a validációk érvényesek, mint létrehozáskor.
- A korábbi teljesítések megmaradnak.

**3.4 Szokás archiválása**
Felhasználóként szeretnék egy szokást archiválni törlés helyett, hogy a múltbeli adatai megmaradjanak a riportokban.

Elfogadási feltételek:
- Archivált szokás nem jelenik meg a Ma oldalon, és nem rögzíthető hozzá új teljesítés.
- Archivált szokás a riportokban és a naplóban továbbra is elérhető.
- Archiváláskor a szokás záró dátuma (`endDate`) automatikusan a mai nap lesz; ez a mező a felületen nem jelenik meg.
- Az archivált szokás visszaállítható aktívvá; ekkor a záró dátum törlődik.
- Végleges törlés az MVP-ben nincs.

### 4. Teljesítések rögzítése (HabitEntry)

**4.1 Napi bejelölés a Ma oldalon**
Felhasználóként szeretném a Ma oldalon egy helyen bejelölni a mai teljesítéseimet, hogy gyorsan végezzek vele.

Elfogadási feltételek:
- A Ma oldal azokat az aktív szokásokat mutatja, amelyek ma esedékesek (kezdő dátum ≤ ma, és a gyakoriság szerint ma esedékes; heti N alkalmasnál minden nap látszik, a heti állással, pl. „2/3”).
- `IGEN_NEM` szokásnál egy kattintással (jelölőnégyzet) rögzíthető a teljesítés, újabb kattintással visszavonható.
- `MINIMUM` / `MAXIMUM` szokásnál értéket lehet beírni a mértékegység feltüntetésével.
- Minden szokás mellett látszik, hogy a mai nap teljesített-e a goalType szabálya szerint.
- A ma esedékes szokások üres sorként automatikusan megjelennek, de csak a teljesítés kitöltésekor mentődnek el.
- A felül lévő szokás-ikonsorból egy szokás újabb sorként hozzáadható a mai naphoz (egy szokásból több sor is lehet egy napon).
- Minden művelet azonnal mentődik (jelölőnégyzet kattintásra, szöveg- és számmező a mezőből kilépéskor), külön Mentés gomb nincs.

**4.2 Teljesítés rögzítése a Naplóban**
Felhasználóként szeretnék korábbi napra is teljesítést felvinni vagy javítani, hogy ha elfelejtettem bejelölni, pótolhassam.

Elfogadási feltételek:
- Mezők: szokás, dátum, érték, megjegyzés.
- A Napló dátum szerint csökkenő sorrendben listázza a teljesítéseket, szokásra és időszakra (ma, utolsó 7 nap, utolsó 30 nap, egyedi) szűrhetően.
- Teljesítés szerkeszthető (a dátuma is) és törölhető.
- A törlés logikai (soft delete): törlés után rövid ideig „Visszavonás” lehetőség jelenik meg.
- Szűrővel a törölt sorok is megjeleníthetők, és ezeken Visszaállítás gomb van.
- A törölt teljesítések a sorozatokba és a riportokba nem számítanak bele.

**4.3 Validáció**
Felhasználóként szeretném, hogy az alkalmazás ne engedjen hibás adatot rögzíteni, hogy a riportjaim megbízhatóak legyenek.

Elfogadási feltételek:
- **Jövőbeli dátum** nem rögzíthető (sem a felületen, sem az API-n keresztül). A „ma” a felhasználó időzónája szerint értendő.
- Az **érték nem lehet negatív**.
- A szokás kezdő dátuma előtti napra nem rögzíthető teljesítés.
- Hibás adatnál érthető, magyar nyelvű hibaüzenet jelenik meg a mező mellett; API-nál 400-as válasz mezőszintű hibalistával.
- A validáció a szerveroldalon is lefut (Bean Validation), nem csak a böngészőben.

### 5. Sorozatok (streak)

**5.1 Aktuális és leghosszabb sorozat**
Felhasználóként szeretném látni az aktuális és a leghosszabb sorozatomat, hogy motivált maradjak.

Elfogadási feltételek:
- A sorozat a goalType számítási szabálya alapján teljesített időszakokat számolja.
- Napi és adott napokon gyakoriságnál az esedékes napok számítanak; a nem esedékes napok nem szakítják meg a sorozatot.
- Heti N alkalomnál a sorozat egysége a hét: teljesített a hét, ha legalább N teljesített nap van benne.
- Az aktuális sorozatot nem szakítja meg a még folyamatban lévő mai nap (illetve aktuális hét), ha még nincs rögzítve.
- A leghosszabb sorozat a szokás teljes történetéből számolódik.
- A sorozatok a Ma oldalon és a Szokások listában is megjelennek.
- A számítást egységtesztek fedik le (szakadás, újrakezdés, archiválás, kezdő dátum, heti határ esetei).

### 6. Riportok

**6.1 Teljesítési arány időszakonként**
Felhasználóként szeretném látni egy szokás teljesítési arányát egy választott időszakban, hogy lássam, mennyire vagyok következetes.

Elfogadási feltételek:
- Választható időszak: hét, hónap, egyedi dátumtartomány.
- Arány = teljesített időszakok / esedékes időszakok (százalékban).
- A kezdő dátum előtti napok nem számítanak bele.

**6.2 Napi / heti / havi összesítés**
Felhasználóként szeretnék napi, heti és havi összesítést látni az összes szokásomról, hogy átfogó képet kapjak.

Elfogadási feltételek:
- Napi nézet: az adott napon esedékes szokások és teljesítésük (pl. 4/5).
- Heti és havi nézet: szokásonként a teljesített / esedékes időszakok és az összesített érték mértékegységgel.
- Az időszakok között lapozni lehet (előző / következő).

**6.3 Naptáras (heatmap) nézet**
Felhasználóként szeretnék egy naptáras nézetet, amely napokra bontva mutatja a teljesítéseket és a nem teljesítéseket, hogy ránézésre lássam a mintázatokat.

Elfogadási feltételek:
- A nézet egy szokásra vagy az összes szokásra együtt is megjeleníthető.
- Egy szokásnál a nap színe jelzi: teljesített / nem teljesített / nem esedékes / jövőbeli.
- Összes szokásnál a szín intenzitása a napi teljesítési arányt mutatja.
- Egy napra mutatva (vagy kattintva) látszik a részletezés (szokások és értékek).

### 7. Profil

**7.1 Profil megtekintése**
Felhasználóként szeretném a Profil menüben látni az adataimat, hogy tudjam, melyik fiókkal vagyok belépve.

Elfogadási feltételek:
- Látszik az e-mail cím, a megjelenített név, a fiók állapota (aktív/inaktív), a regisztráció és az utolsó aktivitás időpontja.
- Innen is elérhető a kilépés.

**7.2 Profil szerkesztése**
Felhasználóként szeretném megadni az általános adataimat és az időzónámat, hogy a „ma” és az értesítések ideje hozzám igazodjon.

Elfogadási feltételek:
- Szerkeszthető: megjelenített név, cél, születési dátum (nem jövőbeli), időzóna (alapérték: `Europe/Budapest`). Az időzóna kivételével mind opcionális.
- Az e-mail cím egyedi, érvényes formátumú, és itt nem módosítható.
- Inaktív felhasználó nem tud belépni.

### 8. Technikai követelmények (MVP)

- Egyetlen Spring Boot alkalmazás (moduláris monolit, Spring Modulith a modulhatárokhoz) a fejlesztési útmutató szerinti modulokkal:
  - `user`: felhasználó, belépés, profil (később regisztráció)
  - `habit`: szokások létrehozása, szerkesztése, archiválása, goalType
  - `tracking`: napi teljesítések (HabitEntry)
  - `stats`: sorozatok, teljesítési arányok, riportok, heatmap
  - `notification`: emlékeztetők (az MVP-ben még üres, a Később szekcióhoz)
- Minden modul csak a saját tábláit éri el; más modul adatára ID-val hivatkozik, és a publikus API-ján vagy eseményeken (pl. `HabitCompletedEvent`) keresztül kommunikál.
- Adatbázis: PostgreSQL.
- Séma és kezdőadatok (goalType értékek, tesztfelhasználó): Liquibase, modulonként külön changelog, YAML formátumú changesetek.
- Minden táblában van felhasználói azonosító (vagy a szülő entitáson keresztül kötődik a felhasználóhoz).
- A goalType számítási logikája stratégia mintával készül (goalType-onként külön osztály/metódus).

---

## Később

**L.1 Regisztráció**
Új felhasználóként szeretnék saját fiókot létrehozni e-mail címmel és jelszóval, hogy tesztfelhasználó nélkül is használhassam az alkalmazást.

Elfogadási feltételek:
- Az e-mail cím egyedi; foglalt címnél hibaüzenet jelenik meg.
- A jelszónak minimális erősségi szabálya van (pl. legalább 8 karakter).
- A jelszó BCrypt hash-sel tárolódik.

**L.2 E-mail-megerősítés**
Felhasználóként szeretném megerősíteni az e-mail címemet, hogy biztos legyen, hogy a fiók az enyém.

Elfogadási feltételek:
- Regisztráció után megerősítő link érkezik e-mailben, korlátozott érvényességgel.
- Megerősítés előtt a belépés nem lehetséges (vagy korlátozott).
- A megerősítő e-mail újraküldhető.

**L.3 Elfelejtett jelszó**
Felhasználóként szeretném visszaállítani a jelszavamat, ha elfelejtettem, hogy ne veszítsem el a fiókomat.

Elfogadási feltételek:
- Az e-mail cím megadása után visszaállító link érkezik, korlátozott érvényességgel és egyszer használható.
- A válasz nem árulja el, hogy létezik-e fiók az adott e-mail címmel.

**L.4 JWT alapú hitelesítés**
Fejlesztőként szeretném a session alapú hitelesítést JWT-re cserélni, hogy a szolgáltatások állapotmentesen ellenőrizhessék a felhasználót.

Elfogadási feltételek:
- Belépéskor access token (és refresh token) keletkezik.
- A védett végpontok a tokent ellenőrzik; lejárt vagy hibás tokennél 401 a válasz.

**L.5 Microservice-ekre bontás**
Fejlesztőként szeretném a modulokat (user, habit, tracking, stats, notification) külön szolgáltatásokra bontani, hogy egymástól függetlenül fejleszthetők és skálázhatók legyenek.

Elfogadási feltételek:
- Minden szolgáltatásnak saját adatbázis-sémája és Liquibase changelogja van.
- A szolgáltatások REST-en és/vagy eseményeken keresztül kommunikálnak; más szolgáltatás tábláit közvetlenül nem érik el.
- A felhasználói funkciók a bontás után is ugyanúgy működnek.

**L.6 Emlékeztetők és figyelmeztetések**
Felhasználóként szeretnék e-mailes emlékeztetőket és figyelmeztetéseket kapni, hogy ne szakadjon meg a sorozatom.

Elfogadási feltételek:
- Értesítéstípusok (alapidő a felhasználó időzónája szerint):
  - reggeli emlékeztető a mai esedékes szokásokról (07:00),
  - esti figyelmeztetés a ma még nem teljesített szokásokról (20:00),
  - hét közepi figyelmeztetés (szerda 12:00), ha egy heti N alkalmas szokásnál a még szükséges alkalmak száma több, mint a hétből hátralévő napok fele,
  - heti összesítő (vasárnap 18:00) a napi és heti elmaradásokról, dicsérettel a teljesítésekért.
- A Profil oldalon típusonként beállítható, kér-e értesítést, és mikor (időpont, heti típusnál a nap is).
- Figyelmeztetés csak akkor megy ki, ha van mit jelezni (pl. van nem teljesített esedékes szokás); archivált szokásról nem.
- Egy értesítéstípus egy napon legfeljebb egyszer megy ki.
- Az értesítéseket a `notification` modul küldi: ütemezett feladat gyűjti az adatokat, a levélküldés belső eseményen keresztül, aszinkron történik.
