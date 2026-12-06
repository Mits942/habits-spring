# habits-spring-project – Fejlesztési útmutató lépésről lépésre

Dec 6, 2026 · @Joei

A szokáskövető (habits) alkalmazás először moduláris monolitként készül el, és csak a végén kerülnek ki egyes modulok külön microservice-be. Az útmutató 7 fázisban, 48 lépésben vezet végig a tervezéstől a telepített, több szolgáltatásból álló rendszerig.

## Hogyan használd

- Haladj fázisonként sorban. Egy fázis akkor kész, ha minden „Kész, ha” pontja ki van pipálva.
- Minden lépésnél van egy **Claude Code prompt**. Ezt másold be, és igazítsd a pillanatnyi állapothoz.
- Egy lépés = egy commit (vagy egy kis PR). A commit üzenetben hivatkozz a lépés számára, pl. `step-12: HabitRepository`.
- Minden nagyobb lépés után kérd meg a Claude Code-ot, hogy frissítse a `CLAUDE.md`-t, ha új konvenció született.
- Ha egy lépésnél eltérő döntést hozol, írd be a `docs/adr/` mappába, és javítsd ezt a dokumentumot is.

## Rögzített döntések

| Terület | Döntés | Megjegyzés |
| --- | --- | --- |
| Nyelv | Java 21 vagy 25 (LTS) | Amit a lokális JDK és a CI is támogat |
| Keretrendszer | Spring Boot 4.x | Spring Modulith a modulhatárokhoz |
| Build | Maven | Kezdetben egy modul, a 7. fázisban multi-module |
| Adatbázis-migráció | Liquibase | Modulonként külön changelog, SQL formátumú changesetek |
| Adatbázis (fejlesztés, teszt) | PostgreSQL Dockerben | docker-compose és Testcontainers |
| Adatbázis (éles) | Opcionálisan Supabase | Csak Postgresként, a session pooler címén; Supabase Auth nélkül |
| Webes felület | Thymeleaf | Mellette REST API a későbbi frontendhez és a szolgáltatásokhoz |
| Biztonság | Spring Security | Később OAuth2/OIDC (Keycloak) |
| CI/CD | GitHub Actions | Image a GHCR-be |

## A tervezett modulok

| Modul | Felelősség | Később külön szolgáltatás? |
| --- | --- | --- |
| `user` | Regisztráció, profil | Igen, vagy Keycloak váltja ki |
| `habit` | Szokások létrehozása, szerkesztése | Igen |
| `tracking` | Napi teljesítések (check-in) | Igen |
| `stats` | Sorozatok (streak), statisztikák | Igen, az első jelöltek egyike |
| `notification` | Emlékeztetők | Igen, az első kiemelendő modul |

## 1. fázis: Tervezés

A fázis eredménye egy `docs/` mappa, amelyből a Claude Code minden későbbi lépésnél dolgozik. Kódot itt még nem írsz.

1. **Funkciók rögzítése.** Írd le a felhasználói történeteket: szokás létrehozása, napi pipálás, sorozat (streak) megjelenítése, emlékeztető.
   - Claude Code prompt: *„Készíts docs/requirements.md fájlt egy szokáskövető alkalmazás felhasználói történeteivel. Funkciók: …. Legyen MVP és később szekció.”*
2. **Bounded contextek kijelölése.** Az öt modul a fenti táblázat szerint. Modulonként írd le, milyen adatot birtokol.
   - Claude Code prompt: *„A docs/requirements.md alapján készíts docs/architecture.md-t: modulok, felelősségük, birtokolt entitások, publikus API-juk.”*
3. **Kommunikáció a modulok között.** Döntsd el hívásonként: szinkron (azonnal kell a válasz) vagy esemény (elég később tudni róla).
   - Példa: `tracking` → `HabitCompletedEvent` → `stats` és `notification`.
   - Claude Code prompt: *„Egészítsd ki az architecture.md-t egy modulközi kommunikációs táblázattal és az események listájával (név, mezők, küldő, fogadók).”*
4. **Adatbirtoklási szabály.** Minden modul csak a saját tábláit éri el. Más modul adatára csak ID-val hivatkozik, és a publikus API-ján keresztül kérdez le.
5. **ADR-ek.** Hozd létre a `docs/adr/` mappát, és írd meg az első ADR-eket a fenti döntésekről (moduláris monolit, Maven, Liquibase, PostgreSQL).
   - Claude Code prompt: *„Írj ADR-eket a docs/adr mappába (Michael Nygard sablon) ezekről a döntésekről: ….”*

