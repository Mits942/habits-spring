package hu.ftec.habits.tracking;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Meglévő teljesítés módosítása (érték, dátum, megjegyzés). A szokás nem cserélhető: másik szokáshoz
 * új bejegyzés kell. A más adattól függő szabályokat a {@link HabitEntryRequest}-hez hasonlóan a szolgáltatás
 * ellenőrzi.
 *
 * @param date ha nincs megadva, a korábbi dátum marad
 * @param note üres szöveg = a megjegyzés törlése
 */
public record HabitEntryUpdateRequest(
        LocalDate date,

        @NotNull(message = "{entry.value.notNull}")
        @PositiveOrZero(message = "{entry.value.positiveOrZero}")
        @Digits(integer = 8, fraction = 2, message = "{entry.value.digits}")
        BigDecimal value,

        @Size(max = 500, message = "{entry.note.size}")
        String note
) {

    public HabitEntryUpdateRequest {
        note = blankToNull(note);
    }

    /** Az űrlap az üresen hagyott mezőt üres szövegként küldi: ez „nincs megadva”. */
    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
