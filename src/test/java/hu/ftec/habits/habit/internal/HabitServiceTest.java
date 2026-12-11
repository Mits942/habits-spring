package hu.ftec.habits.habit.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitChangedEvent;
import hu.ftec.habits.habit.HabitChangedEvent.ChangeType;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitRequest;
import hu.ftec.habits.habit.HabitStatus;
import hu.ftec.habits.shared.CurrentUser;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.user.UserApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * A {@link HabitService} unit tesztjei, Spring context nélkül.
 * <p>
 * Az óra 2026-12-10 23:30 UTC-n áll, ami budapesti idő szerint már 2026-12-11: így látszik, hogy a „ma”
 * a felhasználó időzónája szerint számolódik.
 */
@ExtendWith(MockitoExtension.class)
class HabitServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final ZoneId BUDAPEST = ZoneId.of("Europe/Budapest");
    private static final Instant NOW = Instant.parse("2026-12-10T23:30:00Z");
    private static final LocalDate TODAY_IN_BUDAPEST = LocalDate.of(2026, 12, 11);

    @Mock
    private HabitRepository habitRepository;
    @Mock
    private CurrentUser currentUser;
    @Mock
    private UserApi userApi;
    @Mock
    private ApplicationEventPublisher events;

    private HabitService habitService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        habitService = new HabitService(habitRepository, currentUser, userApi, clock, events);
        lenient().when(currentUser.id()).thenReturn(USER_ID);
        lenient().when(userApi.getTimeZone(USER_ID)).thenReturn(BUDAPEST);
    }

    @Nested
    class GetHabit {

        @Test
        void returnsOwnHabit() {
            Habit habit = existingHabit("Futás");
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.getHabit(habit.getId());

            assertThat(dto.id()).isEqualTo(habit.getId());
            assertThat(dto.name()).isEqualTo("Futás");
            assertThat(dto.userId()).isEqualTo(USER_ID);
        }

        @Test
        void foreignOrMissingHabitIsNotFound() {
            UUID habitId = UUID.randomUUID();
            when(habitRepository.findByIdAndUserId(habitId, USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> habitService.getHabit(habitId)).isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class CreateHabit {

        @BeforeEach
        void saveReturnsArgument() {
            when(habitRepository.save(any(Habit.class))).thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void createsActiveHabitForCurrentUser() {
            HabitDto dto = habitService.createHabit(request("Futás", null));

            assertThat(dto.id()).isNotNull();
            assertThat(dto.userId()).isEqualTo(USER_ID);
            assertThat(dto.active()).isTrue();
            assertThat(dto.createdAt()).isEqualTo(NOW);
            assertThat(dto.targetValue()).isEqualTo(BigDecimal.ONE);
        }

        @Test
        void startDateDefaultsToTodayInUsersTimeZone() {
            HabitDto dto = habitService.createHabit(request("Futás", null));

            assertThat(dto.startDate()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void keepsGivenStartDate() {
            LocalDate start = LocalDate.of(2026, 11, 1);

            HabitDto dto = habitService.createHabit(request("Futás", start));

            assertThat(dto.startDate()).isEqualTo(start);
        }

        @Test
        void publishesCreatedEvent() {
            HabitDto dto = habitService.createHabit(request("Futás", null));

            HabitChangedEvent event = publishedEvent();
            assertThat(event.habitId()).isEqualTo(dto.id());
            assertThat(event.userId()).isEqualTo(USER_ID);
            assertThat(event.changeType()).isEqualTo(ChangeType.CREATED);
            assertThat(event.eventId()).isNotNull();
            assertThat(event.occurredAt()).isEqualTo(NOW);
        }
    }

    @Nested
    class UpdateHabit {

        @Test
        void updatesOwnHabitAndPublishesEvent() {
            Habit habit = existingHabit("Futás");
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.updateHabit(habit.getId(), request("Kocogás", null));

            assertThat(dto.name()).isEqualTo("Kocogás");
            assertThat(dto.updatedAt()).isEqualTo(NOW);
            assertThat(publishedEvent().changeType()).isEqualTo(ChangeType.UPDATED);
        }

        @Test
        void keepsStartDateWhenNotGiven() {
            Habit habit = existingHabit("Futás");
            LocalDate originalStart = habit.getStartDate();
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.updateHabit(habit.getId(), request("Futás", null));

            assertThat(dto.startDate()).isEqualTo(originalStart);
        }

        @Test
        void foreignHabitIsNotFoundAndNoEventIsPublished() {
            UUID habitId = UUID.randomUUID();
            when(habitRepository.findByIdAndUserId(habitId, USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> habitService.updateHabit(habitId, request("Futás", null)))
                    .isInstanceOf(NotFoundException.class);
            verify(events, never()).publishEvent(any(Object.class));
        }
    }

    @Nested
    class ArchiveAndRestore {

        @Test
        void archiveSetsEndDateToTodayInUsersTimeZone() {
            Habit habit = existingHabit("Futás");
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.archiveHabit(habit.getId());

            assertThat(dto.active()).isFalse();
            assertThat(dto.endDate()).isEqualTo(TODAY_IN_BUDAPEST);
            assertThat(publishedEvent().changeType()).isEqualTo(ChangeType.ARCHIVED);
        }

        @Test
        void archivingArchivedHabitPublishesNoEvent() {
            Habit habit = existingHabit("Futás");
            habit.archive(LocalDate.of(2026, 12, 5), NOW);
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.archiveHabit(habit.getId());

            assertThat(dto.endDate()).isEqualTo(LocalDate.of(2026, 12, 5));
            verify(events, never()).publishEvent(any(Object.class));
        }

        @Test
        void restoreClearsEndDateAndPublishesEvent() {
            Habit habit = existingHabit("Futás");
            habit.archive(LocalDate.of(2026, 12, 5), NOW);
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            HabitDto dto = habitService.restoreHabit(habit.getId());

            assertThat(dto.active()).isTrue();
            assertThat(dto.endDate()).isNull();
            assertThat(publishedEvent().changeType()).isEqualTo(ChangeType.RESTORED);
        }

        @Test
        void restoringActiveHabitPublishesNoEvent() {
            Habit habit = existingHabit("Futás");
            when(habitRepository.findByIdAndUserId(habit.getId(), USER_ID)).thenReturn(Optional.of(habit));

            habitService.restoreHabit(habit.getId());

            verify(events, never()).publishEvent(any(Object.class));
        }
    }

    @Nested
    class FindHabits {

        @Test
        void activeFilterQueriesActiveHabits() {
            when(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, true))
                    .thenReturn(List.of(existingHabit("Futás")));

            List<HabitDto> result = habitService.findHabits(HabitFilter.activeHabits());

            assertThat(result).extracting(HabitDto::name).containsExactly("Futás");
        }

        @Test
        void archivedFilterQueriesArchivedHabits() {
            when(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, false))
                    .thenReturn(List.of(existingHabit("Régi")));

            List<HabitDto> result = habitService.findHabits(new HabitFilter(HabitStatus.ARCHIVED, null, null));

            assertThat(result).extracting(HabitDto::name).containsExactly("Régi");
        }

        @Test
        void allFilterQueriesEveryHabit() {
            when(habitRepository.findByUserIdOrderByNameAsc(USER_ID))
                    .thenReturn(List.of(existingHabit("Futás"), existingHabit("Régi")));

            List<HabitDto> result = habitService.findHabits(new HabitFilter(HabitStatus.ALL, null, null));

            assertThat(result).hasSize(2);
        }

        @Test
        void filtersByNameIgnoringCase() {
            when(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, true))
                    .thenReturn(List.of(existingHabit("Esti futás"), existingHabit("Olvasás")));

            List<HabitDto> result = habitService.findHabits(new HabitFilter(null, " FUT ", null));

            assertThat(result).extracting(HabitDto::name).containsExactly("Esti futás");
        }

        @Test
        void filtersByGoalType() {
            Habit running = new Habit(USER_ID, new HabitRequest("Futás", null, null, null, GoalType.MINIMUM, "km",
                    new BigDecimal("5"), Frequency.NAPI, null, null, null), LocalDate.of(2026, 12, 1), NOW);
            when(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, true))
                    .thenReturn(List.of(running, existingHabit("Meditáció")));

            List<HabitDto> result = habitService.findHabits(new HabitFilter(null, null, GoalType.MINIMUM));

            assertThat(result).extracting(HabitDto::name).containsExactly("Futás");
        }
    }

    @Nested
    class IsDue {

        // 2026-12-07 hétfő
        private final LocalDate monday = LocalDate.of(2026, 12, 7);

        @Test
        void dailyHabitIsDueEveryDay() {
            HabitDto habit = dto(Frequency.NAPI, Set.of(), monday.minusDays(1), null, true);

            assertThat(habitService.isDue(habit, monday)).isTrue();
            assertThat(habitService.isDue(habit, monday.plusDays(6))).isTrue();
        }

        @Test
        void habitIsNotDueBeforeStartDate() {
            HabitDto habit = dto(Frequency.NAPI, Set.of(), monday, null, true);

            assertThat(habitService.isDue(habit, monday.minusDays(1))).isFalse();
            assertThat(habitService.isDue(habit, monday)).isTrue();
        }

        @Test
        void archivedHabitIsNotDueToday() {
            HabitDto habit = dto(Frequency.NAPI, Set.of(), monday.minusDays(10), monday, false);

            assertThat(habitService.isDue(habit, monday)).isFalse();
        }

        @Test
        void habitIsNotDueAfterEndDate() {
            HabitDto habit = dto(Frequency.NAPI, Set.of(), monday.minusDays(10), monday, true);

            assertThat(habitService.isDue(habit, monday.plusDays(1))).isFalse();
        }

        @Test
        void weeklyHabitIsDueEveryDayOfWeek() {
            HabitDto habit = dto(Frequency.HETI_N, Set.of(), monday, null, true);

            assertThat(habitService.isDue(habit, monday.plusDays(3))).isTrue();
        }

        @Test
        void specificDaysHabitIsDueOnlyOnSelectedDays() {
            HabitDto habit = dto(Frequency.ADOTT_NAPOKON, Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
                    monday.minusDays(7), null, true);

            assertThat(habitService.isDue(habit, monday)).isTrue();
            assertThat(habitService.isDue(habit, monday.plusDays(1))).isFalse();
            assertThat(habitService.isDue(habit, monday.plusDays(3))).isTrue();
        }

        @Test
        void findDueHabitsReturnsOnlyHabitsDueOnDate() {
            Habit daily = existingHabit("Meditáció");
            Habit mondays = new Habit(USER_ID, new HabitRequest("Úszás", null, null, null, GoalType.IGEN_NEM, null,
                    null, Frequency.ADOTT_NAPOKON, null, Set.of(DayOfWeek.MONDAY), null), monday.minusDays(7), NOW);
            when(habitRepository.findByUserIdAndActiveOrderByNameAsc(USER_ID, true))
                    .thenReturn(List.of(daily, mondays));

            assertThat(habitService.findDueHabits(USER_ID, monday))
                    .extracting(HabitDto::name).containsExactly("Meditáció", "Úszás");
            assertThat(habitService.findDueHabits(USER_ID, monday.plusDays(1)))
                    .extracting(HabitDto::name).containsExactly("Meditáció");
        }

        private HabitDto dto(Frequency frequency, Set<DayOfWeek> days, LocalDate start, LocalDate end,
                boolean active) {
            return new HabitDto(UUID.randomUUID(), USER_ID, "Szokás", null, null, null, GoalType.IGEN_NEM, null,
                    BigDecimal.ONE, frequency, frequency == Frequency.HETI_N ? 3 : null, days, start, end, active,
                    NOW, NOW);
        }
    }

    private static HabitRequest request(String name, LocalDate startDate) {
        return new HabitRequest(name, null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null,
                startDate);
    }

    private static Habit existingHabit(String name) {
        Habit habit = new Habit(USER_ID, request(name, null), LocalDate.of(2026, 12, 1),
                Instant.parse("2026-12-01T08:00:00Z"));
        habit.markNotNew();
        return habit;
    }

    private HabitChangedEvent publishedEvent() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue()).isInstanceOf(HabitChangedEvent.class);
        return (HabitChangedEvent) captor.getValue();
    }
}
