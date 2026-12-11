package hu.ftec.habits.habit.internal;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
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
 * A {@link HabitRestController} szelettesztje: útvonalak, HTTP státuszok, validáció, jogosultság.
 */
@WebMvcTest(HabitRestController.class)
@Import(SecurityConfiguration.class)
@WithMockUser
class HabitRestControllerTest {

    private static final UUID HABIT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private static final String VALID_JSON = """
            {"name": "Futás", "goalType": "MINIMUM", "unit": "km", "targetValue": 5,
             "frequency": "HETI_N", "targetPerPeriod": 3}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private HabitApi habitApi;

    @Test
    void listsHabitsWithFilter() throws Exception {
        when(habitApi.findHabits(new HabitFilter(HabitStatus.ALL, "fut", GoalType.MINIMUM)))
                .thenReturn(List.of(habit()));

        mvc.perform(get("/api/habits").param("status", "ALL").param("q", "fut").param("goalType", "MINIMUM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(HABIT_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("Futás"))
                .andExpect(jsonPath("$[0].startDate").value("2026-12-01"));
    }

    @Test
    void listDefaultsToActiveHabits() throws Exception {
        when(habitApi.findHabits(HabitFilter.activeHabits())).thenReturn(List.of());

        mvc.perform(get("/api/habits"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsOneHabit() throws Exception {
        when(habitApi.getHabit(HABIT_ID)).thenReturn(habit());

        mvc.perform(get("/api/habits/{id}", HABIT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goalType").value("MINIMUM"))
                .andExpect(jsonPath("$.targetPerPeriod").value(3));
    }

    @Test
    void unknownOrForeignHabitIsNotFound() throws Exception {
        when(habitApi.getHabit(HABIT_ID)).thenThrow(new NotFoundException("Habit", HABIT_ID));

        mvc.perform(get("/api/habits/{id}", HABIT_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(habitApi.createHabit(any(HabitRequest.class))).thenReturn(habit());

        mvc.perform(post("/api/habits").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/habits/" + HABIT_ID)))
                .andExpect(jsonPath("$.id").value(HABIT_ID.toString()));
        verify(habitApi).createHabit(new HabitRequest("Futás", null, null, null, GoalType.MINIMUM, "km",
                new BigDecimal("5"), Frequency.HETI_N, 3, null, null));
    }

    @Test
    void invalidRequestIsRejectedWith400() throws Exception {
        String missingUnit = """
                {"name": "", "goalType": "MINIMUM", "targetValue": -1, "frequency": "NAPI"}
                """;

        mvc.perform(post("/api/habits").contentType(MediaType.APPLICATION_JSON).content(missingUnit))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"));
        verify(habitApi, never()).createHabit(any());
    }

    @Test
    void updateReturnsUpdatedHabit() throws Exception {
        when(habitApi.updateHabit(eq(HABIT_ID), any(HabitRequest.class))).thenReturn(habit());

        mvc.perform(put("/api/habits/{id}", HABIT_ID).contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Futás"));
    }

    @Test
    void updateOfForeignHabitIsNotFound() throws Exception {
        when(habitApi.updateHabit(eq(HABIT_ID), any(HabitRequest.class)))
                .thenThrow(new NotFoundException("Habit", HABIT_ID));

        mvc.perform(put("/api/habits/{id}", HABIT_ID).contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void archiveAndRestoreCallTheApi() throws Exception {
        when(habitApi.archiveHabit(HABIT_ID)).thenReturn(habit());
        when(habitApi.restoreHabit(HABIT_ID)).thenReturn(habit());

        mvc.perform(post("/api/habits/{id}/archive", HABIT_ID)).andExpect(status().isOk());
        mvc.perform(post("/api/habits/{id}/restore", HABIT_ID)).andExpect(status().isOk());

        verify(habitApi).archiveHabit(HABIT_ID);
        verify(habitApi).restoreHabit(HABIT_ID);
    }

    @Test
    @WithAnonymousUser
    void anonymousUserIsUnauthorized() throws Exception {
        mvc.perform(get("/api/habits"))
                .andExpect(status().isUnauthorized());
        verify(habitApi, never()).findHabits(any());
    }

    private static HabitDto habit() {
        Instant now = Instant.parse("2026-12-11T10:00:00Z");
        return new HabitDto(HABIT_ID, UUID.randomUUID(), "Futás", null, null, "#4CAF50", GoalType.MINIMUM, "km",
                new BigDecimal("5.00"), Frequency.HETI_N, 3, Set.of(), LocalDate.of(2026, 12, 1), null, true,
                now, now);
    }
}
