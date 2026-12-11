package hu.ftec.habits.tracking.internal;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.shared.BusinessRuleException;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.shared.SecurityConfiguration;
import hu.ftec.habits.tracking.EntryRange;
import hu.ftec.habits.tracking.HabitEntryDto;
import hu.ftec.habits.tracking.HabitEntryRequest;
import hu.ftec.habits.tracking.HabitEntryUpdateRequest;
import hu.ftec.habits.tracking.JournalDto;
import hu.ftec.habits.tracking.JournalEntryDto;
import hu.ftec.habits.tracking.JournalQuery;
import hu.ftec.habits.tracking.TrackedHabitDto;
import hu.ftec.habits.tracking.TrackingApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A {@link TrackingRestController} szelettesztje: útvonalak, HTTP státuszok, validáció, üzleti hibák, jogosultság.
 */
@WebMvcTest(TrackingRestController.class)
@Import(SecurityConfiguration.class)
@WithMockUser
class TrackingRestControllerTest {

    private static final String PATH = TrackingRestController.BASE_PATH;
    private static final UUID HABIT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ENTRY_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final Instant NOW = Instant.parse("2026-12-11T08:00:00Z");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TrackingApi trackingApi;

    @Test
    void listReturnsJournalForRange() throws Exception {
        TrackedHabitDto habit = new TrackedHabitDto(HABIT_ID, "Futás", null, null, GoalType.MINIMUM, "km", true);
        when(trackingApi.getJournal(new JournalQuery(EntryRange.TODAY, null, null, HABIT_ID, true)))
                .thenReturn(new JournalDto(TODAY, TODAY, TODAY, List.of(new JournalEntryDto(entry(), habit)),
                        List.of(), List.of(habit)));

        mvc.perform(get(PATH).param("range", "TODAY").param("habitId", HABIT_ID.toString())
                        .param("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-11"))
                .andExpect(jsonPath("$.entries[0].entry.id").value(ENTRY_ID.toString()))
                .andExpect(jsonPath("$.entries[0].entry.value").value(5.5))
                .andExpect(jsonPath("$.entries[0].habit.name").value("Futás"))
                .andExpect(jsonPath("$.dueToday").isEmpty());
    }

    @Test
    void listDefaultsToWeek() throws Exception {
        when(trackingApi.getJournal(JournalQuery.of(EntryRange.WEEK)))
                .thenReturn(new JournalDto(TODAY.minusDays(6), TODAY, TODAY, List.of(), List.of(), List.of()));

        mvc.perform(get(PATH)).andExpect(status().isOk()).andExpect(jsonPath("$.from").value("2026-12-05"));
    }

    @Test
    void listAcceptsCustomPeriod() throws Exception {
        LocalDate from = LocalDate.of(2026, 11, 1);
        when(trackingApi.getJournal(new JournalQuery(null, from, TODAY, null, false)))
                .thenReturn(new JournalDto(from, TODAY, TODAY, List.of(), List.of(), List.of()));

        mvc.perform(get(PATH).param("from", "2026-11-01").param("to", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-01"));
    }

    @Test
    void incompleteCustomPeriodIsBadRequest() throws Exception {
        mvc.perform(get(PATH).param("from", "2026-11-01")).andExpect(status().isBadRequest());
    }

    @Test
    void getReturnsEntry() throws Exception {
        when(trackingApi.getEntry(ENTRY_ID)).thenReturn(entry());

        mvc.perform(get(PATH + "/{id}", ENTRY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-12-10"))
                .andExpect(jsonPath("$.note").value("reggel"));
    }

    @Test
    void foreignOrMissingEntryIsNotFound() throws Exception {
        when(trackingApi.getEntry(ENTRY_ID)).thenThrow(new NotFoundException("HabitEntry", ENTRY_ID));

        mvc.perform(get(PATH + "/{id}", ENTRY_ID)).andExpect(status().isNotFound());
    }

    @Test
    void createReturnsCreatedWithLocation() throws Exception {
        when(trackingApi.createEntry(any())).thenReturn(entry());

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"habitId": "%s", "date": "2026-12-10", "value": 5.5, "note": "reggel"}
                                """.formatted(HABIT_ID)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(PATH + "/" + ENTRY_ID)))
                .andExpect(jsonPath("$.id").value(ENTRY_ID.toString()));
        verify(trackingApi).createEntry(
                new HabitEntryRequest(HABIT_ID, LocalDate.of(2026, 12, 10), new BigDecimal("5.5"), "reggel"));
    }

    @Test
    void invalidRequestIsBadRequest() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"value\": -1}"))
                .andExpect(status().isBadRequest());
        verify(trackingApi, never()).createEntry(any());
    }

    @Test
    void businessRuleViolationIsProblemDetailWithField() throws Exception {
        when(trackingApi.createEntry(any())).thenThrow(new BusinessRuleException("date", "entry.date.future"));

        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"habitId\": \"%s\", \"date\": \"2030-01-01\", \"value\": 1}".formatted(HABIT_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("date"))
                .andExpect(jsonPath("$.messageKey").value("entry.date.future"))
                .andExpect(jsonPath("$.detail").value("A dátum nem lehet jövőbeli."));
    }

    @Test
    void updateReturnsUpdatedEntry() throws Exception {
        when(trackingApi.updateEntry(eq(ENTRY_ID), any())).thenReturn(entry());

        mvc.perform(put(PATH + "/{id}", ENTRY_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": 7, \"note\": \"\"}"))
                .andExpect(status().isOk());
        verify(trackingApi).updateEntry(ENTRY_ID, new HabitEntryUpdateRequest(null, new BigDecimal("7"), null));
    }

    @Test
    void deleteIsSoftAndReturnsDeletedEntry() throws Exception {
        HabitEntryDto deleted = new HabitEntryDto(ENTRY_ID, UUID.randomUUID(), HABIT_ID, TODAY, BigDecimal.ONE, null,
                NOW, NOW, NOW);
        when(trackingApi.deleteEntry(ENTRY_ID)).thenReturn(deleted);

        mvc.perform(delete(PATH + "/{id}", ENTRY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").value("2026-12-11T08:00:00Z"));
    }

    @Test
    void restoreReturnsEntry() throws Exception {
        when(trackingApi.restoreEntry(ENTRY_ID)).thenReturn(entry());

        mvc.perform(post(PATH + "/{id}/restore", ENTRY_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").doesNotExist());
    }

    @Test
    @WithAnonymousUser
    void anonymousUserIsUnauthorized() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    private static HabitEntryDto entry() {
        return new HabitEntryDto(ENTRY_ID, UUID.randomUUID(), HABIT_ID, TODAY.minusDays(1), new BigDecimal("5.50"),
                "reggel", NOW, NOW, null);
    }
}
