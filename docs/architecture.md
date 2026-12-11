# Szokáskövető alkalmazás – Architektúra

Ez a dokumentum a `docs/requirements.md` és a fejlesztési útmutató (`ROADMAP.md`) alapján írja le az alkalmazás felépítését: a modulokat, a felelősségüket, a birtokolt entitásokat, a publikus API-jukat és a modulok közötti kommunikációt.

## 1. Áttekintés

- **Moduláris monolit:** egyetlen Spring Boot 4 alkalmazás, a modulhatárokat a Spring Modulith ellenőrzi. A microservice-ekre bontás a 7. fázisban jön (`notification`, majd `stats`).
- **Modulok:** `user`, `habit`, `tracking`, `stats`, `notification`, plusz egy `shared` csomag a közös elemeknek.
- **Adatbázis:** PostgreSQL, a séma Liquibase-zel, modulonként külön changelog mappában, YAML changesetekkel (ADR-0002).
- **Felület:** Thymeleaf oldalak (bal oldali menü, jobb oldali adatpanel), mellette REST API `/api/...` alatt.
- **Biztonság:** session alapú Spring Security form loginnal, BCrypt jelszóval. JWT csak a microservice-ekre bontáskor.

### Alapszabályok

1. Minden modul csak a saját tábláit éri el. Más modul adatára csak ID-val hivatkozik (`userId`, `habitId`), modulhatáron át nincs `@ManyToOne`.
2. Egy modul a másikat csak a publikus API-ján (a modul gyökércsomagjában lévő interfész + DTO recordok) vagy eseményeken keresztül éri el. Az `internal` csomag kívülről nem látható.
3. Minden adat a bejelentkezett felhasználóhoz kötődik. Idegen ID-val indított kérés 404-et ad.
4. Az üzleti számításokat (teljesítés, sorozat, arány) **egyetlen helyen**, a `stats` modulban implementáljuk. A többi modul ezt az API-t hívja, nem számol maga.
5. A „ma” mindig a **felhasználó időzónája** szerint értendő. Az aktuális időt egy `Clock` bean adja, így a tesztekben rögzíthető.

### Moduldiagram

```mermaid
flowchart LR
    user[user]
    habit[habit]
    tracking[tracking]
    stats[stats]
    notification[notification]

    habit -->|UserApi| user
    tracking -->|HabitApi| habit
    stats -->|HabitApi| habit
    stats -->|TrackingApi| tracking
    notification -->|UserApi| user
    notification -->|StatsApi| stats
    tracking -. HabitEntryChangedEvent .-> stats
    habit -. HabitChangedEvent .-> stats
    stats -. StreakChangedEvent .-> notification
    user -. UserRegisteredEvent .-> notification
```

A nyilak iránya: ki hív kit. Folytonos vonal: szinkron API hívás. Szaggatott vonal: esemény. Körkörös függőség nincs (`user` ← `habit` ← `tracking` ← `stats` ← `notification`). A részleteket a 7. fejezet írja le.

### Csomagszerkezet

```
hu.<cég>.habits
├── shared          // CurrentUser, Clock, hibakezelés (ProblemDetail), közös enumok
├── user            // UserApi, UserDto ...
│   └── internal    // User entitás, repository, service, controllerek, Security konfig
├── habit
│   └── internal
├── tracking
│   └── internal
├── stats
│   └── internal
└── notification
    └── internal
```

---

## 2. user modul

**Felelősség:** felhasználó adatai, belépés, kilépés, profil. Később regisztráció, e-mail-megerősítés, elfelejtett jelszó.

### Entitás: `User` (tábla: `app_user`)

| Mező | Típus | Kötelező | Megjegyzés |
| --- | --- | --- | --- |
| `id` | UUID | igen | Egyedi azonosító, a rendszer generálja |
| `email` | varchar(254) | igen | Ez a felhasználónév. Érvényes e-mail cím, kisbetűsítve tárolva, egyedi index |
| `passwordHash` | varchar | igen | BCrypt hash |
| `status` | enum `ACTIVE` / `INACTIVE` | igen | Inaktív felhasználó nem léphet be |
| `registeredAt` | timestamptz | igen | Regisztráció időpontja |
| `lastActiveAt` | timestamptz | nem | Utolsó aktivitás. Sikeres belépéskor frissül, és legfeljebb óránként egyszer kéréskor |
| `timeZone` | varchar (`ZoneId`) | igen | Alapérték: `Europe/Budapest`. Ebből számoljuk a „ma”-t és az értesítések idejét |
| `displayName` | varchar(100) | nem | Megjelenített név |
| `goal` | varchar(500) | nem | Személyes cél, szabad szöveg |
| `birthDate` | date | nem | Nem lehet jövőbeli |

