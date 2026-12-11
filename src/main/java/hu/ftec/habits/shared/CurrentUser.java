package hu.ftec.habits.shared;

import java.util.UUID;

/**
 * A bejelentkezett felhasználó azonosítója.
 * <p>
 * A modulok ezen keresztül kérdezik le, kinek a nevében fut a kérés, így nem függnek közvetlenül
 * a Spring Security contexttől, és a tesztekben könnyen helyettesíthető.
 */
public interface CurrentUser {

    /**
     * @return a bejelentkezett felhasználó ID-ja
     */
    UUID id();
}
