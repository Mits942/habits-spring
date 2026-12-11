package hu.ftec.habits.tracking.internal;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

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
import org.junit.jupiter.api.BeforeEach;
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
 * A {@link JournalController} szelettesztje: a Napló oldal megjelenítése (valódi Thymeleaf sablonnal), a panel,
 * a validáció és az üzleti szabályok hibái az űrlapon, az átirányítások és a jogosultság.
 */
@WebMvcTest(JournalController.class)
@Import(SecurityConfiguration.class)
@WithMockUser
class JournalControllerTest {

    private static final UUID RUNNING_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MEDITATION_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID ENTRY_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final Instant NOW = Instant.parse("2026-12-11T08:00:00Z");

    private static final TrackedHabitDto RUNNING =
            new TrackedHabitDto(RUNNING_ID, "Futás", null, "#4CAF50", GoalType.MINIMUM, "km", true);
    private static final TrackedHabitDto MEDITATION =
            new TrackedHabitDto(MEDITATION_ID, "Meditáció", null, null, GoalType.IGEN_NEM, null, true);

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TrackingApi trackingApi;

    @BeforeEach
    void journalWithOneEntryAndOneDueHabit() {
        when(trackingApi.getJournal(any())).thenReturn(journal(entry(null)));
    }

    @Test
    void listShowsEntriesAndDueRowsInHungarian() throws Exception {
        mvc.perform(get("/journal"))
                .andExpect(status().isOk())
                .andExpect(view().name(JournalController.LIST_VIEW))
                .andExpect(content().string(containsString("Napló")))
                .andExpect(content().string(containsString("5.5 km")))
                .andExpect(content().string(containsString("reggel")))
                .andExpect(content().string(containsString("Meditáció")))
                .andExpect(content().string(containsString("Nincs rögzítve")))
                .andExpect(content().string(containsString("2026-12-05 – 2026-12-11")))
                .andExpect(content().string(not(containsString("class=\"panel\""))));
        verify(trackingApi).getJournal(JournalQuery.of(EntryRange.WEEK));
    }

