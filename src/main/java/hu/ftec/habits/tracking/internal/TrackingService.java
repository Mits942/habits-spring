package hu.ftec.habits.tracking.internal;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.shared.BusinessRuleException;
import hu.ftec.habits.shared.CurrentUser;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.tracking.HabitEntryChangedEvent;
import hu.ftec.habits.tracking.HabitEntryChangedEvent.ChangeType;
import hu.ftec.habits.tracking.HabitEntryDto;
import hu.ftec.habits.tracking.HabitEntryFilter;
import hu.ftec.habits.tracking.HabitEntryRequest;
import hu.ftec.habits.tracking.HabitEntryUpdateRequest;
import hu.ftec.habits.tracking.TrackingApi;
import hu.ftec.habits.user.UserApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A {@link TrackingApi} megvalósítása. Minden változás után {@link HabitEntryChangedEvent}-et publikál, ugyanabban
 * a tranzakcióban, így az esemény csak sikeres mentés után megy ki.
 * <p>
 * A szokás adatait (tulajdonos, kezdő dátum, céltípus, archivált-e) a {@link HabitApi}-tól kéri le; a
 * {@code habit} táblát közvetlenül nem olvassa.
 */
@Service
@Transactional
class TrackingService implements TrackingApi {

    private static final Logger log = LoggerFactory.getLogger(TrackingService.class);

    static final String FIELD_HABIT_ID = "habitId";
    static final String FIELD_DATE = "date";
    static final String FIELD_VALUE = "value";

    private final HabitEntryRepository entryRepository;
    private final HabitApi habitApi;
    private final CurrentUser currentUser;
    private final UserApi userApi;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    TrackingService(HabitEntryRepository entryRepository, HabitApi habitApi, CurrentUser currentUser,
            UserApi userApi, Clock clock, ApplicationEventPublisher events) {
        this.entryRepository = entryRepository;
        this.habitApi = habitApi;
        this.currentUser = currentUser;
        this.userApi = userApi;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public List<HabitEntryDto> findEntries(UUID userId, Collection<UUID> habitIds, LocalDate from, LocalDate to) {
        if (habitIds.isEmpty()) {
            return List.of();
        }
        return entryRepository.findActiveEntries(userId, habitIds, from, to).stream()
                .map(HabitEntryMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HabitEntryDto> findOwnEntries(HabitEntryFilter filter) {
        // A szokás és a törölt állapot szerinti szűrés memóriában történik: egy időszakban kevés a bejegyzés,
        // így ez egyszerűbb, mint a feltételes lekérdezés.
        return entryRepository.findAllEntries(currentUser.id(), filter.from(), filter.to()).stream()
                .filter(entry -> filter.habitId() == null || entry.getHabitId().equals(filter.habitId()))
                .filter(entry -> filter.includeDeleted() || !entry.isDeleted())
                .map(HabitEntryMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HabitEntryDto getEntry(UUID entryId) {
        return HabitEntryMapper.toDto(findOwnEntry(entryId));
    }

    @Override
    public HabitEntryDto createEntry(HabitEntryRequest request) {
        UUID userId = currentUser.id();
        // Idegen vagy nem létező szokásra a HabitApi NotFoundException-t dob.
        HabitDto habit = habitApi.getHabit(request.habitId());
        if (!habit.active()) {
            throw new BusinessRuleException(FIELD_HABIT_ID, "entry.habit.archived");
        }
        LocalDate date = request.date() != null ? request.date() : today(userId);
        checkDate(habit, date, userId);
        checkValue(habit, request.value());

        HabitEntry entry = entryRepository.save(
                new HabitEntry(userId, habit.id(), date, request.value(), request.note(), clock.instant()));
        log.info("Habit entry {} created for habit {}", entry.getId(), habit.id());
        publish(entry, entry.getDate(), ChangeType.CREATED);
        return HabitEntryMapper.toDto(entry);
    }

    @Override
    public HabitEntryDto updateEntry(UUID entryId, HabitEntryUpdateRequest request) {
        HabitEntry entry = findOwnEntry(entryId);
        if (entry.isDeleted()) {
            throw new BusinessRuleException(null, "entry.deleted");
        }
        // Archivált szokás meglévő bejegyzése javítható, csak új nem vehető fel.
        HabitDto habit = habitApi.getHabit(entry.getHabitId());
        LocalDate date = request.date() != null ? request.date() : entry.getDate();
        checkDate(habit, date, entry.getUserId());
        checkValue(habit, request.value());

        LocalDate previousDate = entry.getDate();
        entry.update(date, request.value(), request.note(), clock.instant());
        log.info("Habit entry {} updated", entryId);
        publish(entry, previousDate, ChangeType.UPDATED);
        return HabitEntryMapper.toDto(entry);
    }

    @Override
    public HabitEntryDto deleteEntry(UUID entryId) {
        HabitEntry entry = findOwnEntry(entryId);
        if (entry.delete(clock.instant())) {
            log.info("Habit entry {} deleted", entryId);
            publish(entry, entry.getDate(), ChangeType.DELETED);
        }
        return HabitEntryMapper.toDto(entry);
    }

    @Override
    public HabitEntryDto restoreEntry(UUID entryId) {
        HabitEntry entry = findOwnEntry(entryId);
        if (entry.restore(clock.instant())) {
            log.info("Habit entry {} restored", entryId);
            publish(entry, entry.getDate(), ChangeType.RESTORED);
        }
        return HabitEntryMapper.toDto(entry);
    }

    /** A dátum nem lehet jövőbeli (a felhasználó időzónája szerint), és nem lehet a szokás kezdete előtt. */
    private void checkDate(HabitDto habit, LocalDate date, UUID userId) {
        if (date.isAfter(today(userId))) {
            throw new BusinessRuleException(FIELD_DATE, "entry.date.future");
        }
        if (date.isBefore(habit.startDate())) {
            throw new BusinessRuleException(FIELD_DATE, "entry.date.beforeHabitStart");
        }
    }

    /** {@code IGEN_NEM} szokásnál az érték csak 0 (nem) vagy 1 (igen) lehet. A nem negatív voltát a DTO ellenőrzi. */
    private void checkValue(HabitDto habit, BigDecimal value) {
        if (habit.goalType() == GoalType.IGEN_NEM
                && value.compareTo(BigDecimal.ZERO) != 0
                && value.compareTo(BigDecimal.ONE) != 0) {
            throw new BusinessRuleException(FIELD_VALUE, "entry.value.yesNo");
        }
    }

    /** Csak a bejelentkezett felhasználó bejegyzését adja vissza; idegen ID-ra ugyanúgy NotFound, mint nem létezőre. */
    private HabitEntry findOwnEntry(UUID entryId) {
        return entryRepository.findByIdAndUserId(entryId, currentUser.id())
                .orElseThrow(() -> new NotFoundException("HabitEntry", entryId));
    }

    /** A „ma” a felhasználó időzónája szerint. */
    private LocalDate today(UUID userId) {
        return LocalDate.now(clock.withZone(userApi.getTimeZone(userId)));
    }

    private void publish(HabitEntry entry, LocalDate previousDate, ChangeType changeType) {
        events.publishEvent(new HabitEntryChangedEvent(UUID.randomUUID(), entry.getUserId(), entry.getHabitId(),
                entry.getId(), entry.getDate(), previousDate, changeType, clock.instant()));
    }
}
