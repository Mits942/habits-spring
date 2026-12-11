package hu.ftec.habits.user;

import java.time.ZoneId;
import java.util.UUID;

/**
 * A user modul publikus API-ja más modulok számára.
 * <p>
 * Egyelőre csak az időzóna lekérdezése van benne, mert a habit modulnak ez kell a „ma” kiszámításához.
 * A többi metódus (getCurrentUser, getUser, findActiveUsers) a user modul elkészítésekor kerül ide.
 */
public interface UserApi {

    /**
     * @param userId a felhasználó ID-ja
     * @return a felhasználó időzónája, ebből számoljuk a „ma”-t
     */
    ZoneId getTimeZone(UUID userId);
}
