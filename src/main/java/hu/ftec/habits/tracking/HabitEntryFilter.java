package hu.ftec.habits.tracking;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * A bejelentkezett felhasználó teljesítéseinek szűrése (Ma / Hét / Hónap / Napló).
 *
 * @param from           az időszak első napja (benne van)
 * @param to             az időszak utolsó napja (benne van)
 * @param habitId        csak ennek a szokásnak a bejegyzései; {@code null} = minden szokás
 * @param includeDeleted {@code true} esetén a törölt (soft delete) sorok is benne vannak
 */
public record HabitEntryFilter(LocalDate from, LocalDate to, UUID habitId, boolean includeDeleted) {

    public HabitEntryFilter {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to (%s) is before from (%s)".formatted(to, from));
        }
    }

    /**
     * @return szűrő az időszak összes nem törölt bejegyzésére
     */
    public static HabitEntryFilter between(LocalDate from, LocalDate to) {
        return new HabitEntryFilter(from, to, null, false);
    }
}