A notification beállításai (időpontok, be/ki) külön táblában vannak a `notification` modulban, nem itt.

### Képernyő

- **Belépés:** üres oldal, „E-mail” és „Jelszó” mező, „Belépés” gomb. Hibás adatnál általános hibaüzenet.
- **Profil:** az e-mail (csak olvasható), a státusz, a regisztráció és az utolsó aktivitás ideje, valamint a szerkeszthető mezők (név, cél, születési dátum, időzóna). Ugyanitt egy „Értesítések” blokk, amelyet a `notification` modul API-ja szolgál ki (lásd 6. fejezet). Innen is elérhető a kilépés.

### Hitelesítés

- Spring Security form login (`/login`), sikeres belépés után átirányítás a **Ma** oldalra.
- A `user` modul biztosítja a `UserDetailsService`-t. Az `INACTIVE` státusz `disabled` felhasználóként jelenik meg, így a belépés elutasításra kerül.
- A jelszó ellenőrzését a Spring Security végzi, erre **nincs külön publikus API**.
- A tesztfelhasználót Liquibase changeset hozza létre.

### Publikus API

Java (más moduloknak):

```java
public interface UserApi {
    UserDto getCurrentUser();                 // a bejelentkezett felhasználó
    UserDto getUser(UUID userId);
    ZoneId getTimeZone(UUID userId);
    List<UserDto> findActiveUsers();          // a notification ütemezőnek
}
```

REST:

| Metódus | Útvonal | Leírás |
| --- | --- | --- |
| GET | `/api/users/me` | A saját profil lekérése |
| PUT | `/api/users/me` | A saját profil módosítása (név, cél, születési dátum, időzóna) |
| POST | `/login`, `/logout` | Spring Security kezeli |

Felhasználó keresésére most nincs végpont, mert az alkalmazásnak egy felhasználója van. Admin funkcióval később bővíthető.

---

## 3. habit modul

**Felelősség:** szokások létrehozása, módosítása, archiválása és visszaállítása, valamint annak eldöntése, hogy egy szokás egy adott napon esedékes-e.

### Entitás: `Habit` (tábla: `habit`)

| Mező | Típus | Kötelező | Megjegyzés |
| --- | --- | --- | --- |
| `id` | UUID | igen | |
| `userId` | UUID | igen | A tulajdonos, csak ID |
| `name` | varchar(100) | igen | Nem lehet üres |
| `description` | varchar(1000) | nem | |
| `icon` | varchar(50) | nem | Ikon azonosító (pl. ikonkészlet neve) |
| `color` | char(7) | nem | Hex szín, pl. `#4CAF50` |
| `goalType` | enum | igen | `IGEN_NEM` (alapérték), `MINIMUM`, `MAXIMUM` |
| `unit` | varchar(20) | feltételes | Kötelező, ha a goalType `MINIMUM` vagy `MAXIMUM` (pl. perc, km, db) |
| `targetValue` | numeric(10,2) | feltételes | Kötelező és nem negatív `MINIMUM` / `MAXIMUM` esetén. `IGEN_NEM` esetén automatikusan 1, az űrlapon nem jelenik meg |
| `frequency` | enum | igen | `NAPI` (alapérték), `HETI_N`, `ADOTT_NAPOKON` |
| `targetPerPeriod` | smallint | feltételes | `HETI_N` esetén az N (1–7) |
| `daysOfWeek` | smallint (bitmaszk) vagy külön tábla | feltételes | `ADOTT_NAPOKON` esetén legalább egy nap |
| `startDate` | date | igen | Alapérték: ma |
| `endDate` | date | nem | Archiváláskor automatikusan kitöltődik a mai nappal (a felhasználó időzónája szerint), visszaállításkor törlődik. A felületen nem jelenik meg, nem szerkeszthető. Nem lehet korábbi a `startDate`-nél |
| `active` | boolean | igen | `false` = archivált. Új szokás aktív |
| `createdAt`, `updatedAt` | timestamptz | igen | |

