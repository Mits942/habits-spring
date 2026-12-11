# CLAUDE.md

Útmutató a Claude Code-nak (és minden fejlesztőnek) ehhez a repóhoz. Röviden leírja, mi a projekt, milyen szabályok szerint épül, és hogyan kell buildelni és tesztelni. A részletek a `docs/` mappában vannak; ha ez a fájl és a `docs/` ellentmond egymásnak, szólj, és javítsuk.

## A projekt célja

Szokáskövető webalkalmazás (habits): a felhasználó szokásokat vesz fel (pl. napi 8000 lépés, heti 3 edzés), naponta rögzíti a teljesítést, és látja a sorozatait (streak), a teljesítési arányait és egy naptáras hőtérképet. Emlékeztetőket kap e-mailben.

- Moduláris monolitként készül (Spring Boot 4 + Spring Modulith), a 7. fázisban egyes modulok (először a `notification`) külön microservice-be kerülnek.
- Tanuló- és referenciaprojekt: a kód legyen olvasható, a döntések indokolhatók.

**Dokumentáció, amiből dolgozunk:**

| Fájl | Tartalom |
| --- | --- |
| `docs/requirements.md` | Felhasználói történetek, MVP és később |
| `docs/architecture.md` | Modulok, entitások, publikus API-k, események, kommunikációs táblázat |
| `docs/adr/` | Architektúra-döntések (Nygard sablon) |
| `../docs/ROADMAP.md` (a repón kívül) | Fejlesztési útmutató, 7 fázis, 48 lépés |

## Technológiák

Java 21 · Spring Boot 4.2 · Spring Modulith 2.2 · Maven (wrapperrel) · PostgreSQL 18 · Liquibase (YAML) · Spring Data JPA (Hibernate) · Thymeleaf · Spring Security · Testcontainers · JUnit 5, AssertJ, Mockito.

Alapcsomag: `hu.ftec.habits`. Főosztály: `HabitsApplication`.

## Parancsok

```bash
# Lokális adatbázis (a .env-ből olvassa a jelszót, minta: .env.example)
docker compose up -d
docker compose down          # leállítás (-v: az adatbázis törlése is)

# Teljes build tesztekkel (Testcontainers miatt futó Docker kell)
./mvnw verify

# Csak egy tesztosztály vagy metódus
./mvnw test -Dtest=HabitServiceTest
./mvnw test -Dtest=HabitServiceTest#archivesHabit

# Alkalmazás indítása (alapértelmezett profil: dev, a docker compose-os Postgreshez csatlakozik)
./mvnw spring-boot:run

# Indítás Testcontainers Postgresszel, docker compose nélkül
./mvnw spring-boot:test-run
```

Windowson `mvnw.cmd` vagy PowerShellben `.\mvnw`. Egészség-ellenőrzés: `http://localhost:8080/actuator/health`.

## Modulok

| Modul | Felelősség | Saját táblák (tervezett) |
| --- | --- | --- |
| `shared` | Közös elemek: `CurrentUser`, `Clock`, hibakezelés (ProblemDetail), közös kivételek. OPEN modul, üzleti logika nincs benne. | `event_publication` |
| `user` | Felhasználó, profil, hitelesítés | `app_user` |
| `habit` | Szokások létrehozása, szerkesztése, archiválása | `habit` |
| `tracking` | Napi bejegyzések (teljesítések) | `habit_entry` |
| `stats` | Teljesítés, sorozat, arány, riportok számítása | `habit_streak` |
| `notification` | E-mail emlékeztetők | `notification_setting`, `notification_log` |

A megengedett függőségek irányát a modulok `package-info.java`-jában az `@ApplicationModule(allowedDependencies = ...)` rögzíti: `user` ← `habit` ← `tracking` ← `stats` ← `notification` (mind használhatja a `shared`-et). Visszafelé csak esemény mehet.

## Modulszabályok (kötelező)

