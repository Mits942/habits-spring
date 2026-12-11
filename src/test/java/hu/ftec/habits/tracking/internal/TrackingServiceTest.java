package hu.ftec.habits.tracking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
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
import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitStatus;
import hu.ftec.habits.shared.BusinessRuleException;
import hu.ftec.habits.shared.CurrentUser;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.tracking.HabitEntryChangedEvent;
import hu.ftec.habits.tracking.HabitEntryChangedEvent.ChangeType;
import hu.ftec.habits.tracking.HabitEntryDto;
import hu.ftec.habits.tracking.HabitEntryFilter;
import hu.ftec.habits.tracking.HabitEntryRequest;
import hu.ftec.habits.tracking.EntryRange;
import hu.ftec.habits.tracking.HabitEntryUpdateRequest;
import hu.ftec.habits.tracking.JournalDto;
import hu.ftec.habits.tracking.JournalQuery;
import hu.ftec.habits.tracking.TrackedHabitDto;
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
 * A {@link TrackingService} unit tesztjei, Spring context nélkül.
 * <p>
 * Az óra 2026-12-10 23:30 UTC-n áll, ami budapesti idő szerint már 2026-12-11: így látszik, hogy a „ma” (és a
 * „jövőbeli”) a felhasználó időzónája szerint számolódik.
 */
