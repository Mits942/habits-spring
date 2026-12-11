package hu.ftec.habits.user.internal;

import java.time.ZoneId;
import java.util.UUID;

import hu.ftec.habits.user.UserApi;
import org.springframework.stereotype.Service;

/**
 * IDEIGLENES megvalósítás, amíg nincs {@code app_user} tábla: minden felhasználónak az
 * alapértelmezett időzónát ({@code Europe/Budapest}) adja. A user modul elkészítésekor a
 * {@code UserService} váltja ki, ez az osztály akkor törlendő.
 */
@Service
class DefaultTimeZoneUserApi implements UserApi {

    static final ZoneId DEFAULT_TIME_ZONE = ZoneId.of("Europe/Budapest");

    @Override
    public ZoneId getTimeZone(UUID userId) {
        return DEFAULT_TIME_ZONE;
    }
}
