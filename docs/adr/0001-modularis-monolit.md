# ADR-0001: Moduláris monolit, későbbi microservice-ekre bontással

**Dátum:** 2026-12-09

## Állapot

Elfogadva

## Kontextus

A szokáskövető alkalmazás funkcionálisan jól elkülöníthető területekre bomlik: felhasználó (`user`), szokások (`habit`), teljesítések (`tracking`), statisztikák (`stats`) és értesítések (`notification`). A hosszú távú cél egy több szolgáltatásból álló, egymástól függetlenül telepíthető rendszer.

A projekt induló helyzete:

- Egy fejlesztő dolgozik rajta, a követelmények és a modulhatárok még formálódnak.
- Microservice architektúrával a kezdetektől jelentős többletmunka járna: szolgáltatásonkénti build és telepítés, hálózati hívások hibakezelése, elosztott tranzakciók helyett eseményalapú konzisztencia, üzenetközvetítő, elosztott tracing, szolgáltatásonkénti hitelesítés.
- Rosszul meghúzott szolgáltatáshatárt microservice-ek között drága javítani (API-k és adatbázisok szétválasztása), egy kódbázison belül viszont egy refaktorálás.
- Egy hagyományos, rétegekre szervezett monolit viszont idővel összenő: a modulok egymás tábláit és belső osztályait használják, és a későbbi szétbontás gyakorlatilag újraírást jelent.

## Döntés

Az alkalmazást **egyetlen Spring Boot alkalmazásként, moduláris monolitként** fejlesztjük, és egy későbbi fázisban (a fejlesztési útmutató 7. fázisa) emeljük ki a modulokat önálló microservice-ekbe, elsőként a `notification`, majd a `stats` modult.

A modulhatárokat a kezdetektől úgy tartjuk be, mintha külön szolgáltatások lennének:

- Modulonként egy gyökércsomag (`user`, `habit`, `tracking`, `stats`, `notification`) publikus API-val (interfész + DTO recordok) és egy `internal` alcsomaggal a nem publikus osztályoknak.
- Egy modul csak a saját tábláit éri el, más modul adatára csak ID-val hivatkozik. Modulhatáron át nincs JPA kapcsolat és adatbázis-szintű idegen kulcs.
- A modulok szinkron módon csak a publikus API-n keresztül hívják egymást, a függőségek iránya egyirányú. Ahol nem kell azonnali válasz, aszinkron alkalmazáseseményt használnak.
- A határokat a **Spring Modulith** ellenőrzi (`ApplicationModules.verify()` teszt), az események megbízható kézbesítését az event publication registry (outbox minta) biztosítja.

## Következmények

Előnyök:

- Egy build, egy telepítés, egy adatbázis: gyors fejlesztés, egyszerű lokális futtatás és hibakeresés.
- Modulon belül ACID tranzakciók, a modulok között a későbbi működést előrevetítő eseményalapú kommunikáció.
- A modulhatárok olcsón javíthatók, amíg a domain pontosabb képet nem kap.
- A szétbontás előkészített: az események `@Externalized` annotációval brokerre küldhetők, a publikus API-k REST klienssel helyettesíthetők, a modulonként külön Liquibase changelog külön adatbázis-sémává alakítható.

Hátrányok és kockázatok:

- Az alkalmazás egyben skálázódik és egyben telepíthető, a modulok külön nem.
- A modulszabályok fegyelmet igényelnek. Ezt a Modulith verifikációs teszt és a `CLAUDE.md` szabályai kényszerítik ki, a teszt elbukása a buildet is elbuktatja.
- A szinkron API-hívások a monolitban metódushívások. Szétbontáskor hálózati hívásokká válnak, ezért timeout, retry és circuit breaker kell majd (Resilience4j), és a válaszidők nőnek.
- Az adatbirtoklási szabály miatt egyes lekérdezések (pl. riportok) nem tudnak modulokon átívelő SQL JOIN-t használni, az adatokat az API-kon keresztül kell összeállítani vagy saját olvasási modellben (pl. `habit_streak`) tárolni.