@ExtendWith(MockitoExtension.class)
class TrackingServiceTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final ZoneId BUDAPEST = ZoneId.of("Europe/Budapest");
    private static final Instant NOW = Instant.parse("2026-12-10T23:30:00Z");
    private static final LocalDate TODAY_IN_BUDAPEST = LocalDate.of(2026, 12, 11);
    private static final LocalDate HABIT_START = LocalDate.of(2026, 12, 1);

    @Mock
    private HabitEntryRepository entryRepository;
    @Mock
    private HabitApi habitApi;
    @Mock
    private CurrentUser currentUser;
    @Mock
    private UserApi userApi;
    @Mock
    private ApplicationEventPublisher events;

    private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        trackingService = new TrackingService(entryRepository, habitApi, currentUser, userApi, clock, events);
        lenient().when(currentUser.id()).thenReturn(USER_ID);
        lenient().when(userApi.getTimeZone(USER_ID)).thenReturn(BUDAPEST);
    }

    @Nested
    class FindEntries {

        @Test
        void returnsNotDeletedEntriesOfGivenHabits() {
            UUID habitId = UUID.randomUUID();
            HabitEntry entry = entry(habitId, TODAY_IN_BUDAPEST, "3");
            when(entryRepository.findActiveEntries(USER_ID, Set.of(habitId), HABIT_START, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(entry));

            List<HabitEntryDto> result =
                    trackingService.findEntries(USER_ID, Set.of(habitId), HABIT_START, TODAY_IN_BUDAPEST);

            assertThat(result).extracting(HabitEntryDto::id).containsExactly(entry.getId());
        }

        @Test
        void emptyHabitListReturnsEmptyListWithoutQuery() {
            List<HabitEntryDto> result = trackingService.findEntries(USER_ID, Set.of(), HABIT_START, TODAY_IN_BUDAPEST);

            assertThat(result).isEmpty();
            verifyNoInteractions(entryRepository);
        }
    }

    @Nested
    class FindOwnEntries {

        private final UUID runningId = UUID.randomUUID();
        private final UUID readingId = UUID.randomUUID();
        private HabitEntry running;
        private HabitEntry reading;
        private HabitEntry deleted;

        @BeforeEach
        void entriesInRepository() {
            running = entry(runningId, TODAY_IN_BUDAPEST, "5");
            reading = entry(readingId, TODAY_IN_BUDAPEST, "20");
            deleted = entry(runningId, TODAY_IN_BUDAPEST.minusDays(1), "3");
            deleted.delete(NOW);
            when(entryRepository.findAllEntries(USER_ID, HABIT_START, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(running, reading, deleted));
        }

        @Test
        void returnsNotDeletedEntriesOfAllHabitsByDefault() {
            List<HabitEntryDto> result =
                    trackingService.findOwnEntries(HabitEntryFilter.between(HABIT_START, TODAY_IN_BUDAPEST));

            assertThat(result).extracting(HabitEntryDto::id).containsExactly(running.getId(), reading.getId());
        }

        @Test
        void includesDeletedEntriesWhenRequested() {
            var filter = new HabitEntryFilter(HABIT_START, TODAY_IN_BUDAPEST, null, true);

            List<HabitEntryDto> result = trackingService.findOwnEntries(filter);

            assertThat(result).extracting(HabitEntryDto::id)
                    .containsExactly(running.getId(), reading.getId(), deleted.getId());
            assertThat(result.get(2).deleted()).isTrue();
        }

        @Test
        void filtersByHabit() {
            var filter = new HabitEntryFilter(HABIT_START, TODAY_IN_BUDAPEST, runningId, true);

            List<HabitEntryDto> result = trackingService.findOwnEntries(filter);

            assertThat(result).extracting(HabitEntryDto::habitId).containsOnly(runningId);
            assertThat(result).hasSize(2);
        }
    }

    @Nested
    class GetJournal {

        private static final HabitFilter ALL_HABITS = new HabitFilter(HabitStatus.ALL, null, null);

        private HabitDto running;
        private HabitDto meditation;

        @BeforeEach
        void habits() {
            running = habit(GoalType.MINIMUM, true);
            meditation = habit(GoalType.IGEN_NEM, true);
            lenient().when(habitApi.findHabits(ALL_HABITS)).thenReturn(List.of(running, meditation));
            lenient().when(habitApi.findDueHabits(USER_ID, TODAY_IN_BUDAPEST)).thenReturn(List.of(running, meditation));
        }

        @Test
        void rangeEndsTodayInUsersTimeZone() {
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST.minusDays(6), TODAY_IN_BUDAPEST))
                    .thenReturn(List.of());

            JournalDto journal = trackingService.getJournal(JournalQuery.of(EntryRange.WEEK));

            assertThat(journal.from()).isEqualTo(TODAY_IN_BUDAPEST.minusDays(6));
            assertThat(journal.to()).isEqualTo(TODAY_IN_BUDAPEST);
            assertThat(journal.today()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void todayRangeIsOneDay() {
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST, TODAY_IN_BUDAPEST)).thenReturn(List.of());

            JournalDto journal = trackingService.getJournal(JournalQuery.of(EntryRange.TODAY));

            assertThat(journal.from()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void entriesCarryHabitData() {
            HabitEntry entry = entry(running.id(), TODAY_IN_BUDAPEST.minusDays(1), "5");
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST.minusDays(29), TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(entry));

            JournalDto journal = trackingService.getJournal(JournalQuery.of(EntryRange.MONTH));

            assertThat(journal.entries()).singleElement().satisfies(row -> {
                assertThat(row.entry().id()).isEqualTo(entry.getId());
                assertThat(row.habit().name()).isEqualTo("Szokás");
                assertThat(row.habit().unit()).isEqualTo("lépés");
            });
            assertThat(journal.habits()).extracting(TrackedHabitDto::id).containsExactly(running.id(), meditation.id());
        }

        @Test
        void dueTodayListsHabitsWithoutTodaysEntry() {
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(entry(running.id(), TODAY_IN_BUDAPEST, "5")));

            JournalDto journal = trackingService.getJournal(JournalQuery.of(EntryRange.TODAY));

            assertThat(journal.dueToday()).extracting(TrackedHabitDto::id).containsExactly(meditation.id());
        }

        @Test
        void deletedEntryDoesNotCountAsRecorded() {
            HabitEntry deleted = entry(running.id(), TODAY_IN_BUDAPEST, "5");
            deleted.delete(NOW);
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(deleted));

            JournalDto journal = trackingService.getJournal(
                    new JournalQuery(EntryRange.TODAY, null, null, null, true));

            assertThat(journal.entries()).extracting(row -> row.entry().deleted()).containsExactly(true);
            assertThat(journal.dueToday()).extracting(TrackedHabitDto::id)
                    .containsExactly(running.id(), meditation.id());
        }

        @Test
        void habitFilterAppliesToEntriesAndDueToday() {
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(entry(running.id(), TODAY_IN_BUDAPEST, "5"),
                            entry(meditation.id(), TODAY_IN_BUDAPEST, "1")));

            JournalDto journal = trackingService.getJournal(
                    new JournalQuery(EntryRange.TODAY, null, null, running.id(), false));

            assertThat(journal.entries()).extracting(row -> row.habit().id()).containsOnly(running.id());
            assertThat(journal.dueToday()).isEmpty();
        }

        @Test
        void customPeriodWithoutTodayHasNoDueRows() {
            LocalDate from = HABIT_START;
            LocalDate to = HABIT_START.plusDays(3);
            when(entryRepository.findAllEntries(USER_ID, from, to)).thenReturn(List.of());

            JournalDto journal = trackingService.getJournal(new JournalQuery(null, from, to, null, false));

            assertThat(journal.from()).isEqualTo(from);
            assertThat(journal.to()).isEqualTo(to);
            assertThat(journal.dueToday()).isEmpty();
            verify(habitApi, never()).findDueHabits(any(), any());
        }

        @Test
        void entryOfUnknownHabitIsSkipped() {
            when(entryRepository.findAllEntries(USER_ID, TODAY_IN_BUDAPEST, TODAY_IN_BUDAPEST))
                    .thenReturn(List.of(entry(UUID.randomUUID(), TODAY_IN_BUDAPEST, "5")));

            JournalDto journal = trackingService.getJournal(JournalQuery.of(EntryRange.TODAY));

            assertThat(journal.entries()).isEmpty();
        }
    }

    @Nested
    class GetEntry {

        @Test
        void returnsOwnEntry() {
            HabitEntry entry = entry(UUID.randomUUID(), TODAY_IN_BUDAPEST, "1");
            when(entryRepository.findByIdAndUserId(entry.getId(), USER_ID)).thenReturn(Optional.of(entry));

            HabitEntryDto dto = trackingService.getEntry(entry.getId());

            assertThat(dto.id()).isEqualTo(entry.getId());
            assertThat(dto.userId()).isEqualTo(USER_ID);
        }

        @Test
        void foreignOrMissingEntryIsNotFound() {
            UUID entryId = UUID.randomUUID();
            when(entryRepository.findByIdAndUserId(entryId, USER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> trackingService.getEntry(entryId)).isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class CreateEntry {

        private HabitDto habit;

        @BeforeEach
        void ownActiveHabit() {
            habit = habit(GoalType.MINIMUM, true);
            lenient().when(habitApi.getHabit(habit.id())).thenReturn(habit);
            lenient().when(entryRepository.save(any(HabitEntry.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
        }

        @Test
        void createsEntryForCurrentUser() {
            HabitEntryDto dto = trackingService.createEntry(
                    new HabitEntryRequest(habit.id(), HABIT_START, new BigDecimal("8000"), "séta"));

            assertThat(dto.id()).isNotNull();
            assertThat(dto.userId()).isEqualTo(USER_ID);
            assertThat(dto.habitId()).isEqualTo(habit.id());
            assertThat(dto.date()).isEqualTo(HABIT_START);
            assertThat(dto.value()).isEqualByComparingTo("8000");
            assertThat(dto.note()).isEqualTo("séta");
            assertThat(dto.createdAt()).isEqualTo(NOW);
            assertThat(dto.deleted()).isFalse();
        }

        @Test
        void dateDefaultsToTodayInUsersTimeZone() {
            HabitEntryDto dto = trackingService.createEntry(new HabitEntryRequest(habit.id(), null, BigDecimal.TEN, null));

            assertThat(dto.date()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void todayInUsersTimeZoneIsNotFuture() {
            // UTC szerint még 12-10 van, Budapesten már 12-11: ez a nap rögzíthető.
            HabitEntryDto dto = trackingService.createEntry(
                    new HabitEntryRequest(habit.id(), TODAY_IN_BUDAPEST, BigDecimal.TEN, null));

            assertThat(dto.date()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void futureDateIsRejected() {
            var request = new HabitEntryRequest(habit.id(), TODAY_IN_BUDAPEST.plusDays(1), BigDecimal.TEN, null);

            assertRuleViolation(() -> trackingService.createEntry(request), "date", "entry.date.future");
        }

        @Test
        void dateBeforeHabitStartIsRejected() {
            var request = new HabitEntryRequest(habit.id(), HABIT_START.minusDays(1), BigDecimal.TEN, null);

            assertRuleViolation(() -> trackingService.createEntry(request), "date", "entry.date.beforeHabitStart");
        }

        @Test
        void archivedHabitIsRejected() {
            HabitDto archived = habit(GoalType.MINIMUM, false);
            when(habitApi.getHabit(archived.id())).thenReturn(archived);
            var request = new HabitEntryRequest(archived.id(), TODAY_IN_BUDAPEST, BigDecimal.TEN, null);

            assertRuleViolation(() -> trackingService.createEntry(request), "habitId", "entry.habit.archived");
        }

        @Test
        void foreignHabitIsNotFound() {
            UUID foreignHabitId = UUID.randomUUID();
            when(habitApi.getHabit(foreignHabitId)).thenThrow(new NotFoundException("Habit", foreignHabitId));
            var request = new HabitEntryRequest(foreignHabitId, TODAY_IN_BUDAPEST, BigDecimal.TEN, null);

            assertThatThrownBy(() -> trackingService.createEntry(request)).isInstanceOf(NotFoundException.class);
            verify(entryRepository, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        void yesNoHabitAcceptsZeroAndOne() {
            HabitDto yesNo = habit(GoalType.IGEN_NEM, true);
            when(habitApi.getHabit(yesNo.id())).thenReturn(yesNo);

            assertThat(trackingService.createEntry(
                    new HabitEntryRequest(yesNo.id(), TODAY_IN_BUDAPEST, new BigDecimal("1.00"), null)).value())
                    .isEqualByComparingTo("1");
            assertThat(trackingService.createEntry(
                    new HabitEntryRequest(yesNo.id(), TODAY_IN_BUDAPEST, BigDecimal.ZERO, null)).value())
                    .isEqualByComparingTo("0");
        }

        @Test
        void yesNoHabitRejectsOtherValues() {
            HabitDto yesNo = habit(GoalType.IGEN_NEM, true);
            when(habitApi.getHabit(yesNo.id())).thenReturn(yesNo);
            var request = new HabitEntryRequest(yesNo.id(), TODAY_IN_BUDAPEST, new BigDecimal("2"), null);

            assertRuleViolation(() -> trackingService.createEntry(request), "value", "entry.value.yesNo");
        }

        @Test
        void publishesCreatedEvent() {
            HabitEntryDto dto = trackingService.createEntry(
                    new HabitEntryRequest(habit.id(), TODAY_IN_BUDAPEST, BigDecimal.TEN, null));

            HabitEntryChangedEvent event = publishedEvent();
            assertThat(event.eventId()).isNotNull();
            assertThat(event.entryId()).isEqualTo(dto.id());
            assertThat(event.userId()).isEqualTo(USER_ID);
            assertThat(event.habitId()).isEqualTo(habit.id());
            assertThat(event.date()).isEqualTo(TODAY_IN_BUDAPEST);
            assertThat(event.previousDate()).isEqualTo(TODAY_IN_BUDAPEST);
            assertThat(event.dateChanged()).isFalse();
            assertThat(event.changeType()).isEqualTo(ChangeType.CREATED);
            assertThat(event.occurredAt()).isEqualTo(NOW);
        }

        @Test
        void rejectedEntryIsNotSavedAndNoEventIsPublished() {
            var request = new HabitEntryRequest(habit.id(), TODAY_IN_BUDAPEST.plusDays(1), BigDecimal.TEN, null);

            assertThatThrownBy(() -> trackingService.createEntry(request))
                    .isInstanceOf(BusinessRuleException.class);
            verify(entryRepository, never()).save(any());
            verifyNoInteractions(events);
        }
    }

    @Nested
    class UpdateEntry {

        private HabitEntry entry;

        @BeforeEach
        void ownEntry() {
            HabitDto habit = habit(GoalType.MINIMUM, true);
            entry = entry(habit.id(), TODAY_IN_BUDAPEST, "5");
            lenient().when(habitApi.getHabit(habit.id())).thenReturn(habit);
            lenient().when(entryRepository.findByIdAndUserId(entry.getId(), USER_ID)).thenReturn(Optional.of(entry));
        }

        @Test
        void updatesValueDateAndNote() {
            LocalDate yesterday = TODAY_IN_BUDAPEST.minusDays(1);

            HabitEntryDto dto = trackingService.updateEntry(entry.getId(),
                    new HabitEntryUpdateRequest(yesterday, new BigDecimal("7.5"), "javítva"));

            assertThat(dto.date()).isEqualTo(yesterday);
            assertThat(dto.value()).isEqualByComparingTo("7.5");
            assertThat(dto.note()).isEqualTo("javítva");
            assertThat(dto.updatedAt()).isEqualTo(NOW);
        }

        @Test
        void keepsDateWhenNotGiven() {
            HabitEntryDto dto = trackingService.updateEntry(entry.getId(),
                    new HabitEntryUpdateRequest(null, BigDecimal.ONE, null));

            assertThat(dto.date()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void publishesUpdatedEventWithPreviousDate() {
            LocalDate yesterday = TODAY_IN_BUDAPEST.minusDays(1);

            trackingService.updateEntry(entry.getId(), new HabitEntryUpdateRequest(yesterday, BigDecimal.ONE, null));

            HabitEntryChangedEvent event = publishedEvent();
            assertThat(event.changeType()).isEqualTo(ChangeType.UPDATED);
            assertThat(event.date()).isEqualTo(yesterday);
            assertThat(event.previousDate()).isEqualTo(TODAY_IN_BUDAPEST);
            assertThat(event.dateChanged()).isTrue();
        }

        @Test
        void futureDateIsRejected() {
            var request = new HabitEntryUpdateRequest(TODAY_IN_BUDAPEST.plusDays(1), BigDecimal.ONE, null);

            assertRuleViolation(() -> trackingService.updateEntry(entry.getId(), request), "date",
                    "entry.date.future");
            assertThat(entry.getDate()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void dateBeforeHabitStartIsRejected() {
            var request = new HabitEntryUpdateRequest(HABIT_START.minusDays(1), BigDecimal.ONE, null);

            assertRuleViolation(() -> trackingService.updateEntry(entry.getId(), request), "date",
                    "entry.date.beforeHabitStart");
        }

        @Test
        void entryOfArchivedHabitCanBeCorrected() {
            HabitDto archived = habit(GoalType.MINIMUM, false);
            HabitEntry oldEntry = entry(archived.id(), HABIT_START, "5");
            when(habitApi.getHabit(archived.id())).thenReturn(archived);
            when(entryRepository.findByIdAndUserId(oldEntry.getId(), USER_ID)).thenReturn(Optional.of(oldEntry));

            HabitEntryDto dto = trackingService.updateEntry(oldEntry.getId(),
                    new HabitEntryUpdateRequest(null, BigDecimal.TEN, null));

            assertThat(dto.value()).isEqualByComparingTo("10");
        }

        @Test
        void deletedEntryIsRejected() {
            entry.delete(NOW);
            var request = new HabitEntryUpdateRequest(null, BigDecimal.ONE, null);

            assertRuleViolation(() -> trackingService.updateEntry(entry.getId(), request), null, "entry.deleted");
            verifyNoInteractions(events);
        }

        @Test
        void yesNoHabitRejectsOtherValues() {
            HabitDto yesNo = habit(GoalType.IGEN_NEM, true);
            HabitEntry yesNoEntry = entry(yesNo.id(), TODAY_IN_BUDAPEST, "1");
            when(habitApi.getHabit(yesNo.id())).thenReturn(yesNo);
            when(entryRepository.findByIdAndUserId(yesNoEntry.getId(), USER_ID)).thenReturn(Optional.of(yesNoEntry));
            var request = new HabitEntryUpdateRequest(null, new BigDecimal("0.5"), null);

            assertRuleViolation(() -> trackingService.updateEntry(yesNoEntry.getId(), request), "value",
                    "entry.value.yesNo");
        }

        @Test
        void foreignOrMissingEntryIsNotFound() {
            UUID entryId = UUID.randomUUID();
            when(entryRepository.findByIdAndUserId(entryId, USER_ID)).thenReturn(Optional.empty());
            var request = new HabitEntryUpdateRequest(null, BigDecimal.ONE, null);

            assertThatThrownBy(() -> trackingService.updateEntry(entryId, request))
                    .isInstanceOf(NotFoundException.class);
        }
    }

    @Nested
    class DeleteAndRestore {

        private HabitEntry entry;

        @BeforeEach
        void ownEntry() {
            entry = entry(UUID.randomUUID(), TODAY_IN_BUDAPEST, "5");
            when(entryRepository.findByIdAndUserId(entry.getId(), USER_ID)).thenReturn(Optional.of(entry));
        }

        @Test
        void deleteIsSoftAndPublishesDeletedEvent() {
            HabitEntryDto dto = trackingService.deleteEntry(entry.getId());

            assertThat(dto.deleted()).isTrue();
            assertThat(dto.deletedAt()).isEqualTo(NOW);
            verify(entryRepository, never()).delete(any());
            HabitEntryChangedEvent event = publishedEvent();
            assertThat(event.changeType()).isEqualTo(ChangeType.DELETED);
            assertThat(event.date()).isEqualTo(TODAY_IN_BUDAPEST);
        }

        @Test
        void deletingDeletedEntryPublishesNothing() {
            entry.delete(NOW.minusSeconds(60));

            HabitEntryDto dto = trackingService.deleteEntry(entry.getId());

            assertThat(dto.deletedAt()).isEqualTo(NOW.minusSeconds(60));
            verifyNoInteractions(events);
        }

        @Test
        void restorePublishesRestoredEvent() {
            entry.delete(NOW.minusSeconds(60));

            HabitEntryDto dto = trackingService.restoreEntry(entry.getId());

            assertThat(dto.deleted()).isFalse();
            assertThat(publishedEvent().changeType()).isEqualTo(ChangeType.RESTORED);
        }

        @Test
        void restoringNotDeletedEntryPublishesNothing() {
            HabitEntryDto dto = trackingService.restoreEntry(entry.getId());

            assertThat(dto.deleted()).isFalse();
            verifyNoInteractions(events);
        }
    }

    private static HabitDto habit(GoalType goalType, boolean active) {
        boolean quantitative = goalType.isQuantitative();
        return new HabitDto(UUID.randomUUID(), USER_ID, "Szokás", null, null, null, goalType,
                quantitative ? "lépés" : null, quantitative ? new BigDecimal("8000") : BigDecimal.ONE,
                Frequency.NAPI, null, Set.of(), HABIT_START, active ? null : TODAY_IN_BUDAPEST, active,
                NOW, NOW);
    }

    private static HabitEntry entry(UUID habitId, LocalDate date, String value) {
        HabitEntry entry = new HabitEntry(USER_ID, habitId, date, new BigDecimal(value), null,
                NOW.minusSeconds(3600));
        entry.markNotNew();
        return entry;
    }

    private HabitEntryChangedEvent publishedEvent() {
        ArgumentCaptor<HabitEntryChangedEvent> captor = ArgumentCaptor.forClass(HabitEntryChangedEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }

    private static void assertRuleViolation(Runnable call, String field, String messageKey) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(BusinessRuleException.class, exception -> {
                    assertThat(exception.field()).isEqualTo(field);
                    assertThat(exception.messageKey()).isEqualTo(messageKey);
                });
    }
}
