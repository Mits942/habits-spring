package hu.ftec.habits.tracking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Új teljesítés rögzítése.
 * <p>
 * Itt csak a mezőnkénti szabályok vannak. A más adattól függő szabályokat (a dátum nem lehet jövőbeli a
 * felhasználó időzónája szerint, és nem lehet a szokás kezdete előtt; archivált szokáshoz nem lehet rögzíteni;
 * {@code IGEN_NEM} szokásnál csak 0 vagy 1 lehet az érték) a szolgáltatás ellenőrzi.
 * A {@code @PastOrPresent} azért nincs a dátumon, mert az a szerver órája szerint döntene, nem a felhasználó
 * időzónája szerint.
 *
 * @param date ha nincs megadva, a felhasználó szerinti „ma”
 * @param note üres szöveg = nincs megjegyzés
 */
public record HabitEntryRequest(
        @NotNull(message = "{entry.habitId.notNull}")
        UUID habitId,

        LocalDate date,

        @NotNull(message = "{entry.value.notNull}")
        @PositiveOrZero(message = "{entry.value.positiveOrZero}")
        @Digits(integer = 8, fraction = 2, message = "{entry.value.digits}")
        BigDecimal value,

        @Size(max = 500, message = "{entry.note.size}")
        String note
) {

    public HabitEntryRequest {
        note = HabitEntryUpdateRequest.blankToNull(note);
    }
}