A leírásban szereplő `type` (igen/nem vagy mennyiség) és `minMaxValue` mezőt a `goalType` váltja ki: `IGEN_NEM` = igen/nem típus, `MINIMUM` és `MAXIMUM` = mennyiség, alsó vagy felső korláttal. Így egy mezőből egyértelmű a számítási szabály is.

A sorozat (streak) **nem a szokás mezője**. Számított érték, a `stats` modul adja.

### Validáció

- Bean Validation a DTO-kon, plusz egy osztályszintű validátor a feltételes szabályokra (unit, targetValue, targetPerPeriod, daysOfWeek).
- Ha az archiválás napja korábbi lenne a `startDate`-nél (jövőbeli kezdetű szokás), az `endDate` a `startDate` értékét kapja.
- Az MVC oldalon a hibák a mező mellett, magyarul jelennek meg. A REST API 400-at ad mezőszintű hibalistával (ProblemDetail).

### Képernyő

- **Lista** (Szokások menü): csak olvasható, szűrhető (aktív / archivált / mind, név szerinti keresés, goalType). Soronként: ikon, szín, név, goalType, gyakoriság, célérték mértékegységgel, aktuális sorozat (a `stats`-tól). Gyorsgombok: **Szerkesztés**, **Archiválás** (archivált sornál **Visszaállítás**).
- **Űrlap:** jobb oldalon kinyíló panel, létrehozáshoz és módosításhoz egyaránt. A típusfüggő mezők (mértékegység, célérték, N, napok) a goalType és a gyakoriság választása szerint jelennek meg. `IGEN_NEM` esetén sem mértékegység, sem célérték nem látszik. Az `endDate` mező nincs az űrlapon.

### Publikus API

Java:

```java
public interface HabitApi {
    HabitDto getHabit(UUID habitId);                       // csak a saját szokás, különben NotFound
    List<HabitDto> findHabits(HabitFilter filter);
    List<HabitDto> findDueHabits(UUID userId, LocalDate date); // aznap esedékes aktív szokások
    boolean isDue(HabitDto habit, LocalDate date);
}
```

REST:

| Metódus | Útvonal | Leírás |
| --- | --- | --- |
| GET | `/api/habits?status=ACTIVE\|ARCHIVED\|ALL&q=` | Szűrt lista |
| GET | `/api/habits/{id}` | Egy szokás |
| POST | `/api/habits` | Létrehozás |
| PUT | `/api/habits/{id}` | Módosítás |
| POST | `/api/habits/{id}/archive` | Archiválás (`active = false`, `endDate` = ma) |
| POST | `/api/habits/{id}/restore` | Visszaállítás aktívvá (`endDate` törlődik) |

Végleges törlés az MVP-ben nincs.

Minden létrehozás, módosítás, archiválás és visszaállítás után a modul `HabitChangedEvent`-et publikál (lásd 7. fejezet).

---

## 4. tracking modul

**Felelősség:** a teljesítések (HabitEntry) rögzítése, módosítása, törlése (soft delete) és visszaállítása.

### Entitás: `HabitEntry` (tábla: `habit_entry`)

| Mező | Típus | Kötelező | Megjegyzés |
| --- | --- | --- | --- |
| `id` | UUID | igen | |
| `userId` | UUID | igen | Denormalizálva a gyors szűréshez és az adatelkülönítéshez |
| `habitId` | UUID | igen | Csak ID |
| `date` | date | igen | Nem lehet jövőbeli (a felhasználó időzónája szerint), és nem lehet a szokás `startDate`-je előtt |
| `value` | numeric(10,2) | igen | Nem negatív. `IGEN_NEM` esetén 1 = igen |
| `note` | varchar(500) | nem | |
| `createdAt`, `updatedAt` | timestamptz | igen | |
| `deletedAt` | timestamptz | nem | Soft delete. Ha ki van töltve, a sor törölt |

Index: `(user_id, habit_id, date)` és `(user_id, date)`.

Egy szokáshoz egy napon **több bejegyzés** is lehet. A napi teljesítés ezek összege (a törölt sorok nélkül). `IGEN_NEM` szokásnál több bejegyzés is csak egyszeri „igen”-nek számít (összeg > 0).

### Képernyő (Ma / Napló)

