package hu.ftec.habits.tracking;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * A Napló lekérdezése: előre megadott időszak ({@link EntryRange}) vagy egyedi időszak ({@code from}–{@code to}).
 *
 * @param range          előre megadott időszak; csak akkor számít, ha nincs egyedi időszak. Ha egyik sincs
 *                       megadva, {@link EntryRange#WEEK}
 * @param from           az egyedi időszak első napja; csak a {@code to}-val együtt adható meg
 * @param to             az egyedi időszak utolsó napja; csak a {@code from}-mal együtt adható meg
 * @param habitId        csak ennek a szokásnak a sorai; {@code null} = minden szokás
 * @param includeDeleted {@code true} esetén a törölt (soft delete) bejegyzések is látszanak
 */
public record JournalQuery(EntryRange range, LocalDate from, LocalDate to, UUID habitId, boolean includeDeleted) {

    /** Az egyedi időszak leghosszabb megengedett hossza napokban (egy év, szökőévvel). */
    public static final int MAX_DAYS = 366;

    public JournalQuery {
        range = range == null ? EntryRange.WEEK : range;
        if ((from == null) != (to == null)) {
            throw new IllegalArgumentException("from and to must be given together");
        }
        if (from != null) {
            if (to.isBefore(from)) {
                throw new IllegalArgumentException("to (%s) is before from (%s)".formatted(to, from));
            }
            if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
                throw new IllegalArgumentException("period is longer than %d days".formatted(MAX_DAYS));
            }
        }
    }

    /**
     * @return lekérdezés az adott időszakra, minden szokásra, a törölt sorok nélkül
     */
    public static JournalQuery of(EntryRange range) {
        return new JournalQuery(range, null, null, null, false);
    }

    /**
     * @return {@code true}, ha egyedi időszak van megadva
     */
    public boolean customPeriod() {
        return from != null;
    }
}
