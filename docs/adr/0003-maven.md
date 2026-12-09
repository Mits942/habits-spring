# ADR-0003: Build eszköz: Maven

**Dátum:** 2026-12-09

## Állapot

Elfogadva

## Kontextus

Szükség van egy build eszközre, amely kezeli a függőségeket, futtatja a teszteket (unit, Testcontainers alapú integrációs, Modulith verifikációs), lefedettségi riportot készít (JaCoCo), konténer image-et épít, és később több modulból álló projektet is kezel (a monolit, az `api-contracts` és a kiemelt szolgáltatások).

A két szóba jövő eszköz a Maven és a Gradle. Mindkettőt támogatja a Spring Boot és a Spring Initializr. A Gradle rugalmasabb és nagy projekteken gyorsabb (inkrementális build, build cache), cserébe a build szkript programkód (Groovy vagy Kotlin DSL), ami nehezebben átlátható, és verziók között gyakrabban változik. A Maven deklaratív, konvenció alapú, a build leírása egységes szerkezetű XML.

## Döntés

A projekt **Maven**nel készül, **Maven Wrapperrel** (`mvnw`), hogy a build minden gépen és a CI-ban ugyanazzal a Maven verzióval fusson.

- Kezdetben egy Maven modul, a Spring Boot parent POM-mal.
- A microservice-ekre bontáskor (útmutató 7. fázis) multi-module projektté alakul: szülő POM `<modules>` listával (`habits-app`, `api-contracts`, `notification-service` stb.), a verziókat a szülő `dependencyManagement` és `pluginManagement` része kezeli.
- A szabványos életciklust használjuk: `./mvnw verify` futtat minden tesztet és ellenőrzést, a CI is ezt hívja.

## Következmények

Előnyök:

- Deklaratív, konvenció alapú build: a projekt szerkezete kiszámítható, kevés egyedi logikával.
- Széles körben ismert, a Spring dokumentáció és a legtöbb példa elsődlegesen Mavenre épül, az IntelliJ IDEA és a GitHub Actions natívan támogatja.
- A multi-module felépítés és a központi verziókezelés jól illeszkedik a tervezett szétbontáshoz.
- A Maven Wrapper miatt nem kell külön Maven telepítés, a build reprodukálható.

Hátrányok és kockázatok:

- A Gradle-nél lassabb lehet nagyobb, több modulból álló buildnél (nincs beépített inkrementális build cache). A CI-ban ezt a függőségek cache-elése (`actions/setup-java` Maven cache) csökkenti.
- Egyedi build lépésekhez plugint kell keresni vagy írni, a build szkript kevésbé rugalmas.
- Az XML bőbeszédű.