**Kész, ha:**

- [ ] Megvan a `docs/requirements.md` MVP-listával
- [ ] Megvan a `docs/architecture.md` modulokkal, entitásokkal, eseményekkel
- [ ] Legalább 4 ADR van a `docs/adr/` mappában
- [ ] Le tudod rajzolni fejből, melyik modul melyik eseményt küldi

## 2. fázis: Projekt-váz

A fázis végére egy induló, üres Spring Boot alkalmazás fut, a modulcsomagokkal és a Claude Code-nak szóló szabályokkal.

6. **Maven projekt generálása.** Spring Initializr (start.spring.io) vagy Claude Code. Függőségek: Spring Web, Thymeleaf, Spring Data JPA, Validation, PostgreSQL Driver, Liquibase, Spring Boot Actuator, Spring Modulith, Testcontainers, DevTools.
   - Claude Code prompt: *„Hozz létre Maven alapú Spring Boot 4 projektet hu.\<cég>.habits csomaggal, Java 21-gyel, ezekkel a függőségekkel: …. Legyen Maven Wrapper.”*
7. **Modulcsomagok.** Az alapcsomag alatt egy-egy csomag modulonként: `user`, `habit`, `tracking`, `stats`, `notification`, plusz egy `shared` a közös dolgoknak. Minden modulon belül `internal` alcsomag a nem publikus osztályoknak.
8. **Lokális PostgreSQL.** `docker-compose.yml` egy `postgres` szolgáltatással, névvel ellátott volume-mal. Az `application-dev.yml` erre mutat.
   - Claude Code prompt: *„Készíts docker-compose.yml-t PostgreSQL-lel (habits adatbázis, volume) és application-dev.yml-t, ami erre csatlakozik. A jelszó .env fájlból jöjjön, a .env kerüljön a .gitignore-ba.”*
9. **Liquibase alap.** `db/changelog/db.changelog-master.yaml`, amely modulonként include-ol egy mappát (`db/changelog/habit/` stb.).
10. **CLAUDE.md.** Leírja a modulszabályokat, a csomagkonvenciót, a build és teszt parancsokat, és hogy minden változáshoz teszt kell.
    - Claude Code prompt: *„Írj CLAUDE.md-t: projekt célja, modulok és szabályaik (csak publikus API, csak ID-s hivatkozás, csak saját táblák), parancsok (./mvnw verify, docker compose up), kódstílus, tesztelési elvárás.”*
11. **Git repo és GitHub.** `.gitignore`, `README.md`, első commit, push egy új GitHub repóba.

**Kész, ha:**

- [ ] `docker compose up -d` után a `./mvnw spring-boot:run` hiba nélkül elindul
- [ ] A Liquibase lefut (üres master changeloggal is)
- [ ] A `/actuator/health` UP választ ad
- [ ] A `CLAUDE.md` és a `README.md` a repóban van, a kód a GitHubon

## 3. fázis: Rétegek implementálása modulonként

Először a `habit` modult építsd fel teljesen, a webes felülettől a tábláig, és csak utána a többit. A 12–19. lépések modulonként ismétlődnek.

12. **Liquibase changeset.** A modul táblái a saját changelog mappájában, SQL formátumban.
    - Claude Code prompt: *„Készíts Liquibase SQL changesetet a habit modulhoz: habit tábla (id UUID, user\_id UUID, name, description, frequency, created\_at). Include-old a master changelogba.”*
13. **Entity.** JPA entitás az `internal` csomagban. Más modul entitására csak ID-val hivatkozik (`userId: UUID`), `@ManyToOne` nincs modulhatáron át.
14. **Repository.** Spring Data JPA interfész, package-private, az `internal` csomagban.
15. **Publikus API és service.** A modul gyökerében egy interfész (pl. `HabitApi`), mellette a DTO-k. Az implementáció (`HabitService`) az `internal` csomagban, `@Transactional` metódusokkal.
    - Claude Code prompt: *„Készítsd el a habit modul entitását, repository-ját, a publikus HabitApi interfészt DTO-kkal és a HabitService implementációt a CLAUDE.md szabályai szerint. Unit teszteket is írj.”*
