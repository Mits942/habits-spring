package hu.ftec.habits.habit.internal;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitRequest;
import hu.ftec.habits.habit.HabitStatus;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST API a szokásokhoz ({@code /api/habits}), ugyanazokkal a műveletekkel, mint a felület.
 * Csak a {@link HabitApi}-t használja; idegen vagy nem létező ID-ra 404 a válasz.
 */
@RestController
@RequestMapping("/api/habits")
class HabitRestController {

    private final HabitApi habitApi;

    HabitRestController(HabitApi habitApi) {
        this.habitApi = habitApi;
    }

    /**
     * Szűrt lista. Alapértelmezés: csak az aktív szokások.
     */
    @GetMapping
    List<HabitDto> list(@RequestParam(required = false) HabitStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) GoalType goalType) {
        return habitApi.findHabits(new HabitFilter(status, q, goalType));
    }

    @GetMapping("/{id}")
    HabitDto get(@PathVariable UUID id) {
        return habitApi.getHabit(id);
    }

    @PostMapping
    ResponseEntity<HabitDto> create(@Valid @RequestBody HabitRequest request) {
        HabitDto created = habitApi.createHabit(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    HabitDto update(@PathVariable UUID id, @Valid @RequestBody HabitRequest request) {
        return habitApi.updateHabit(id, request);
    }

    @PostMapping("/{id}/archive")
    HabitDto archive(@PathVariable UUID id) {
        return habitApi.archiveHabit(id);
    }

    @PostMapping("/{id}/restore")
    HabitDto restore(@PathVariable UUID id) {
        return habitApi.restoreHabit(id);
    }
}
