# habits-spring
Daily Habits Organizer And Register

Szokáskövető webalkalmazás Spring Boot 4 alapon. A felhasználó szokásokat vesz fel (pl. napi 8000 lépés, heti 3 edzés), naponta rögzíti a teljesítést, és látja a sorozatait (streak), a teljesítési arányait és egy naptáras hőtérképet. Emlékeztetőket e-mailben kap.

A projekt moduláris monolitként indul, a modulhatárokat a Spring Modulith ellenőrzi. Később egyes modulok (először a `notification`, majd a `stats`) külön microservice-be kerülnek.

> **Állapot:** projektváz (2. fázis). A modulok csomagjai, az adatbázis és a Liquibase alap kész, üzleti funkció még nincs.

## Technológiák

| Terület | Eszköz |
| --- | --- |
| Nyelv | Java 21 |
| Keretrendszer | Spring Boot 4.2, Spring Modulith 2.2 |
| Build | Maven (Maven Wrapperrel) |
| Adatbázis | PostgreSQL 18 (fejlesztéshez Dockerben) |
| Séma-migráció | Liquibase, YAML changesetek |
| Perzisztencia | Spring Data JPA (Hibernate) |
| Felület | Thymeleaf, mellette REST API (`/api/...`) |
| Biztonság | Spring Security (form login, BCrypt) |
| E-mail | Spring Mail (`JavaMailSender`) |
| Tesztek | JUnit 5, Mockito, AssertJ, Testcontainers, Spring Modulith Test |
| Megfigyelhetőség | Spring Boot Actuator |

## Modulok

Alapcsomag: `hu.ftec.habits`. Minden modul a saját csomagjában él, a nem publikus osztályok az `internal` alcsomagba kerülnek.

| Modul | Felelősség |
| --- | --- |
| `user` | Felhasználó, profil, hitelesítés |
| `habit` | Szokások létrehozása, szerkesztése, archiválása |
| `tracking` | Napi bejegyzések (teljesítések) rögzítése |
| `stats` | Sorozatok (streak), teljesítési arányok, riportok |
| `notification` | E-mail emlékeztetők |
| `shared` | Közös elemek (aktuális felhasználó, óra, hibakezelés) |

Szabályok röviden: egy modul a másikat csak a publikus API-ján vagy eseményeken keresztül éri el, más modul adatára csak ID-val hivatkozik, és csak a saját tábláit használja. A részletek a [CLAUDE.md](CLAUDE.md)-ben és a [docs/architecture.md](docs/architecture.md)-ben vannak.

## Előfeltételek

- **JDK 21**
- **Docker** (Docker Desktop Windowson) a lokális PostgreSQL-hez és a Testcontainers tesztekhez
- Maven telepítése nem kell, a projekt a Maven Wrappert (`mvnw`, `mvnw.cmd`) használja

## Indítás lokálisan

1. **Környezeti változók.** Másold le a `.env.example` fájlt `.env` néven, és írj bele saját jelszót. A `.env` nem kerül a gitbe.

   ```bash
   cp .env.example .env          # Windows: copy .env.example .env
   ```

2. **Adatbázis indítása.**

   ```bash
   docker compose up -d
   ```

3. **Alkalmazás indítása.** Az alapértelmezett profil a `dev`, ez a docker compose-os PostgreSQL-hez csatlakozik, és a jelszót a `.env`-ből olvassa. Induláskor a Liquibase felépíti a sémát.

   ```bash
   ./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
   ```

4. **Ellenőrzés.** A http://localhost:8080/actuator/health címen `{"status":"UP"}` választ kell kapnod.

Leállítás: `docker compose down`. Ha az adatbázist is törölni akarod: `docker compose down -v`.

Docker Compose nélkül, egy ideiglenes Testcontainers-adatbázissal is elindítható:

```bash
./mvnw spring-boot:test-run
```

## Tesztek

```bash
./mvnw verify                              # teljes build, minden teszttel
./mvnw test -Dtest=ModularityTests         # egy tesztosztály
```

A tesztekhez futó Docker kell: az integrációs tesztek Testcontainers-szel valódi PostgreSQL-en futnak, így a Liquibase migrációk is tesztelve vannak. A `ModularityTests` ellenőrzi, hogy a modulok betartják-e a határaikat.

## Projektszerkezet

```
.
├── docker-compose.yml          lokális PostgreSQL
├── .env.example                minta a .env fájlhoz
├── CLAUDE.md                   fejlesztési szabályok és konvenciók
├── docs/                       követelmények, architektúra, ADR-ek
└── src/
    ├── main/java/hu/ftec/habits/
    │   ├── HabitsApplication.java
    │   ├── shared/  user/  habit/  tracking/  stats/  notification/
    │   │   └── internal/           a modul nem publikus osztályai
    ├── main/resources/
    │   ├── application.yaml, application-dev.yml
    │   └── db/changelog/           Liquibase, modulonként egy mappa
    └── test/java/hu/ftec/habits/   tesztek, Testcontainers konfiguráció
```

## Dokumentáció

- [Követelmények](docs/requirements.md): felhasználói történetek, MVP és későbbi funkciók
- [Architektúra](docs/architecture.md): modulok, entitások, publikus API-k, események, modulközi kommunikáció
- [Architektúra-döntések (ADR)](docs/adr/):
  - [0001 – Moduláris monolit](docs/adr/0001-modularis-monolit.md)
  - [0002 – Liquibase, YAML changesetek](docs/adr/0002-liquibase-yaml.md)
  - [0003 – Maven](docs/adr/0003-maven.md)
  - [0004 – PostgreSQL](docs/adr/0004-postgresql.md)
- [CLAUDE.md](CLAUDE.md): modulszabályok, kódstílus, tesztelési elvárások, munkamenet

## Fejlesztési menet

A fejlesztés egy 7 fázisból álló útmutató szerint halad: tervezés, projektváz, modulok implementálása, tesztek és biztonság, konténerizálás és megfigyelhetőség, CI/CD, végül kiemelés microservice-ekbe. Egy lépés egy commit, `step-<fázis>.<lépés>: <leírás>` üzenettel.