- **Felül:** a szokások ikonsora (ikon és név), vagy keskeny képernyőn címkelista. Egy ikonra kattintva új sor kerül a mai naphoz az adott szokással.
- **Alatta táblázat**, a menüből választott időszakkal: **Ma** (mai nap), **Hét** (utolsó 7 nap), **Hónap** (utolsó 30 nap). Dátum szerint csökkenő sorrend, legfelül a mai nap.
- A mai nap **esedékes szokásai automatikusan megjelennek** üres sorként. Ezek csak a felületen léteznek (a `HabitApi.findDueHabits` alapján), az adatbázisba **csak akkor kerülnek, amikor kitöltik a teljesítést**. A hiányzó teljesítést a lekérdezés számolja, nem tárolunk üres sorokat.
- Soronként: szokás, dátum (módosítható, ha korábbi napra rögzítünk), érték (`IGEN_NEM`-nél jelölőnégyzet), megjegyzés, napi állapot (teljesített-e, a `stats`-tól), törlés gomb.
- **Azonnali mentés:** jelölőnégyzet kattintásra, szöveg- és számmező kilépéskor (blur) ment. Hibánál a mező mellett jelenik meg az üzenet.
- **Törlés:** soft delete, utána rövid ideig „Visszavonás” lehetőség.
- **Szűrő:** „Törölt sorok mutatása”. A törölt sorok halványan jelennek meg, **Visszaállítás** gombbal.

### Publikus API

Java (a `stats` modulnak):

```java
public interface TrackingApi {
    List<HabitEntryDto> findEntries(UUID userId, Collection<UUID> habitIds,
                                    LocalDate from, LocalDate to); // törölt sorok nélkül
}
```

REST:

| Metódus | Útvonal | Leírás |
| --- | --- | --- |
| GET | `/api/entries?range=TODAY\|WEEK\|MONTH&habitId=&includeDeleted=` | A teljesítések listája az időszakra, a mai esedékes, még üres sorokkal együtt |
| GET | `/api/entries?from=&to=` | Egyedi időszak (Napló) |
| POST | `/api/entries` | Új teljesítés mentése |
| PUT | `/api/entries/{id}` | Módosítás (érték, dátum, megjegyzés) |
| DELETE | `/api/entries/{id}` | Soft delete |
| POST | `/api/entries/{id}/restore` | Visszaállítás |

Archivált szokáshoz új teljesítés nem rögzíthető (ellenőrzés a `HabitApi`-n keresztül).

### Események

Minden mentés, módosítás, törlés és visszaállítás után a modul `HabitEntryChangedEvent`-et publikál (lásd 7. fejezet).

---

## 5. stats modul

**Felelősség:** minden olyan számítás, amit több modul is használ: időszak teljesítettsége, sorozatok, arányok, összesítések, heatmap. Az alapadatokat a `HabitApi`-tól és a `TrackingApi`-tól kéri; saját táblája csak a sorozatok gyorsítótára (`habit_streak`).

### Belső felépítés

- **`GoalTypeStrategy`** (stratégia minta): goalType-onként egy osztály (`IgenNemStrategy`, `MinimumStrategy`, `MaximumStrategy`), amely egy időszak napi összegeiből eldönti, hogy teljesített-e. Új goalType = új osztály, a meglévő kód módosítása nélkül.
- **`PeriodResolver`:** a gyakoriság alapján meghatározza az időszakokat (nap vagy naptári hét) és az esedékességet. `HETI_N` esetén a hét teljesített, ha legalább N teljesített nap van benne.
- **`CompletionService`:** egy szokás és egy dátumtartomány teljesítettsége időszakonként (teljesített / nem teljesített / nem esedékes / jövőbeli / folyamatban). **Minden riport és a sorozat is ezt használja.**
- **`StreakCalculator`:** aktuális és leghosszabb sorozat. A folyamatban lévő mai nap (vagy aktuális hét) nem szakítja meg a sorozatot.

A sorozatokat a `stats` egy saját `habit_streak` táblában (`habitId`, `userId`, `currentStreak`, `longestStreak`, `longestFrom`, `longestTo`, `calculatedAt`) tartja. A `HabitEntryChangedEvent` és a `HabitChangedEvent` hatására a `StreakCalculator` újraszámolja az érintett szokás sorát. A listák és az értesítések ebből olvasnak, a riportok (arány, összesítés, heatmap) mindig frissen számolnak.