1. **Csak publikus API.** Egy modul a másikat kizárólag a modul gyökércsomagjában lévő publikus interfészen (pl. `HabitApi`), DTO recordokon és eseményeken keresztül éri el. Másik modul `internal` csomagjára hivatkozni tilos.
2. **Csak ID-s hivatkozás.** Más modul adatára csak ID-val hivatkozunk (`UUID userId`, `UUID habitId`). Modulhatáron át nincs `@ManyToOne`/`@OneToMany`, nincs JPA-kapcsolat és nincs adatbázis-szintű idegen kulcs. Modulon belül lehet.
3. **Csak saját táblák.** Minden modul csak a saját tábláit olvassa és írja, a saját repository-jain keresztül. Más modul táblájára nincs natív query, join vagy view.
4. **Entitás nem lép ki a modulból.** A modulhatáron csak DTO (Java `record`) vagy esemény megy át, entitás soha. A controller sem ad vissza entitást.
5. **Szinkron hívás csak „lefelé”.** Ha egy hívás körkörös függőséget okozna, esemény kell helyette. Új modulfüggőség csak az `allowedDependencies` és a `docs/architecture.md` 7. fejezetének módosításával vehető fel.
6. **Üzleti számítás egy helyen.** A teljesítés, a sorozat és az arány számítása csak a `stats` modulban van; a többi modul a `StatsApi`-t hívja.
7. **A „ma” a felhasználó időzónája szerint** értendő. Az aktuális időt mindig az injektált `Clock` adja, `LocalDate.now()` / `Instant.now()` paraméter nélkül nem használható.

A szabályokat a `ModularityTests` (`ApplicationModules.verify()`) ellenőrzi; ennek mindig zöldnek kell lennie.

## Csomagszerkezet egy modulon belül

```
hu.ftec.habits.habit
├── HabitApi.java              // publikus interfész
├── HabitDto.java, ...         // publikus DTO recordok (request/response)
├── HabitChangedEvent.java     // publikus esemény (record, múlt idejű név)
├── package-info.java          // @ApplicationModule
└── internal
    ├── Habit.java             // JPA entitás
    ├── HabitRepository.java   // Spring Data JPA, package-private
    ├── HabitService.java      // a HabitApi implementációja, @Transactional
    ├── HabitMapper.java       // entitás <-> DTO
    ├── HabitController.java   // Thymeleaf MVC controller
    └── HabitRestController.java  // /api/habits
```

- Az `internal` csomag osztályai lehetőleg package-private-ok.
- Kívülről csak a publikus interfész típusára injektálunk (`HabitApi`), az implementációra soha.

## Események

- Java `record`, múlt idejű névvel (`HabitEntryChangedEvent`), a küldő modul gyökércsomagjában. Csak ID-kat és a fogadóknak szükséges minimális adatot tartalmaz, entitást soha.
- Küldés `ApplicationEventPublisher`-rel a küldő tranzakcióján belül; fogadás `@ApplicationModuleListener`-rel.
- A fogadó legyen idempotens (ugyanaz az esemény többször is megérkezhet), és ne az esemény sorrendjére építsen.
- Az események listája és mezői a `docs/architecture.md` 7.3 fejezetében vannak; új esemény ott is felvezetendő.

## Adatbázis és Liquibase

- Minden sémaváltozás Liquibase changesettel, **YAML** formátumban (ADR-0002). `ddl-auto: validate`, a Hibernate sémát nem generál.
- Modulonként egy mappa: `src/main/resources/db/changelog/<modul>/`. Új changeset = új fájl `NNN-leiras.yaml` néven (pl. `001-create-habit.yaml`) + egy `include` a modul `changelog.yaml`-jának végére. `includeAll` nem használható.
- **Már commitolt changesetet nem módosítunk**, javítás új changesettel megy.
- Changeset `author`: `habits`. Az `id` egyezzen a fájlnévvel (kiterjesztés nélkül), ha egy fájlban több changeset van, `-1`, `-2` utótaggal.
- ID-k: `UUID`, időbélyeg: `TIMESTAMP WITH TIME ZONE` (Java: `Instant`), dátum: `DATE` (Java: `LocalDate`). Táblanév: egyes szám, snake_case (`habit_entry`); a `user` foglalt szó, ezért `app_user`.

## Kódstílus

