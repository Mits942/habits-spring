# Architektúra döntési rekordok (ADR)

Ez a mappa az alkalmazás architektúráját érintő, nehezen visszafordítható döntéseket rögzíti Michael Nygard sablonja szerint (Cím, Állapot, Kontextus, Döntés, Következmények).

Szabályok:

- Egy fájl egy döntés, sorszámmal: `NNNN-rovid-cim.md`.
- Elfogadott ADR-t nem írunk át. Ha a döntés változik, új ADR készül, a régi állapota „Felváltva: ADR-NNNN” lesz.
- Ha egy ADR eltér a fejlesztési útmutatótól vagy az `architecture.md`-től, azokat is javítani kell.

| Sorszám | Cím | Állapot |
| --- | --- | --- |
| [0001](0001-modularis-monolit.md) | Moduláris monolit, későbbi microservice-ekre bontással | Elfogadva |
| [0002](0002-liquibase-yaml.md) | Adatbázis-migráció Liquibase-zel, YAML changelogokkal | Elfogadva |
| [0003](0003-maven.md) | Build eszköz: Maven | Elfogadva |
| [0004](0004-postgresql.md) | Adatbázis: PostgreSQL, felhőben menedzselt PostgreSQL szolgáltatás | Elfogadva |