16. **Mapping.** Entity ↔ DTO átalakítás MapStructtal vagy kézzel. A modulhatáron csak DTO (Java record) megy át.
17. **Controller és nézet.** Egy MVC controller Thymeleaf sablonokkal (lista, új, szerkesztés), és egy `@RestController` `/api/habits` útvonalon.
    - Claude Code prompt: *„Készíts Thymeleaf alapú listázó és szerkesztő oldalt a szokásokhoz, valamint REST controllert /api/habits alatt. A controllerek csak a HabitApi-t használják.”*
18. **Validáció és hibakezelés.** Bean Validation a DTO-kon. Közös `@RestControllerAdvice` a `shared` csomagban, ProblemDetail válaszokkal; az MVC oldalon a hibák az űrlapon jelennek meg.
19. **Modulközi események.** A `tracking` modul `HabitCompletedEvent`-et küld `ApplicationEventPublisher`-rel. A `stats` és a `notification` `@ApplicationModuleListener`-rel fogadja. Kapcsold be a Spring Modulith event publication registry-t (JPA), így az események nem vesznek el.
    - Claude Code prompt: *„A tracking modul check-in mentésekor publikáljon HabitCompletedEvent-et. A stats modul számolja újra a streaket @ApplicationModuleListener-rel. Használd a Modulith event publication registry-t JPA-val.”*

**Kész, ha:**

- [ ] Böngészőben létre tudsz hozni, listázni és szerkeszteni szokást
- [ ] Egy napi pipálás után frissül a streak
- [ ] A REST API ugyanazt tudja, mint a felület
- [ ] Egyetlen modul sem hivatkozik másik modul `internal` csomagjára

## 4. fázis: Tesztek és biztonság

A fázis végére a `./mvnw verify` minden réteget lefed, és a felület csak bejelentkezve használható. A teszteket a 3. fázis közben is írd, itt a hiányokat pótolod és egységesítesz.

20. **Unit tesztek.** JUnit 5 és Mockito a service-ekre. Az üzleti szabályok (pl. streak számítás) minden ágára legyen teszt.
21. **Szeletelt tesztek.** `@WebMvcTest` a controllerekre (validáció, HTTP státuszok), `@DataJpaTest` a repository-kra.
22. **Integrációs tesztek Testcontainers-szel.** Valódi PostgreSQL konténerben, `@ServiceConnection`-nel. A Liquibase itt is lefut, így a migrációk is tesztelve vannak.
    - Claude Code prompt: *„Készíts közös Testcontainers konfigurációt PostgreSQL-lel (@ServiceConnection), és írj integrációs tesztet a habit létrehozás → check-in → streak folyamatra.”*
23. **Modulstruktúra-teszt.** Egy teszt `ApplicationModules.of(HabitsApplication.class).verify()` hívással, plusz `@ApplicationModuleTest` modulonként. A Modulith `Documenter` generálja a moduldiagramot a `docs/` mappába.
24. **Spring Security.** Form login, jelszó BCrypttel, a felhasználók a `user` modul táblájában. A REST API-n egyelőre HTTP Basic vagy session; a 7. fázisban vált OAuth2-re.
    - Claude Code prompt: *„Vezess be Spring Security-t form loginnal, a user modulban tárolt felhasználókkal (BCrypt). Minden szokás a bejelentkezett felhasználóhoz tartozzon. Írj hozzá teszteket @WithMockUser-rel.”*
25. **Lefedettség.** JaCoCo a Maven buildben, riporttal. Cél: az üzleti logikán legalább 80%.

**Kész, ha:**

- [ ] A `./mvnw verify` zöld, a Testcontainers tesztekkel együtt
- [ ] A modulstruktúra-teszt zöld
- [ ] Bejelentkezés nélkül egyik oldal sem érhető el, és mindenki csak a saját szokásait látja
- [ ] Van JaCoCo riport

## 5. fázis: Futtathatóság, konténer, megfigyelhetőség

A fázis végére az alkalmazás egyetlen `docker compose up` paranccsal elindul, és látszik, mi történik benne.

26. **Profilok és konfiguráció.** `dev`, `test`, `prod` profil. Titok (jelszó, URL) csak környezeti változóból jön, a repóba nem kerül.
27. **Actuator.** `health`, `info`, `metrics`, `prometheus` végpontok. Readiness és liveness probe-ok bekapcsolva (Kubernetes-hez kelleni fog).
28. **Logolás és tracing.** Strukturált JSON log (a Spring Boot beépített támogatásával), trace ID a logsorokban. Micrometer Tracing + OpenTelemetry.
    - Claude Code prompt: *„Kapcsold be a strukturált JSON logolást a prod profilban, és vezess be Micrometer Tracinget OpenTelemetry exporterrel, hogy a trace ID megjelenjen a logokban.”*
