package hu.ftec.habits.habit.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.TestcontainersConfiguration;
import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitRequest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

/**
 * A {@link HabitRepository} és a {@code habit} tábla leképezése valódi PostgreSQL-lel (Testcontainers).
 * A Liquibase changeset itt fut le, a Hibernate pedig {@code ddl-auto: validate} módban ellenőrzi a sémát.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class HabitRepositoryTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    @Autowired
    private HabitRepository habitRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndLoadsAllFields() {
        var request = new HabitRequest("Úszás", "Reggel az uszodában", "swim", "#4CAF50", GoalType.MINIMUM, "m",
                new BigDecimal("1500.50"), Frequency.ADOTT_NAPOKON, null, Set.of(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalDate.of(2026, 12, 1));
        Habit saved = habitRepository.save(new Habit(USER_ID, request, request.startDate(), NOW));
        entityManager.flush();
        entityManager.clear();

        Habit loaded = habitRepository.findByIdAndUserId(saved.getId(), USER_ID).orElseThrow();

        assertThat(loaded.isNew()).isFalse();
        assertThat(loaded.getName()).isEqualTo("Úszás");
        assertThat(loaded.getColor()).isEqualTo("#4CAF50");
        assertThat(loaded.getGoalType()).isEqualTo(GoalType.MINIMUM);
        assertThat(loaded.getTargetValue()).isEqualByComparingTo("1500.50");
        assertThat(loaded.getDaysOfWeek()).containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
        assertThat(loaded.getStartDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(loaded.getCreatedAt()).isEqualTo(NOW);
        assertThat(loaded.isActive()).isTrue();
    }

    @Test
    void otherUsersHabitIsNotFound() {
        Habit saved = habitRepository.save(new Habit(USER_ID, yesNo("Meditáció"), LocalDate.of(2026, 12, 1), NOW));
        entityManager.flush();

        assertThat(habitRepository.findByIdAndUserId(saved.getId(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void findsHabitsByStatusOrderedByName() {
        Habit archived = new Habit(USER_ID, yesNo("Dohányzás"), LocalDate.of(2026, 12, 1), NOW);
        archived.archive(LocalDate.of(2026, 12, 10), NOW);
        habitRepository.save(new Habit(USER_ID, yesNo("Olvasás"), LocalDate.of(2026, 12, 1), NOW));
        habitRepository.save(new Habit(USER_ID, yesNo("Futás"), LocalDate.of(2026, 12, 1), NOW));
        habitRepository.save(archived);
        habitRepository.save(new Habit(UUID.randomUUID(), yesNo("Idegen"), LocalDate.of(2026, 12, 1), NOW));
        entityManager.flush();

        assertThat(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, true))
                .extracting(Habit::getName).containsExactly("Futás", "Olvasás");
        assertThat(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, false))
                .extracting(Habit::getName).containsExactly("Dohányzás");
        assertThat(habitRepository.findByUserIdOrderByNameAsc(USER_ID)).hasSize(3);
    }

    private static HabitRequest yesNo(String name) {
        return new HabitRequest(name, null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null,
                null);
    }
}
