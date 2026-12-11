package hu.ftec.habits.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Üzleti szabály sérült, amit a Bean Validation nem tud ellenőrizni, mert más adattól függ
 * (pl. a teljesítés dátuma nem lehet a szokás kezdete előtt, vagy jövőbeli a felhasználó időzónája szerint).
 * <p>
 * A kivétel üzenetkulcsot visz, a szöveg a {@code messages*.properties}-ből jön. MVC oldalon a controller a
 * {@link #field()} mezőhöz (vagy ha az {@code null}, az űrlap egészéhez) teszi a hibát; REST-en 400-ra fordul.
 * A ProblemDetail választ a közös hibakezelő adja majd (18. lépés).
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class BusinessRuleException extends RuntimeException {

    private final String field;
    private final String messageKey;

    /**
     * @param field      a hibás mező neve a request DTO-ban; {@code null}, ha nem egy mezőhöz tartozik
     * @param messageKey üzenetkulcs a {@code messages*.properties}-ben
     */
    public BusinessRuleException(String field, String messageKey) {
        super(field == null ? messageKey : "%s: %s".formatted(field, messageKey));
        this.field = field;
        this.messageKey = messageKey;
    }

    /**
     * @return a hibás mező neve, vagy {@code null}, ha a hiba az egész kérésre vonatkozik
     */
    public String field() {
        return field;
    }

    /**
     * @return az üzenet kulcsa a {@code messages*.properties}-ben
     */
    public String messageKey() {
        return messageKey;
    }
}