### Riportok

| Riport | Bemenet (szűrő) | Válasz (táblázat) |
| --- | --- | --- |
| Sorozatok | `habitId` (opcionális) | Szokásonként: aktuális sorozat, leghosszabb sorozat, a leghosszabb kezdete és vége. Kérésre a korábbi sorozatok listája (kezdet, vég, hossz), hossz szerint csökkenően |
| Teljesítési arány | `habitId`, `period` (WEEK / MONTH / CUSTOM), `from`, `to` | Időszakonként: esedékes, teljesített, arány (%) |
| Napi / heti / havi összesítés | `granularity` (DAY / WEEK / MONTH), `date` (lapozáshoz) | Szokásonként: teljesített / esedékes időszakok, összesített érték mértékegységgel. Napi nézetben pl. 4/5 |
| Heatmap | `habitId` (opcionális), `from`, `to` | Naponként: állapot (egy szokásnál) vagy teljesítési arány 0–1 (összes szokásnál), és a napi részletezés |

### Publikus API

Java (a `habit`, `tracking` felületének és a `notification`-nek):

```java
public interface StatsApi {
    DayStatus getDayStatus(UUID habitId, LocalDate date);
    StreakDto getStreak(UUID habitId);
    Map<UUID, StreakDto> getStreaks(Collection<UUID> habitIds);
    List<PendingHabitDto> findPendingForDay(UUID userId, LocalDate date);   // ma még nem teljesített
    List<WeeklyProgressDto> getWeeklyProgress(UUID userId, LocalDate date); // heti állás, pl. 2/3
    PeriodSummaryDto getSummary(UUID userId, Granularity g, LocalDate date);
}
```

REST:

| Metódus | Útvonal |
| --- | --- |
| GET | `/api/stats/streaks?habitId=` |
| GET | `/api/stats/completion-rate?habitId=&period=&from=&to=` |
| GET | `/api/stats/summary?granularity=&date=` |
| GET | `/api/stats/heatmap?habitId=&from=&to=` |

---

## 6. notification modul

**Felelősség:** e-mailes emlékeztetők és figyelmeztetések. A requirements.md szerint ez a **Később** szekcióba tartozik, az MVP-ben csak a váz készül el.

### Ajánlott megoldás: ütemezett feladat + belső esemény

A kérdés az volt, hogy belső esemény vagy ütemezett (`@Scheduled`) feladat legyen. **A kettő együtt az ajánlott**, mert mást oldanak meg:

1. **Ütemező (`@Scheduled`, 15 percenként):** végigmegy az aktív felhasználókon, és a saját időzónájuk szerint eldönti, esedékes-e valamelyik értesítés (pl. a helyi idő 07:00 és 07:15 közé esik). Ha igen, a `StatsApi`-tól lekéri az adatokat. Ehhez kell az ütemező, mert az „este még nem csinálta meg” helyzetet egy esemény sosem jelzi (épp az hiányzik).
2. **Belső esemény:** ha van mit küldeni, az ütemező `NotificationRequestedEvent`-et publikál (címzett, típus, tartalom adatai).
3. **Aszinkron küldő:** egy `@ApplicationModuleListener` (ez `@Async` + `@TransactionalEventListener` egyben) fogadja az eseményt, Thymeleaf e-mail sablonból összeállítja a levelet, és `JavaMailSender`-rel elküldi. Az ütemezőt így nem lassítja a levélküldés.
4. **Nem vész el, nem megy ki kétszer:** a Spring Modulith event publication registry (JPA) újrapróbálja a sikertelen küldést. A `notification_log` táblában (`userId`, típus, dátum) egyedi kulcs biztosítja, hogy egy értesítés egy napon csak egyszer menjen ki.

Ezzel a 7. fázisban a kiemelés egyszerű: az esemény `@Externalized` annotációval a brokerre megy, a küldő a notification-service-be költözik. Üzenetsor (Kafka/RabbitMQ) csak ekkor kell.

### Értesítéstípusok

