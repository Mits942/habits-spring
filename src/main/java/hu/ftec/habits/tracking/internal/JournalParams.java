package hu.ftec.habits.tracking.internal;

import java.time.LocalDate;
import java.util.UUID;

import hu.ftec.habits.tracking.EntryRange;
import hu.ftec.habits.tracking.JournalQuery;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * A Napló szűrőjének kérésparaméterei ({@code range}, {@code from}, {@code to}, {@code habit}, {@code deleted}).
 * <p>
 * Az űrlapok rejtett mezőkben visszaküldik, így mentés vagy törlés után ugyanaz a szűrt lista jelenik meg.
 * A {@code habit} név szándékos: nem ütközik az űrlap {@code habitId} mezőjével. Ha csak a {@code from} vagy csak
 * a {@code to} van megadva, az egyedi időszak nem számít. A {@code deleted} hiányzó paraméternél {@code false}
 * (ezért {@code Boolean}: a primitív típus hiányzó paraméterrel nem kötődne).
 */
record JournalParams(EntryRange range, LocalDate from, LocalDate to, UUID habit, Boolean deleted) {

    JournalParams {
        deleted = Boolean.TRUE.equals(deleted);
        range = range == null ? EntryRange.WEEK : range;
        if (from == null || to == null || to.isBefore(from)) {
            from = null;
            to = null;
        }
    }

    JournalQuery toQuery() {
        return new JournalQuery(range, from, to, habit, deleted);
    }

    /**
     * A lekérdezés paraméterei URL-ben (a linkekhez és az átirányításhoz). Publikus, mert a Thymeleaf sablon hívja.
     *
     * @return pl. {@code ?range=WEEK&deleted=true}
     */
    public String toQueryString() {
        UriComponentsBuilder uri = UriComponentsBuilder.newInstance().queryParam("range", range);
        if (from != null) {
            uri.queryParam("from", from).queryParam("to", to);
        }
        if (habit != null) {
            uri.queryParam("habit", habit);
        }
        if (deleted) {
            uri.queryParam("deleted", true);
        }
        return uri.encode().build().toUriString();
    }

    /**
     * @return átirányítás a szűrt Naplóra, pl. {@code redirect:/journal?range=WEEK&deleted=true}
     */
    String redirectToList() {
        return "redirect:" + JournalController.PATH + toQueryString();
    }
}
