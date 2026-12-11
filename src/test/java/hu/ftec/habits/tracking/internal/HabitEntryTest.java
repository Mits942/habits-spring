package hu.ftec.habits.tracking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/**
 * A {@link HabitEntry} entitás módosító metódusai, adatbázis nélkül.
 */
class HabitEntryTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID HABIT_ID = UUID.randomUUID();
    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);
    private static final Instant CREATED = Instant.parse("2026-12-10T08:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-11T09:00:00Z");

    @Test
    void newEntryIsNewAndNotDeleted() {
        HabitEntry entry = newEntry();

        assertThat(entry.getId()).isNotNull();
        assertThat(entry.isNew()).isTrue();
        assertThat(entry.isDeleted()).isFalse();
        assertThat(entry.getUserId()).isEqualTo(USER_ID);
        assertThat(entry.getHabitId()).isEqualTo(HABIT_ID);
        assertThat(entry.getDate()).isEqualTo(DATE);
        assertThat(entry.getValue()).isEqualByComparingTo("5");
        assertThat(entry.getNote()).isEqualTo("reggel");
        assertThat(entry.getCreatedAt()).isEqualTo(CREATED);
        assertThat(entry.getUpdatedAt()).isEqualTo(CREATED);
        assertThat(entry.getDeletedAt()).isNull();
    }

    @Test
    void updateChangesDateValueNoteAndUpdatedAt() {
        HabitEntry entry = newEntry();

        entry.update(DATE.minusDays(1), new BigDecimal("7.5"), null, LATER);

        assertThat(entry.getDate()).isEqualTo(DATE.minusDays(1));
        assertThat(entry.getValue()).isEqualByComparingTo("7.5");
        assertThat(entry.getNote()).isNull();
        assertThat(entry.getUpdatedAt()).isEqualTo(LATER);
        assertThat(entry.getCreatedAt()).isEqualTo(CREATED);
    }

    @Test
    void deleteSetsDeletedAt() {
        HabitEntry entry = newEntry();

        boolean changed = entry.delete(LATER);

        assertThat(changed).isTrue();
        assertThat(entry.isDeleted()).isTrue();
        assertThat(entry.getDeletedAt()).isEqualTo(LATER);
        assertThat(entry.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void deletingDeletedEntryChangesNothing() {
        HabitEntry entry = newEntry();
        entry.delete(LATER);

        boolean changed = entry.delete(LATER.plusSeconds(60));

        assertThat(changed).isFalse();
        assertThat(entry.getDeletedAt()).isEqualTo(LATER);
    }

    @Test
    void restoreClearsDeletedAt() {
        HabitEntry entry = newEntry();
        entry.delete(LATER);

        boolean changed = entry.restore(LATER.plusSeconds(60));

        assertThat(changed).isTrue();
        assertThat(entry.isDeleted()).isFalse();
        assertThat(entry.getDeletedAt()).isNull();
        assertThat(entry.getUpdatedAt()).isEqualTo(LATER.plusSeconds(60));
    }

    @Test
    void restoringNotDeletedEntryChangesNothing() {
        HabitEntry entry = newEntry();

        boolean changed = entry.restore(LATER);

        assertThat(changed).isFalse();
        assertThat(entry.getUpdatedAt()).isEqualTo(CREATED);
    }

    @Test
    void deletedEntryCannotBeUpdated() {
        HabitEntry entry = newEntry();
        entry.delete(LATER);

        assertThatThrownBy(() -> entry.update(DATE, BigDecimal.ONE, null, LATER))
                .isInstanceOf(IllegalStateException.class);
    }

    private static HabitEntry newEntry() {
        return new HabitEntry(USER_ID, HABIT_ID, DATE, new BigDecimal("5"), "reggel", CREATED);
    }
}