29. **Konténerizálás.** Image készítése `./mvnw spring-boot:build-image` paranccsal (Buildpacks), vagy többlépcsős Dockerfile-lal, ha teljes kontrollt akarsz.
30. **Teljes docker-compose.** Az alkalmazás és a PostgreSQL együtt. Opcionálisan Prometheus és Grafana, hogy lásd a metrikákat.
    - Claude Code prompt: *„Bővítsd a docker-compose.yml-t az alkalmazás image-ével (prod profil), healthcheckkel és depends\_on feltétellel, valamint Prometheus és Grafana szolgáltatással.”*
31. **Supabase próba (opcionális).** Hozz létre egy Supabase projektet, és indítsd el a `prod` profilt a session pooler JDBC URL-jével. A Liquibase üres adatbázison is felépíti a sémát.

**Kész, ha:**

- [ ] `docker compose up` után a teljes alkalmazás böngészőből használható
- [ ] A `/actuator/prometheus` metrikákat ad, és a logokban van trace ID
- [ ] A repóban nincs jelszó vagy más titok

## 6. fázis: CI/CD

A fázis végére minden push automatikusan buildel és tesztel, a main ágra kerülő kód pedig image-ként települ.

32. **Branch-stratégia.** Trunk-based: rövid életű feature ágak, PR a mainre. A main védett: csak zöld CI-jal és PR-rel lehet bele merge-ölni.
33. **CI workflow.** GitHub Actions minden pushra és PR-re: JDK beállítása Maven cache-sel, `./mvnw verify` (a Testcontainers a GitHub runneren működik), JaCoCo riport feltöltése.
    - Claude Code prompt: *„Írj .github/workflows/ci.yml-t: push és pull\_request eseményre, JDK 21 Maven cache-sel, ./mvnw verify, a teszt- és JaCoCo riport artifactként.”*
34. **Statikus elemzés.** Checkstyle vagy Spotless a formázásra, SpotBugs vagy SonarCloud a hibákra. Dependabot a függőségfrissítésekre.
35. **Image build és push.** A mainre merge után image a GHCR-be, két taggel: commit SHA és `latest`. Kiadáskor (git tag) szemantikus verzió tag, pl. `v0.3.0`.
    - Claude Code prompt: *„Írj workflow-t, ami a mainre merge után spring-boot:build-image-gel image-et készít, és a GHCR-be pusholja SHA és latest taggel; v* git tagre verziótaggel is.”\*
36. **CD.** Első lépésben egy VPS docker-compose-zal: a workflow SSH-n frissíti az image-et. Alternatívaként egy PaaS (pl. Render, Fly.io) a GHCR image-ével. A Kubernetes a 7. fázisba való.
37. **Titkok a CI-ban.** GitHub Secrets (adatbázis URL, jelszó, SSH kulcs). A workflow-kban soha nem írod ki őket.

**Kész, ha:**

- [ ] Egy PR-en látszik a zöld vagy piros CI
- [ ] A mainre merge után új image jelenik meg a GHCR-ben
- [ ] Az új verzió kézi beavatkozás nélkül elérhető a célkörnyezetben

## 7. fázis: Kiemelés microservice-ekbe

Az első kiemelt szolgáltatás a `notification` legyen. Csak eseményeket fogad, így a legkevesebb szálon kötődik a monolithoz. Utána a `stats` következhet.

&#91;embedded content: célarchitektúra a 7. fázis után · monolit, broker, első kiemelt szolgáltatás\]

A monolit és a notification-service között nincs közvetlen hívás. Ha az egyik áll, a másik tovább működik, és saját adatbázis-sémát használ.

38. **Multi-module Maven.** Szülő POM `<modules>` listával: `habits-app` (a monolit maradéka), `notification-service`, `api-contracts` (közös esemény- és DTO-osztályok). A verziókat a szülő POM `dependencyManagement` része kezeli.
    - Claude Code prompt: *„Alakítsd át a projektet multi-module Mavenre: parent POM, habits-app, api-contracts, notification-service. A HabitCompletedEvent kerüljön az api-contracts modulba.”*
