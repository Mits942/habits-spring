package hu.ftec.habits.tracking.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * A {@link HabitEntryRepository} és a {@code habit_entry} tábla leképezése valódi PostgreSQL-lel (Testcontainers).
 * A Liquibase changeset itt fut le, a Hibernate pedig {@code ddl-auto: validate} módban ellenőrzi a sémát.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class HabitEntryRepositoryTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID OTHER_USER_ID = UUID.randomUUID();
    private static final UUID HABIT_ID = UUID.randomUUID();
    private static final UUID OTHER_HABIT_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired
    private HabitEntryRepository entryRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndLoadsAllFields() {
        HabitEntry saved = save(USER_ID, HABIT_ID, DAY, "8000.50", NOW);
        saved.delete(NOW.plusSeconds(60));
        entityManager.flush();
        entityManager.clear();

        HabitEntry loaded = entryRepository.findByIdAndUserId(saved.getId(), USER_ID).orElseThrow();

        assertThat(loaded.isNew()).isFalse();
        assertThat(loaded.getHabitId()).isEqualTo(HABIT_ID);
        assertThat(loaded.getDate()).isEqualTo(DAY);
        assertThat(loaded.getValue()).isEqualByComparingTo("8000.50");
        assertThat(loaded.getNote()).isEqualTo("megjegyzés");
        assertThat(loaded.getCreatedAt()).isEqualTo(NOW);
        assertThat(loaded.getDeletedAt()).isEqualTo(NOW.plusSeconds(60));
    }

    @Test
    void foreignEntryIsNotFound() {
        HabitEntry saved = save(OTHER_USER_ID, HABIT_ID, DAY, "1", NOW);

        assertThat(entryRepository.findByIdAndUserId(saved.getId(), USER_ID)).isEmpty();
    }

    @Test
    void findActiveEntriesFiltersByUserHabitPeriodAndDeletedState() {
        HabitEntry second = save(USER_ID, HABIT_ID, DAY, "2", NOW.plusSeconds(10));
        HabitEntry first = save(USER_ID, HABIT_ID, DAY, "1", NOW);
        HabitEntry previousDay = save(USER_ID, HABIT_ID, DAY.minusDays(1), "3", NOW);
        save(USER_ID, HABIT_ID, DAY.minusDays(2), "9", NOW);
        save(USER_ID, OTHER_HABIT_ID, DAY, "9", NOW);
        save(OTHER_USER_ID, HABIT_ID, DAY, "9", NOW);
        save(USER_ID, HABIT_ID, DAY, "9", NOW).delete(NOW);
        entityManager.flush();

        List<HabitEntry> result = entryRepository.findActiveEntries(USER_ID, Set.of(HABIT_ID), DAY.minusDays(1), DAY);

        assertThat(result).extracting(HabitEntry::getId)
                .containsExactly(previousDay.getId(), first.getId(), second.getId());
    }

    @Test
    void findAllEntriesReturnsDeletedTooNewestDayFirst() {
        HabitEntry older = save(USER_ID, HABIT_ID, DAY.minusDays(1), "1", NOW);
        HabitEntry deleted = save(USER_ID, OTHER_HABIT_ID, DAY, "1", NOW);
        deleted.delete(NOW);
        save(OTHER_USER_ID, HABIT_ID, DAY, "1", NOW);
        entityManager.flush();

        List<HabitEntry> result = entryRepository.findAllEntries(USER_ID, DAY.minusDays(1), DAY);

        assertThat(result).extracting(HabitEntry::getId).containsExactly(deleted.getId(), older.getId());
    }

    private HabitEntry save(UUID userId, UUID habitId, LocalDate date, String value, Instant createdAt) {
        return entryRepository.save(
                new HabitEntry(userId, habitId, date, new BigDecimal(value), "megjegyzés", createdAt));
    }
}
