package hu.ftec.habits.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * A keresett erőforrás nem létezik, vagy nem a bejelentkezett felhasználóé.
 * <p>
 * A két esetet szándékosan nem különböztetjük meg, így idegen ID-ról sem derül ki, hogy létezik-e.
 * HTTP-n 404-re fordul. A ProblemDetail választ a közös hibakezelő adja majd (18. lépés).
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, Object id) {
        super("%s not found: %s".formatted(resource, id));
    }
}