39. **Üzenetközvetítő.** Kafka vagy RabbitMQ a docker-compose-ban. A Modulith `@Externalized` annotációjával a meglévő események kódváltozás nélkül ki tudnak menni a broker-re; az event publication registry adja az outbox mintát.
40. **A notification-service felépítése.** Önálló Spring Boot alkalmazás saját adatbázis-sémával és Liquibase changeloggal, Kafka/RabbitMQ listenerrel. A modul kódja kikerül a monolitból.
    - Claude Code prompt: *„Emeld ki a notification modult a notification-service alkalmazásba. Saját sémát, Liquibase changelogot és Kafka listenert kapjon a HabitCompletedEvent-re. A monolit az eseményt @Externalized-dal küldje.”*
41. **Szinkron hívások.** Ahol egy szolgáltatásnak azonnal kell adat a másiktól, Spring `RestClient` vagy deklaratív HTTP Interface (`@HttpExchange`).
42. **API Gateway.** Spring Cloud Gateway egységes belépési ponttal, útvonalankénti továbbítással a szolgáltatásokhoz.
43. **Hitelesítés több szolgáltatásban.** Keycloak a docker-compose-ban. A gateway OAuth2 login-t végez, a szolgáltatások resource serverként JWT-t ellenőriznek.
44. **Rugalmasság.** Resilience4j a szinkron hívásokon: timeout, retry, circuit breaker, fallback.
45. **Megfigyelhetőség szolgáltatásokon át.** Elosztott tracing Zipkinnel vagy Jaegerrel. Egy kérés trace ID-ja a gateway-től a notification-service-ig követhető.
46. **Szerződéstesztek.** Spring Cloud Contract vagy Pact az eseményekre és a REST hívásokra, hogy egy szolgáltatás változása ne törje el a többit.
47. **Kubernetes.** Lokálisan kind vagy k3d. Deployment, Service, ConfigMap, Secret szolgáltatásonként, Helm charttal. A readiness és liveness probe az Actuator végpontjaira mutat. Kubernetes alatt nem kell Eureka és Config Server.
48. **CI/CD szolgáltatásonként.** A workflow csak a megváltozott Maven modult buildeli és telepíti (path filter). Opcionálisan Argo CD a GitOps alapú telepítéshez.

**Kész, ha:**

- [ ] A notification-service külön konténerben fut, és a monolit eseményeit a brokeren keresztül kapja meg
- [ ] Ha a notification-service áll, a monolit tovább működik, és újraindulás után az események nem vesznek el
- [ ] Egy kérés trace-e végigkövethető a szolgáltatásokon
- [ ] A rendszer lokális Kubernetesen Helm charttal elindul

## Interjú-fókusz

Interjún ezekre a fázisokra kérdeznek rá a legtöbbször. Minden témánál próbáld meg a saját kódodon, 2–3 mondatban elmagyarázni a döntést.

| Téma | Fázis, lépés | Tipikus kérdés |
| --- | --- | --- |
| Rétegek, DTO-k, modulhatárok | 3. fázis, 13–16. | Miért nem adod ki az entitást a controllerből? |
| Tranzakciók | 3. fázis, 15. | Mi történik `@Transactional` metóduson belüli önhíváskor? |
| Eseményalapú kommunikáció, outbox | 3. fázis 19., 7. fázis 39. | Hogyan garantálod, hogy az esemény nem vész el? |
| Tesztelési piramis, Testcontainers | 4. fázis, 20–23. | Mit tesztelsz unit, slice és integrációs teszttel? |
| Biztonság, JWT, OAuth2 | 4. fázis 24., 7. fázis 43. | Hogyan hitelesít egy szolgáltatás egy másik felé? |
| Rugalmasság | 7. fázis, 44. | Mikor nyit a circuit breaker, és mi a fallback? |
| Megfigyelhetőség | 5. fázis 28., 7. fázis 45. | Hogyan keresel hibát egy több szolgáltatáson átmenő kérésben? |
| Monolit vagy microservice | 7. fázis | Mikor éri meg szétszedni, és mibe kerül? |

## Záró ellenőrzőlista

- [ ] A rendszer egy paranccsal elindul lokálisan (docker-compose vagy kind)
- [ ] A CI minden PR-en lefut, a CD automatikusan telepít
- [ ] A `docs/` mappában naprakész az architektúra, az ADR-ek és a moduldiagram
- [ ] A README leírja, hogyan kell elindítani és kipróbálni, képernyőképpel
- [ ] A GitHub repó nyilvános, és megadható referenciaként egy önéletrajzban