- **Nyelv:** az azonosítók (osztály, metódus, változó, tábla, oszlop) angolul. A domain enum-értékek a dokumentáció szerint maradnak (pl. `IGEN_NEM`, `MINIMUM`, `MAXIMUM`). Kommentek és Javadoc magyarul. A felületi szövegek és a validációs üzenetek kulcsokkal (`{habit.name.notBlank}`) mennek, a szövegek magyarul a `messages_hu.properties`-ben, angolul az alapértelmezett `messages.properties`-ben; minden kulcs mindkét fájlba kerül. A felület nyelve rögzítetten magyar (`spring.web.locale: hu`, `locale-resolver: fixed`).
- **Lombok nincs.** DTO-hoz és eseményhez `record`, az entitásokhoz kézzel írt (IDE-vel generált) konstruktor, getterek és szándékos nevű módosító metódusok (pl. `archive(...)`) setterek helyett.
- Java 21: DTO-k, események, értékobjektumok `record`-ként. `var` csak akkor, ha a típus a jobb oldalból egyértelmű.
- Konstruktoros injektálás, `final` mezőkkel. Mezőinjektálás (`@Autowired` mezőn) tilos.
- `Optional` csak visszatérési típusként, mezőként és paraméterként nem.
- Null helyett üres lista; a publikus API-n `null` ne menjen ki.
- `@Transactional` a service rétegben (az `internal` implementáción), olvasásnál `readOnly = true`. Controllerben és repository-ban nincs.
- Validáció Bean Validationnel a request DTO-kon (`@NotBlank`, `@PositiveOrZero`, `@PastOrPresent` stb.), a controller `@Valid`-dal fogadja.
- Hibakezelés: REST-en `ProblemDetail` a közös `@RestControllerAdvice`-ból (`shared`); idegen vagy nem létező ID → 404. MVC oldalon a hibák az űrlapon jelennek meg.
- Konfiguráció `application.yaml` / `application-<profil>.yml` fájlokban, YAML formátumban. Titok (jelszó, kulcs) soha nem kerül a repóba: környezeti változóból vagy a `.env`-ből jön.
- Formázás: 4 szóköz behúzás, sorhossz kb. 120 karakter, az IntelliJ alapértelmezett Java formázója szerint. Wildcard import nincs.
- Logolás SLF4J-vel (`LoggerFactory.getLogger(...)`), paraméterezett üzenettel (`log.info("Habit {} archived", id)`), személyes adat (jelszó, e-mail) nem kerül a logba.

## Tesztelési elvárás

- **Minden változáshoz teszt tartozik.** Új üzleti szabályhoz unit teszt minden ágára; hibajavításhoz előbb egy, a hibát reprodukáló teszt.
- A `./mvnw verify` minden commit előtt zöld legyen. Teszt kikapcsolása (`@Disabled`) vagy törlése a zöldítés kedvéért tilos.
- Tesztszintek:
  - **Unit:** JUnit 5 + Mockito + AssertJ a service-ekre és a számításokra (pl. streak). Spring context nélkül.
  - **Szeletelt:** `@WebMvcTest` a controllerekre (validáció, HTTP státusz, jogosultság `@WithMockUser`-rel), `@DataJpaTest` a repository-kra.
  - **Modul:** `@ApplicationModuleTest` modulonként, a modulközi események `Scenario` API-val.
  - **Integrációs:** `@SpringBootTest` + Testcontainers PostgreSQL (`TestcontainersConfiguration`, `@ServiceConnection`), így a Liquibase migrációk is tesztelve vannak. H2 nem használható.
- Tesztosztály neve: `<Osztály>Test` (unit, szelet), `<Folyamat>IT` vagy `...Tests` (integrációs). Tesztmetódus neve a viselkedést írja le (`archivedHabitIsNotDueToday`), szükség esetén `@DisplayName` magyarul.
- Időfüggő tesztben rögzített `Clock` (`Clock.fixed(...)`), a felhasználó időzónájával.
- Lefedettségi cél (4. fázistól, JaCoCo): az üzleti logikán legalább 80%.

## Munkamenet

- A kódot a Claude Code ebbe a mappába (`C:\Repo\Claude-code\habits\idea`) írja. A fejlesztő IntelliJ IDEA-ban átnézi, és **ő maga** kommitál és pushol. A Claude Code nem kommitál, nem pushol, és nem nyit PR-t.
- Egy ROADMAP-lépés = egy commit, üzenet: `step-<fázis>.<lépés>: <rövid leírás>` (pl. `step-3.1: habit Liquibase changeset`).
- Új konvenció vagy eltérő döntés esetén: ADR a `docs/adr/` mappába, és ennek a fájlnak a frissítése.
- Függőség hozzáadása vagy verzióemelés csak indokkal; a verziókat a Spring Boot BOM kezeli, saját verzió csak property-vel (`<xyz.version>`), megjegyzéssel.
