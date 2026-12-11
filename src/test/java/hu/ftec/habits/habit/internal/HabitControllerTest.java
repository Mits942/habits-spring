package hu.ftec.habits.habit.internal;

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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitRequest;
import hu.ftec.habits.habit.HabitStatus;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.shared.SecurityConfiguration;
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
 * A {@link HabitController} szelettesztje: a Szokások oldal megjelenítése (valódi Thymeleaf sablonnal),
 * az űrlap validációja, mentés utáni átirányítás és a jogosultság.
 */
@WebMvcTest(HabitController.class)
@Import(SecurityConfiguration.class)
@WithMockUser
class HabitControllerTest {

    private static final UUID HABIT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private HabitApi habitApi;

    @BeforeEach
    void listReturnsOneHabit() {
        when(habitApi.findHabits(any())).thenReturn(List.of(habit(true)));
    }

    @Test
    void listShowsHabitsInHungarian() throws Exception {
        mvc.perform(get("/habits"))
                .andExpect(status().isOk())
                .andExpect(view().name(HabitController.LIST_VIEW))
                .andExpect(content().string(containsString("Szokások")))
                .andExpect(content().string(containsString("Úszás")))
                .andExpect(content().string(containsString("1500.5 m")))
                .andExpect(content().string(containsString("Sze")))
                .andExpect(content().string(not(containsString("class=\"panel\""))));
        verify(habitApi).findHabits(HabitFilter.activeHabits());
    }

    @Test
    void listPassesFilterToApi() throws Exception {
        mvc.perform(get("/habits").param("status", "ALL").param("q", " ús ").param("type", "MINIMUM"))
                .andExpect(status().isOk());

        verify(habitApi).findHabits(new HabitFilter(HabitStatus.ALL, "ús", GoalType.MINIMUM));
    }

    @Test
    void newOpensEmptyPanel() throws Exception {
        mvc.perform(get("/habits/new"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("form"))
                .andExpect(model().attributeDoesNotExist("editingId"))
                .andExpect(content().string(containsString("class=\"panel\"")))
                .andExpect(content().string(containsString("Új szokás")));
    }

    @Test
    void editOpensPanelWithHabitData() throws Exception {
        when(habitApi.getHabit(HABIT_ID)).thenReturn(habit(true));

        mvc.perform(get("/habits/{id}/edit", HABIT_ID))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editingId", HABIT_ID))
                .andExpect(content().string(containsString("Szokás szerkesztése")))
                // A Thymeleaf az ékezetes betűket HTML entitásként írja ki.
                .andExpect(content().string(containsString("value=\"&Uacute;sz&aacute;s\"")));
    }

    @Test
    void editOfForeignHabitIsNotFound() throws Exception {
        when(habitApi.getHabit(HABIT_ID)).thenThrow(new NotFoundException("Habit", HABIT_ID));

        mvc.perform(get("/habits/{id}/edit", HABIT_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void createSavesAndRedirectsToFilteredList() throws Exception {
        when(habitApi.createHabit(any(HabitRequest.class))).thenReturn(habit(true));

        mvc.perform(post("/habits").with(csrf())
                        .param("name", "Úszás")
                        .param("goalType", "MINIMUM")
                        .param("unit", "m")
                        .param("targetValue", "1500.5")
                        .param("frequency", "ADOTT_NAPOKON")
                        .param("daysOfWeek", "MONDAY", "WEDNESDAY")
                        .param("startDate", "2026-12-01")
                        .param("status", "ALL")
                        .param("q", "")
                        .param("type", ""))
                .andExpect(redirectedUrl("/habits?status=ALL"))
                .andExpect(flash().attribute("savedName", "Úszás"));

        verify(habitApi).createHabit(new HabitRequest("Úszás", null, null, null, GoalType.MINIMUM, "m",
                new BigDecimal("1500.5"), Frequency.ADOTT_NAPOKON, null,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void invalidFormIsShownAgainWithHungarianErrors() throws Exception {
        mvc.perform(post("/habits").with(csrf())
                        .param("name", "")
                        .param("goalType", "MINIMUM")
                        .param("frequency", "HETI_N"))
                .andExpect(status().isOk())
                .andExpect(view().name(HabitController.LIST_VIEW))
                .andExpect(model().attributeHasFieldErrors("form", "name", "unitValid", "targetValueValid",
                        "targetPerPeriodValid"))
                .andExpect(content().string(containsString("A név megadása kötelező.")))
                .andExpect(content().string(containsString("class=\"panel\"")));
        verify(habitApi, never()).createHabit(any());
    }

    @Test
    void updateSavesAndRedirects() throws Exception {
        when(habitApi.updateHabit(eq(HABIT_ID), any(HabitRequest.class))).thenReturn(habit(true));

        mvc.perform(post("/habits/{id}", HABIT_ID).with(csrf())
                        .param("name", "Úszás")
                        .param("goalType", "IGEN_NEM")
                        .param("frequency", "NAPI"))
                .andExpect(redirectedUrl("/habits?status=ACTIVE"));

        verify(habitApi).updateHabit(eq(HABIT_ID), any(HabitRequest.class));
    }

    @Test
    void invalidUpdateKeepsEditingId() throws Exception {
        mvc.perform(post("/habits/{id}", HABIT_ID).with(csrf())
                        .param("name", "")
                        .param("goalType", "IGEN_NEM")
                        .param("frequency", "NAPI"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editingId", HABIT_ID));
        verify(habitApi, never()).updateHabit(any(), any());
    }

    @Test
    void archiveRedirectsBackKeepingFilter() throws Exception {
        mvc.perform(post("/habits/{id}/archive", HABIT_ID).with(csrf())
                        .param("status", "ALL")
                        .param("q", "ús")
                        .param("type", "MINIMUM"))
                .andExpect(redirectedUrl("/habits?status=ALL&q=%C3%BAs&type=MINIMUM"));

        verify(habitApi).archiveHabit(HABIT_ID);
    }

    @Test
    void restoreRedirectsBack() throws Exception {
        mvc.perform(post("/habits/{id}/restore", HABIT_ID).with(csrf()))
                .andExpect(redirectedUrl("/habits?status=ACTIVE"));

        verify(habitApi).restoreHabit(HABIT_ID);
    }

    @Test
    void archivedHabitShowsRestoreButton() throws Exception {
        when(habitApi.findHabits(any())).thenReturn(List.of(habit(false)));

        mvc.perform(get("/habits").param("status", "ARCHIVED"))
                .andExpect(content().string(containsString("Visszaállítás")))
                .andExpect(content().string(not(containsString(">Archiválás<"))));
    }

    @Test
    void postWithoutCsrfTokenIsForbidden() throws Exception {
        mvc.perform(post("/habits/{id}/archive", HABIT_ID))
                .andExpect(status().isForbidden());
        verify(habitApi, never()).archiveHabit(any());
    }

    @Test
    @WithAnonymousUser
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/habits").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    private static HabitDto habit(boolean active) {
        Instant now = Instant.parse("2026-12-11T10:00:00Z");
        return new HabitDto(HABIT_ID, UUID.randomUUID(), "Úszás", null, "swim", "#4CAF50", GoalType.MINIMUM, "m",
                new BigDecimal("1500.50"), Frequency.ADOTT_NAPOKON, null,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), LocalDate.of(2026, 12, 1),
                active ? null : LocalDate.of(2026, 12, 10), active, now, now);
    }
}
