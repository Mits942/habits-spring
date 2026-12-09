# ADR-0002: Adatbázis-migráció Liquibase-zel, YAML changelogokkal

**Dátum:** 2026-12-09

## Állapot

Elfogadva. Felváltja a fejlesztési útmutató korábbi „SQL formátumú changesetek” megállapítását.

## Kontextus

Az adatbázis-sémát verziókezelten, reprodukálhatóan kell felépíteni és módosítani minden környezetben: a fejlesztői gépen, a Testcontainers alapú integrációs tesztekben, a CI-ban és éles környezetben. Kézi sémamódosítás nem megengedett.

Szempontok:

- A modulok saját táblákat birtokolnak (ADR-0001), és később külön szolgáltatásba, külön adatbázis-sémába kerülnek. A migrációknak ezért modulonként elkülönülve kell élniük.
- Kezdőadatok is kellenek (pl. tesztfelhasználó), ezek környezetenként eltérhetnek.
- Az éles adatbázis később felhőben menedzselt PostgreSQL lesz (ADR-0004), a szolgáltató nem végleges.
- A két elterjedt eszköz a Flyway és a Liquibase. A Flyway egyszerűbb, sorszámozott SQL fájlokkal dolgozik; visszagörgetés (undo) csak fizetős változatban érhető el. A Liquibase strukturált changelogokat, changeset-szintű előfeltételeket (preconditions), környezet szerinti szűrést (contexts, labels) és sok változástípusnál automatikus rollbacket ad.

## Döntés

Az adatbázis-migrációt **Liquibase**-zel végezzük, a changelogokat és a changeseteket **YAML** formátumban írjuk.

- Belépési pont: `src/main/resources/db/changelog/db.changelog-master.yaml`, amely modulonként egy mappát include-ol (`user/`, `habit/`, `tracking/`, `stats/`, `notification/`, `shared/`).
- Egy fájl egy logikai változást tartalmaz, sorszámmal: pl. `habit/001-create-habit-table.yaml`.
- A changeset azonosítója egyedi és leíró (`id: habit-001-create-table`), szerzővel. Lefutott changesetet nem módosítunk, javítást új changesettel adunk ki.
- A Liquibase beépített változástípusait használjuk (`createTable`, `addColumn`, `createIndex`, `addUniqueConstraint`, `loadData` stb.). Nyers `sql` változást csak akkor, ha nincs rá megfelelő típus, és ilyenkor kézi `rollback` blokkot is írunk.
- Kezdő- és tesztadatok `context`-tel jelölve (pl. `context: dev,test`), így élesbe nem kerülnek.
- A Liquibase az alkalmazás indulásakor fut (Spring Boot integráció), és a Testcontainers tesztek is ugyanezt a changelogot futtatják.

## Következmények

Előnyök:

- A séma minden környezetben ugyanabból a forrásból épül, a migrációk tesztelve vannak az integrációs tesztekben.
- A YAML changesetek adatbázis-függetlenek és strukturáltak: a Liquibase a legtöbb változáshoz automatikusan rollbacket generál, és előfeltételekkel biztonságossá tehetők.
- A modulonkénti mappák a szétbontáskor egy az egyben átvihetők az új szolgáltatás saját changelogjába.
- A `context`-ek tisztán elválasztják a teszt- és fejlesztési adatokat az éles sémától.

Hátrányok és kockázatok:

- A YAML bőbeszédűbb, mint a nyers SQL, és a PostgreSQL-specifikus lehetőségeket (pl. részleges index, `jsonb` operátorok) csak `sql` változással lehet kifejezni.
- A generált SQL-t érdemes ellenőrizni (`liquibase updateSQL` vagy a Maven plugin), mert nem látszik közvetlenül a forrásban.
- A Liquibase szigorúan ellenőrzi a lefutott changesetek checksumját: egy már lefutott changeset utólagos módosítása indulási hibát okoz. Ez szándékos, de figyelmet igényel.