| Típus | Alapidő (helyi) | Tartalom | Feltétel |
| --- | --- | --- | --- |
| `REGGELI_EMLEKEZTETO` | minden nap 07:00 | A mai esedékes szokások listája, heti szokásoknál a heti állás | Van ma esedékes szokás |
| `ESTI_FIGYELMEZTETES` | minden nap 20:00 | A ma még nem teljesített szokások | Van nem teljesített esedékes szokás |
| `HET_KOZEPI_FIGYELMEZTETES` | szerda 12:00 | `HETI_N` szokások, amelyeknél a heti adag veszélyben van | A még szükséges alkalmak száma nagyobb, mint a hétből hátralévő napok fele (a szerdát is beleszámítva) |
| `HETI_OSSZESITO` | vasárnap 18:00 | A hét napi és heti elmaradásai, valamint dicséret: teljesített szokások, új rekord sorozat | Mindig, ha van aktív szokás |

### Entitások

- **`NotificationSetting`** (tábla: `notification_setting`): `userId`, `type`, `enabled`, `localTime`, `dayOfWeek` (heti típusoknál). Felhasználónként és típusonként egy sor, a fenti táblázat alapértékeivel jön létre.

A **Profil** oldalon a felhasználó típusonként beállítja, kér-e értesítést (be/ki), és mikor (időpont, heti típusoknál a nap is). Az időpont a felhasználó időzónája szerint értendő. Ha egy típus ki van kapcsolva, az ütemező azt kihagyja.
- **`NotificationLog`** (tábla: `notification_log`): `id`, `userId`, `type`, `forDate`, `sentAt`, `status` (`SENT` / `FAILED`). Egyedi kulcs: (`userId`, `type`, `forDate`).

### Publikus API

Java:

```java
public interface NotificationApi {
    void requestNotification(NotificationRequest request); // NotificationRequestedEvent-et publikál, azonnal visszatér
}
```

REST:

| Metódus | Útvonal | Leírás |
| --- | --- | --- |
| GET | `/api/notifications/settings` | Beállítások lekérése |
| PUT | `/api/notifications/settings` | Beállítások módosítása |
| POST | `/api/notifications/test` | Próbalevél küldése magamnak (fejlesztéshez) |

Fejlesztés alatt a levelek egy lokális SMTP tesztszerverre (pl. Mailpit a docker-compose-ban) mennek.

---

## 7. Modulközi kommunikáció

### 7.1 Alapelvek

- **Szinkron hívás** (a másik modul publikus `...Api` interfészén), ha a hívónak **azonnal kell a válasz** a művelet folytatásához vagy a képernyőhöz.
- **Esemény**, ha a küldőnek **elég, hogy megtörtént**, és nem érdekli, ki és mikor reagál rá. A küldő nem ismeri a fogadóit.
- A függőség iránya egyirányú: `user` ← `habit` ← `tracking` ← `stats` ← `notification`. Visszafelé (pl. `tracking` → `stats`) csak esemény mehet, hívás nem. Így nincs körkörös függőség.
- A felületi controllerek több modult is összefoghatnak (pl. a Szokások lista a `stats`-tól kéri a sorozatot). Ezek egy külön `web` csomagba kerülnek, amely minden modul API-ját használhatja, de őt egyik modul sem.

### 7.2 Kommunikációs táblázat

| Küldő / hívó | Fogadó / hívott | Mód | Mit | Miért így | Microservice-ekre bontás után |
| --- | --- | --- | --- | --- | --- |
| `habit` | `user` | szinkron | `UserApi.getTimeZone` | A „ma” (alapértelmezett kezdő dátum, archiválás napja) azonnal kell | A user ID és az időzóna a JWT-ből jön, hívás nélkül |
| `tracking` | `habit` | szinkron | `HabitApi.getHabit`, `findDueHabits` | Mentés előtt ellenőrizni kell (saját-e, archivált-e, kezdő dátum), a Ma táblázat üres sorai is ebből jönnek | REST (`RestClient`), timeout + circuit breaker |
| `tracking` | `user` | szinkron | `UserApi.getTimeZone` | A „jövőbeli dátum” ellenőrzéséhez | JWT |
| `tracking` | `stats` | esemény | `HabitEntryChangedEvent` | A tracking-nek nem kell megvárnia a sorozat újraszámolását | Broker (`@Externalized`) |
| `habit` | `stats` | esemény | `HabitChangedEvent` | A szokás szabályainak változása (goalType, célérték, gyakoriság, archiválás) érvényteleníti a számolt sorozatot | Broker |
| `stats` | `habit` | szinkron | `HabitApi.findHabits` | A számítás alapadatai | REST, vagy a stats saját másolatot tart a `HabitChangedEvent`-ből |
| `stats` | `tracking` | szinkron | `TrackingApi.findEntries` | A számítás alapadatai | REST, vagy saját másolat a `HabitEntryChangedEvent`-ből |
| `web` (Szokások lista, Ma oldal) | `stats` | szinkron | `StatsApi.getStreaks`, `getDayStatus` | A képernyőhöz azonnal kell | A gateway vagy a frontend hívja külön |
| `notification` (ütemező) | `user` | szinkron | `UserApi.findActiveUsers`, időzóna | Kinek és mikor kell küldeni | REST |
| `notification` (ütemező) | `stats` | szinkron | `StatsApi.findPendingForDay`, `getWeeklyProgress`, `getSummary` | Az értesítés tartalma | REST |
| `notification` (ütemező) | `notification` (küldő) | esemény, belső | `NotificationRequestedEvent` | A levélküldés lassú és hibázhat, ne tartsa fel az ütemezőt | Marad belső |