    @Test
    void listPassesFilterToApi() throws Exception {
        mvc.perform(get("/journal").param("range", "MONTH").param("from", "2026-12-01").param("to", "2026-12-03")
                        .param("habit", RUNNING_ID.toString()).param("deleted", "true"))
                .andExpect(status().isOk());

        verify(trackingApi).getJournal(new JournalQuery(EntryRange.MONTH, LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 3), RUNNING_ID, true));
    }

    @Test
    void incompleteCustomPeriodIsIgnored() throws Exception {
        mvc.perform(get("/journal").param("range", "TODAY").param("from", "2026-12-01"))
                .andExpect(status().isOk());

        verify(trackingApi).getJournal(JournalQuery.of(EntryRange.TODAY));
    }

    @Test
    void deletedEntryIsShownWithRestoreButton() throws Exception {
        when(trackingApi.getJournal(any())).thenReturn(journal(entry(NOW)));

        mvc.perform(get("/journal").param("deleted", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Törölt")))
                .andExpect(content().string(containsString("/journal/" + ENTRY_ID + "/restore")));
    }

    @Test
    void newEntryOpensPanelForHabit() throws Exception {
        mvc.perform(get("/journal/new").param("habitId", RUNNING_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("form", new HabitEntryRequest(RUNNING_ID, null, null, null)))
                .andExpect(content().string(containsString("Új teljesítés")))
                .andExpect(content().string(containsString("Érték (km)")));
    }

    @Test
    void newEntryForYesNoHabitDefaultsToYes() throws Exception {
        mvc.perform(get("/journal/new").param("habitId", MEDITATION_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("form", new HabitEntryRequest(MEDITATION_ID, null, BigDecimal.ONE, null)));
    }

    @Test
    void newEntryForUnknownHabitIsNotFound() throws Exception {
        mvc.perform(get("/journal/new").param("habitId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void createSavesAndRedirectsToSameFilter() throws Exception {
        mvc.perform(post("/journal").with(csrf())
                        .param("habitId", RUNNING_ID.toString()).param("date", "2026-12-10")
                        .param("value", "5.5").param("note", " reggel ")
                        .param("range", "MONTH").param("deleted", "true"))
                .andExpect(redirectedUrl("/journal?range=MONTH&deleted=true"))
                .andExpect(flash().attribute("saved", true));

        verify(trackingApi).createEntry(
                new HabitEntryRequest(RUNNING_ID, LocalDate.of(2026, 12, 10), new BigDecimal("5.5"), "reggel"));
    }

    @Test
    void invalidFormIsShownAgainWithErrors() throws Exception {
        mvc.perform(post("/journal").with(csrf()).param("habitId", RUNNING_ID.toString()).param("value", "-1"))
                .andExpect(status().isOk())
                .andExpect(view().name(JournalController.LIST_VIEW))
                .andExpect(model().attributeHasFieldErrors("form", "value"))
                .andExpect(content().string(containsString("Az érték nem lehet negatív.")));
        verify(trackingApi, never()).createEntry(any());
    }

    @Test
    void businessRuleErrorIsShownAtField() throws Exception {
        when(trackingApi.createEntry(any())).thenThrow(new BusinessRuleException("date", "entry.date.future"));

        mvc.perform(post("/journal").with(csrf()).param("habitId", RUNNING_ID.toString())
                        .param("date", "2026-12-12").param("value", "5"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode("form", "date", "entry.date.future"))
                .andExpect(content().string(containsString("A dátum nem lehet jövőbeli.")));
    }

    @Test
    void editOpensPanelWithEntryValues() throws Exception {
        when(trackingApi.getEntry(ENTRY_ID)).thenReturn(entry(null));

        mvc.perform(get("/journal/{id}/edit", ENTRY_ID))
                .andExpect(status().isOk())
                .andExpect(model().attribute("form",
                        new HabitEntryUpdateRequest(TODAY.minusDays(1), new BigDecimal("5.50"), "reggel")))
                .andExpect(model().attribute("editingId", ENTRY_ID))
                .andExpect(content().string(containsString("Teljesítés szerkesztése")));
    }

    @Test
    void editOfForeignEntryIsNotFound() throws Exception {
        when(trackingApi.getEntry(ENTRY_ID)).thenThrow(new NotFoundException("HabitEntry", ENTRY_ID));

        mvc.perform(get("/journal/{id}/edit", ENTRY_ID)).andExpect(status().isNotFound());
    }

    @Test
    void updateSavesAndRedirects() throws Exception {
        mvc.perform(post("/journal/{id}", ENTRY_ID).with(csrf()).param("date", "2026-12-09").param("value", "7"))
                .andExpect(redirectedUrl("/journal?range=WEEK"));

        verify(trackingApi).updateEntry(eq(ENTRY_ID),
                eq(new HabitEntryUpdateRequest(LocalDate.of(2026, 12, 9), new BigDecimal("7"), null)));
    }

    @Test
    void globalBusinessRuleErrorIsShownOnForm() throws Exception {
        when(trackingApi.getEntry(ENTRY_ID)).thenReturn(entry(NOW));
        when(trackingApi.updateEntry(eq(ENTRY_ID), any())).thenThrow(new BusinessRuleException(null, "entry.deleted"));

        mvc.perform(post("/journal/{id}", ENTRY_ID).with(csrf()).param("value", "7"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Törölt bejegyzés nem módosítható")));
    }

    @Test
    void deleteRedirectsWithUndo() throws Exception {
        mvc.perform(post("/journal/{id}/delete", ENTRY_ID).with(csrf()).param("range", "TODAY"))
                .andExpect(redirectedUrl("/journal?range=TODAY"))
                .andExpect(flash().attribute("deletedId", ENTRY_ID));

        verify(trackingApi).deleteEntry(ENTRY_ID);
    }

    @Test
    void undoFlashShowsRestoreForm() throws Exception {
        mvc.perform(get("/journal").flashAttr("deletedId", ENTRY_ID))
                .andExpect(content().string(containsString("Visszavonás")))
                .andExpect(content().string(containsString("/journal/" + ENTRY_ID + "/restore")));
    }

    @Test
    void restoreRedirects() throws Exception {
        mvc.perform(post("/journal/{id}/restore", ENTRY_ID).with(csrf()))
                .andExpect(redirectedUrl("/journal?range=WEEK"));

        verify(trackingApi).restoreEntry(ENTRY_ID);
    }

    @Test
    void postWithoutCsrfTokenIsForbidden() throws Exception {
        mvc.perform(post("/journal/{id}/delete", ENTRY_ID)).andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/journal").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private static JournalDto journal(HabitEntryDto entry) {
        return new JournalDto(TODAY.minusDays(6), TODAY, TODAY, List.of(new JournalEntryDto(entry, RUNNING)),
                List.of(MEDITATION), List.of(RUNNING, MEDITATION));
    }

    private static HabitEntryDto entry(Instant deletedAt) {
        return new HabitEntryDto(ENTRY_ID, UUID.randomUUID(), RUNNING_ID, TODAY.minusDays(1), new BigDecimal("5.50"),
                "reggel", NOW, NOW, deletedAt);
    }
}
