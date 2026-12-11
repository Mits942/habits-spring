package hu.ftec.habits.shared;

import java.util.UUID;

import org.springframework.stereotype.Component;

/**
 * IDEIGLENES megvalósítás: mindig ugyanazt a fejlesztői felhasználót adja vissza.
 * <p>
 * A Spring Security bevezetésekor (4. fázis, 24. lépés) a Security contextből olvasó
 * megvalósítás váltja ki, ez az osztály akkor törlendő.
 */
@Component
class DevCurrentUser implements CurrentUser {

    /** A fejlesztői felhasználó rögzített ID-ja (a user modul tesztfelhasználója is ezt kapja majd). */
    static final UUID DEV_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public UUID id() {
        return DEV_USER_ID;
    }
}
