package hu.ftec.habits.habit.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitRequest;
import org.junit.jupiter.api.Test;

/**
 * A {@link Habit} entitás szabályai: a típusfüggő mezők rendbetétele, archiválás, visszaállítás.
 */
class HabitTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-12T10:00:00Z");

    @Test
    void newHabitIsActiveAndNew() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);

        assertThat(habit.getId()).isNotNull();
        assertThat(habit.isNew()).isTrue();
        assertThat(habit.isActive()).isTrue();
        assertThat(habit.getEndDate()).isNull();
        assertThat(habit.getStartDate()).isEqualTo(START);
        assertThat(habit.getCreatedAt()).isEqualTo(NOW);
        assertThat(habit.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void yesNoHabitGetsTargetValueOneAndNoUnit() {
        var request = new HabitRequest("Meditáció", null, null, null, GoalType.IGEN_NEM, "perc",
                new BigDecimal("20"), Frequency.NAPI, null, null, null);

        Habit habit = new Habit(USER_ID, request, START, NOW);

        assertThat(habit.getUnit()).isNull();
        assertThat(habit.getTargetValue()).isEqualTo(BigDecimal.ONE);
    }

    @Test
    void quantitativeHabitKeepsUnitAndTargetValue() {
        var request = new HabitRequest(" Futás ", " ", "", null, GoalType.MINIMUM, " km ", new BigDecimal("5.5"),
                Frequency.NAPI, null, null, null);

        Habit habit = new Habit(USER_ID, request, START, NOW);

        assertThat(habit.getName()).isEqualTo("Futás");
        assertThat(habit.getDescription()).isNull();
        assertThat(habit.getIcon()).isNull();
        assertThat(habit.getUnit()).isEqualTo("km");
        assertThat(habit.getTargetValue()).isEqualByComparingTo("5.5");
    }

    @Test
    void dailyHabitDropsWeeklyFields() {
        var request = new HabitRequest("Olvasás", null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI,
                3, Set.of(DayOfWeek.MONDAY), null);

        Habit habit = new Habit(USER_ID, request, START, NOW);

        assertThat(habit.getTargetPerPeriod()).isNull();
        assertThat(habit.getDaysOfWeek()).isEmpty();
    }

    @Test
    void weeklyHabitKeepsTargetPerPeriodOnly() {
        var request = new HabitRequest("Edzés", null, null, null, GoalType.IGEN_NEM, null, null, Frequency.HETI_N,
                3, Set.of(DayOfWeek.MONDAY), null);

        Habit habit = new Habit(USER_ID, request, START, NOW);

        assertThat(habit.getTargetPerPeriod()).isEqualTo(3);
        assertThat(habit.getDaysOfWeek()).isEmpty();
    }

    @Test
    void specificDaysHabitKeepsDaysOnly() {
        var request = new HabitRequest("Úszás", null, null, null, GoalType.IGEN_NEM, null, null,
                Frequency.ADOTT_NAPOKON, 3, Set.of(DayOfWeek.MONDAY, DayOfWeek.SUNDAY), null);

        Habit habit = new Habit(USER_ID, request, START, NOW);

        assertThat(habit.getTargetPerPeriod()).isNull();
        assertThat(habit.getDaysOfWeek()).containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.SUNDAY);
    }

    @Test
    void daysOfWeekMaskUsesMondayAsLowestBit() {
        assertThat(Habit.toMask(Set.of(DayOfWeek.MONDAY))).isEqualTo(1);
        assertThat(Habit.toMask(Set.of(DayOfWeek.WEDNESDAY))).isEqualTo(4);
        assertThat(Habit.toMask(Set.of(DayOfWeek.SUNDAY))).isEqualTo(64);
        assertThat(Habit.toMask(EnumSet.allOf(DayOfWeek.class))).isEqualTo(127);
        assertThat(Habit.fromMask(65)).containsExactlyInAnyOrder(DayOfWeek.MONDAY, DayOfWeek.SUNDAY);
        assertThat(Habit.fromMask(null)).isEmpty();
    }

    @Test
    void archiveSetsEndDateToToday() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);
        LocalDate today = LocalDate.of(2026, 12, 11);

        boolean changed = habit.archive(today, LATER);

        assertThat(changed).isTrue();
        assertThat(habit.isActive()).isFalse();
        assertThat(habit.getEndDate()).isEqualTo(today);
        assertThat(habit.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void archivingFutureHabitSetsEndDateToStartDate() {
        LocalDate futureStart = LocalDate.of(2027, 1, 1);
        Habit habit = new Habit(USER_ID, yesNoDaily(), futureStart, NOW);

        habit.archive(LocalDate.of(2026, 12, 11), LATER);

        assertThat(habit.getEndDate()).isEqualTo(futureStart);
    }

    @Test
    void archivingArchivedHabitChangesNothing() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);
        habit.archive(LocalDate.of(2026, 12, 11), NOW);

        boolean changed = habit.archive(LocalDate.of(2026, 12, 20), LATER);

        assertThat(changed).isFalse();
        assertThat(habit.getEndDate()).isEqualTo(LocalDate.of(2026, 12, 11));
        assertThat(habit.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void restoreClearsEndDate() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);
        habit.archive(LocalDate.of(2026, 12, 11), NOW);

        boolean changed = habit.restore(LATER);

        assertThat(changed).isTrue();
        assertThat(habit.isActive()).isTrue();
        assertThat(habit.getEndDate()).isNull();
        assertThat(habit.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void restoringActiveHabitChangesNothing() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);

        assertThat(habit.restore(LATER)).isFalse();
        assertThat(habit.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void updateChangesDataButKeepsIdentityAndStatus() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);
        UUID id = habit.getId();
        var request = new HabitRequest("Futás", null, null, "#4CAF50", GoalType.MINIMUM, "km", new BigDecimal("3"),
                Frequency.NAPI, null, null, null);

        habit.update(request, START, LATER);

        assertThat(habit.getId()).isEqualTo(id);
        assertThat(habit.getUserId()).isEqualTo(USER_ID);
        assertThat(habit.getCreatedAt()).isEqualTo(NOW);
        assertThat(habit.getUpdatedAt()).isEqualTo(LATER);
        assertThat(habit.getName()).isEqualTo("Futás");
        assertThat(habit.getColor()).isEqualTo("#4CAF50");
        assertThat(habit.getGoalType()).isEqualTo(GoalType.MINIMUM);
        assertThat(habit.isActive()).isTrue();
    }

    @Test
    void updatingStartDateAfterEndDateMovesEndDate() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);
        habit.archive(LocalDate.of(2026, 12, 5), NOW);
        LocalDate newStart = LocalDate.of(2026, 12, 8);

        habit.update(yesNoDaily(), newStart, LATER);

        assertThat(habit.getEndDate()).isEqualTo(newStart);
        assertThat(habit.isActive()).isFalse();
    }

    @Test
    void loadedHabitIsNotNew() {
        Habit habit = new Habit(USER_ID, yesNoDaily(), START, NOW);

        habit.markNotNew();

        assertThat(habit.isNew()).isFalse();
    }

    private static HabitRequest yesNoDaily() {
        return new HabitRequest("Meditáció", null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI, null,
                null, null);
    }
}
