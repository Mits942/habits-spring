package hu.ftec.habits.tracking;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Egy teljesítés (bejegyzés) adatai a modulon kívülre (a {@code stats} modulnak és a controllereknek).
 *
 * @param date      a teljesítés napja (a felhasználó időzónája szerint)
 * @param value     a rögzített érték; {@code IGEN_NEM} szokásnál 1 = igen, 0 = nem
 * @param note      megjegyzés, vagy {@code null}, ha nincs
 * @param deletedAt a soft delete időpontja; {@code null}, ha a bejegyzés nincs törölve
 */
public record HabitEntryDto(
        UUID id,
        UUID userId,
        UUID habitId,
        LocalDate date,
        BigDecimal value,
        String note,
        Instant createdAt,
        Instant updatedAt,
        Instant deletedAt
) {

    /**
     * @return {@code true}, ha a bejegyzés törölt (soft delete)
     */
    public boolean deleted() {
        return deletedAt != null;
    }
}
