# ADR-0004: Adatbázis: PostgreSQL, felhőben menedzselt PostgreSQL szolgáltatás

**Dátum:** 2026-12-09

## Állapot

Elfogadva

## Kontextus

Az alkalmazás relációs adatokat kezel (felhasználók, szokások, teljesítések), amelyekhez tranzakciók, egyedi kulcsok és dátum szerinti lekérdezések kellenek. A riportok (arányok, összesítések, heatmap) dátumtartományokon és csoportosításokon alapulnak.

Szempontok:

- A fejlesztői, a teszt és az éles környezetben ugyanannak az adatbázismotornak kell futnia, különben a tesztek nem mutatják meg a valós viselkedést (pl. egy H2 in-memory adatbázis eltérő SQL dialektussal és típusokkal).
- Fejlesztéskor egyszerű, lokális, eldobható adatbázis kell, a tesztekhez automatikusan induló.
- Az éles üzemeltetésnél kis költségű, menedzselt (mentés, frissítés, monitorozás nélküli üzemeltetési teher) megoldás kell. Az üzemeltetési környezet még nem végleges.
- A microservice-ekre bontáskor szolgáltatásonként külön séma vagy adatbázis kell (ADR-0001).

## Döntés

Adatbázisként **PostgreSQL**-t használunk minden környezetben.

- **Fejlesztés:** PostgreSQL Docker konténerben (`docker-compose.yml`, névvel ellátott volume), a hozzáférési adatok `.env` fájlból, amely nem kerül a repóba.
- **Tesztek:** Testcontainers PostgreSQL `@ServiceConnection`-nel, ugyanazzal a fő verzióval, mint az éles környezet.
- **Éles, felhős üzemeltetés:** menedzselt PostgreSQL szolgáltatás. Elsődleges jelölt a **Supabase**, kizárólag PostgreSQL-ként használva (a Supabase Auth és a többi szolgáltatása nélkül, a hitelesítés a Spring Securityben marad). A végleges szolgáltatót az üzembe helyezéskor választjuk ki költség, elérhetőség, mentési lehetőségek és az alkalmazás futtatási helyéhez való közelség alapján; alternatívák pl. Neon, AWS RDS, Azure Database for PostgreSQL vagy a választott PaaS saját PostgreSQL szolgáltatása.
- Az alkalmazás csak szabványos PostgreSQL-t használ (JDBC, Liquibase), szolgáltatóspecifikus funkciót nem, így a szolgáltató konfigurációval cserélhető. A kapcsolati adatok környezeti változókból jönnek.

## Következmények

Előnyök:

- Érett, nyílt forráskódú, ingyenes adatbázis erős tranzakciókezeléssel, gazdag típusokkal (`uuid`, `timestamptz`, `jsonb`) és jó dátumfüggvényekkel a riportokhoz.
- Fejlesztés, teszt és éles környezet azonos motoron fut, a Liquibase migrációk mindenhol ugyanúgy viselkednek.
- Szinte minden felhőszolgáltató kínál menedzselt PostgreSQL-t, a szolgáltatóhoz kötöttség alacsony.
- Egy példányon belül több séma is használható, ami a microservice-ekre bontás első lépésének elég.

Hátrányok és kockázatok:

- Lokális fejlesztéshez és a tesztekhez Docker szükséges.
- A menedzselt szolgáltatások korlátai eltérnek: ingyenes csomagban korlátozott méret és kapcsolatszám, inaktivitás miatti szüneteltetés, kapcsolat-pooler használata (Supabase-nél pl. a session pooler címe ajánlott, mert a tranzakciós pooler nem támogatja a prepared statementeket). Ezt az üzembe helyezéskor ellenőrizni kell.
- A szolgáltatóváltás adatmigrációt igényel (`pg_dump` / `pg_restore`), ezt egy éles indulás előtt ki kell próbálni.