### 7.3 Események

Az események Java recordok a küldő modul **gyökércsomagjában** (ez a publikus API része), múlt idejű névvel. Csak ID-kat és a fogadóknak szükséges minimális adatot tartalmaznak, entitást soha.

| Esemény | Mezők | Küldő | Fogadók | Mikor keletkezik | Mikor kell |
| --- | --- | --- | --- | --- | --- |
| `HabitEntryChangedEvent` | `eventId`, `userId`, `habitId`, `entryId`, `date`, `previousDate` (a módosítás előtti nap; ha nem változott, egyenlő a `date`-tel, így soha nem `null`), `changeType` (`CREATED` / `UPDATED` / `DELETED` / `RESTORED`), `occurredAt` | `tracking` | `stats` | Teljesítés mentése, módosítása, törlése, visszaállítása | MVP |
| `HabitChangedEvent` | `eventId`, `userId`, `habitId`, `changeType` (`CREATED` / `UPDATED` / `ARCHIVED` / `RESTORED`), `occurredAt` | `habit` | `stats` | Szokás létrehozása, módosítása, archiválása, visszaállítása | MVP |
| `StreakChangedEvent` | `eventId`, `userId`, `habitId`, `currentStreak`, `longestStreak`, `newRecord`, `occurredAt` | `stats` | `notification` | Ha egy szokás sorozata változott (új rekordnál `newRecord = true`) | Később, opcionális (azonnali dicséret) |
| `NotificationRequestedEvent` | `eventId`, `userId`, `email`, `type`, `forDate`, `payload` | `notification` (ütemező) | `notification` (küldő) | Ha egy értesítés esedékes és van mit küldeni | L.6 |
| `UserRegisteredEvent` | `eventId`, `userId`, `email`, `timeZone`, `occurredAt` | `user` | `notification` | Regisztráció után: megerősítő e-mail, alapértelmezett értesítési beállítások | L.1, L.2 |
| `PasswordResetRequestedEvent` | `eventId`, `userId`, `email`, `resetLink`, `expiresAt` | `user` | `notification` | Elfelejtett jelszó kérésekor | L.3 |
| `UserDeactivatedEvent` | `eventId`, `userId`, `occurredAt` | `user` | `notification` | Felhasználó inaktívvá tételekor: értesítések leállítása | Később |

Megjegyzések:

- A korábbi `HabitArchivedEvent` és `HabitRestoredEvent` beolvadt a `HabitChangedEvent`-be, mert a szokás módosítása (pl. célérték) ugyanúgy érinti a sorozatot, mint az archiválás.
- Az útmutató példájában szereplő `HabitCompletedEvent` helyett a `tracking` `HabitEntryChangedEvent`-et küld. A tracking ugyanis nem tudja eldönteni, hogy a szokás teljesült-e: ez a goalType szabályától függ (`MAXIMUM`-nál pl. a bejegyzés nélküli nap is teljesített), és ezt csak a `stats` számolja. A „teljesült-e” információ a `stats`-ból jön tovább (`StreakChangedEvent`).
- A `NotificationRequestedEvent` a `notification` modulon belül marad, ezért nem modulközi, de a megbízható küldés miatt ugyanazon a mechanizmuson megy.

### 7.4 Folyamatok

