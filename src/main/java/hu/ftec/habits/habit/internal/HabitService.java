package hu.ftec.habits.habit.internal;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitChangedEvent;
import hu.ftec.habits.habit.HabitChangedEvent.ChangeType;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitRequest;
import hu.ftec.habits.shared.CurrentUser;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.user.UserApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A {@link HabitApi} megvalósítása. Minden változás után {@link HabitChangedEvent}-et publikál, ugyanabban a
 * tranzakcióban, így az esemény csak sikeres mentés után megy ki.
 */
@Service
@Transactional
class HabitService implements HabitApi {

    private static final Logger log = LoggerFactory.getLogger(HabitService.class);

    private final HabitRepository habitRepository;
    private final CurrentUser currentUser;
    private final UserApi userApi;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    HabitService(HabitRepository habitRepository, CurrentUser currentUser, UserApi userApi, Clock clock,
            ApplicationEventPublisher events) {
        this.habitRepository = habitRepository;
        this.currentUser = currentUser;
        this.userApi = userApi;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public HabitDto getHabit(UUID habitId) {
        return HabitMapper.toDto(findOwnHabit(habitId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HabitDto> findHabits(HabitFilter filter) {
        UUID userId = currentUser.id();
        List<Habit> habits = switch (filter.status()) {
            case ACTIVE -> habitRepository.findByUserIdAndActiveOrderByNameAsc(userId, true);
            case ARCHIVED -> habitRepository.findByUserIdAndActiveOrderByNameAsc(userId, false);
            case ALL -> habitRepository.findByUserIdOrderByNameAsc(userId);
        };
        // A név és a céltípus szerinti szűrés memóriában történik: egy felhasználónak kevés szokása van,
        // így ez egyszerűbb, mint a feltételes lekérdezés.
        String query = filter.query().toLowerCase(Locale.ROOT);
        return habits.stream()
                .filter(habit -> query.isEmpty() || habit.getName().toLowerCase(Locale.ROOT).contains(query))
                .filter(habit -> filter.goalType() == null || habit.getGoalType() == filter.goalType())
                .map(HabitMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HabitDto> findDueHabits(UUID userId, LocalDate date) {
        return habitRepository.findByUserIdAndActiveOrderByNameAsc(userId, true).stream()
                .map(HabitMapper::toDto)
                .filter(habit -> isDue(habit, date))
                .toList();
    }

    @Override
    public boolean isDue(HabitDto habit, LocalDate date) {
        if (!habit.active() || date.isBefore(habit.startDate())) {
            return false;
        }
        if (habit.endDate() != null && date.isAfter(habit.endDate())) {
            return false;
        }
        return switch (habit.frequency()) {
            case NAPI, HETI_N -> true;
            case ADOTT_NAPOKON -> habit.daysOfWeek().contains(date.getDayOfWeek());
        };
    }

    @Override
    public HabitDto createHabit(HabitRequest request) {
        UUID userId = currentUser.id();
        LocalDate startDate = request.startDate() != null ? request.startDate() : today(userId);
        Habit habit = habitRepository.save(new Habit(userId, request, startDate, clock.instant()));
        log.info("Habit {} created", habit.getId());
        publish(habit, ChangeType.CREATED);
        return HabitMapper.toDto(habit);
    }

    @Override
    public HabitDto updateHabit(UUID habitId, HabitRequest request) {
        Habit habit = findOwnHabit(habitId);
        LocalDate startDate = request.startDate() != null ? request.startDate() : habit.getStartDate();
        habit.update(request, startDate, clock.instant());
        log.info("Habit {} updated", habitId);
        publish(habit, ChangeType.UPDATED);
        return HabitMapper.toDto(habit);
    }

    @Override
    public HabitDto archiveHabit(UUID habitId) {
        Habit habit = findOwnHabit(habitId);
        if (habit.archive(today(habit.getUserId()), clock.instant())) {
            log.info("Habit {} archived", habitId);
            publish(habit, ChangeType.ARCHIVED);
        }
        return HabitMapper.toDto(habit);
    }

    @Override
    public HabitDto restoreHabit(UUID habitId) {
        Habit habit = findOwnHabit(habitId);
        if (habit.restore(clock.instant())) {
            log.info("Habit {} restored", habitId);
            publish(habit, ChangeType.RESTORED);
        }
        return HabitMapper.toDto(habit);
    }

    /** Csak a bejelentkezett felhasználó szokását adja vissza; idegen ID-ra ugyanúgy NotFound, mint nem létezőre. */
    private Habit findOwnHabit(UUID habitId) {
        return habitRepository.findByIdAndUserId(habitId, currentUser.id())
                .orElseThrow(() -> new NotFoundException("Habit", habitId));
    }

    /** A „ma” a felhasználó időzónája szerint. */
    private LocalDate today(UUID userId) {
        return LocalDate.now(clock.withZone(userApi.getTimeZone(userId)));
    }

    private void publish(Habit habit, ChangeType changeType) {
        events.publishEvent(new HabitChangedEvent(UUID.randomUUID(), habit.getUserId(), habit.getId(), changeType,
                clock.instant()));
    }
}
