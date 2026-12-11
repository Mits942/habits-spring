package hu.ftec.habits.shared;

/**
 * A keresett erőforrás nem létezik, vagy nem a bejelentkezett felhasználóé.
 * <p>
 * A két esetet szándékosan nem különböztetjük meg, így idegen ID-ról sem derül ki, hogy létezik-e.
 * REST-en 404-re fordul (a közös hibakezelő a 18. lépésben készül el).
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, Object id) {
        super("%s not found: %s".formatted(resource, id));
    }
}