**Pipálás a Ma oldalon**

```mermaid
sequenceDiagram
    participant UI as Ma oldal
    participant T as tracking
    participant H as habit
    participant S as stats
    UI->>T: POST /api/entries
    T->>H: getHabit (saját? archivált?)
    T->>T: mentés + HabitEntryChangedEvent (egy tranzakcióban)
    T-->>UI: 201 + mentett sor
    UI->>S: GET napi állapot, sorozat
    Note over T,S: commit után, aszinkron
    T--)S: HabitEntryChangedEvent
    S->>S: habit_streak frissítése
```

**Esti figyelmeztetés**

```mermaid
sequenceDiagram
    participant J as notification ütemező
    participant U as user
    participant S as stats
    participant M as notification küldő
    J->>U: findActiveUsers (időzónával)
    J->>S: findPendingForDay(user, ma)
    J--)M: NotificationRequestedEvent (ha van elmaradás)
    M->>M: e-mail küldése, notification_log
```

### 7.5 Technikai szabályok

- **Küldés:** `ApplicationEventPublisher`-rel, a küldő tranzakcióján belül.
- **Fogadás:** `@ApplicationModuleListener` (aszinkron, a küldő tranzakciójának sikeres commitja után, saját tranzakcióban). Ha a küldő tranzakciója visszagördül, az esemény nem megy ki.
- **Nem vész el:** a Spring Modulith event publication registry (JPA, `event_publication` tábla) minden eseményt elment, és a sikertelen feldolgozást újraindításkor újrapróbálja. Ez az outbox minta.
- **Idempotens fogadók:** ugyanaz az esemény többször is megérkezhet (újrapróbálás). A `stats` mindig újraszámol, nem növel számlálót; a `notification` a `notification_log` egyedi kulcsával szűri a duplikátumot.
- **Sorrend:** nem garantált, ezért a fogadó nem az esemény adataiból, hanem a forrás API aktuális állapotából számol.
- **Tesztelés:** `@ApplicationModuleTest` és a Modulith `Scenario` API-ja (`publish(...).andWaitForStateChange(...)`).
- **Microservice-ekre bontáskor:** az eseményrecordok az `api-contracts` modulba kerülnek, és `@Externalized("habits.tracking.entry-changed")` formában mennek ki a brokerre.

---

## 8. Adatbázis és Liquibase

```
src/main/resources/db/changelog/
├── db.changelog-master.yaml
├── user/          001-create-app-user.yaml, 002-test-user.yaml (context: dev,test)
├── habit/         001-create-habit.yaml
├── tracking/      001-create-habit-entry.yaml
├── stats/         001-create-habit-streak.yaml
├── notification/  001-create-notification-setting.yaml, 002-create-notification-log.yaml
└── shared/        001-create-event-publication.yaml
```

- Az ID-k UUID-k, az időbélyegek `timestamptz`, a dátumok `date`.
- Modulhatáron át nincs idegen kulcs (a későbbi szétbontás miatt). Modulon belül van.
- Az event publication registry táblája is Liquibase changesettel jön létre (`shared/`).

## 9. Közös elemek (`shared`)

- `CurrentUser`: a bejelentkezett felhasználó ID-ja a Security contextből.
- `Clock` bean és `UserClock` segéd: „ma” a felhasználó időzónája szerint.
- Hibakezelés: `@RestControllerAdvice` ProblemDetail válaszokkal (400 mezőszintű hibalistával, 404 idegen vagy nem létező ID-ra).
- `NotFoundException`, közös validációs üzenetek magyarul (`messages_hu.properties`).

## 10. Eldöntött kérdések (2026-12-07)

1. `IGEN_NEM` szokásnál a `targetValue` automatikusan 1, és nem jelenik meg az űrlapon.
2. `IGEN_NEM` szokásnál egy napon több bejegyzés is csak egyszeri „igen”-nek számít.
3. Hét közepi figyelmeztetés: szerdán megy ki, ha a még szükséges alkalmak száma több, mint a hétből hátralévő napok fele.
4. Az értesítések időpontja és ki-/bekapcsolása a Profil oldalon állítható, típusonként.
5. Az `endDate` archiváláskor automatikusan kitöltődik, visszaállításkor törlődik, a felületen nem jelenik meg.
6. A requirements.md ki lett egészítve az új mezőkkel és szabályokkal.
