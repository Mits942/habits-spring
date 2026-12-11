package hu.ftec.habits.habit.internal;

import java.time.DayOfWeek;
import java.util.UUID;

import hu.ftec.habits.habit.Frequency;
import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitApi;
import hu.ftec.habits.habit.HabitDto;
import hu.ftec.habits.habit.HabitRequest;
import hu.ftec.habits.habit.HabitStatus;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * A Szokások oldal (Thymeleaf). A lista csak olvasható és szűrhető; létrehozás és szerkesztés a jobb oldalon
 * kinyíló panelben történik, amely ugyanazon az oldalon jelenik meg (JavaScript nélkül is működik).
 * <p>
 * Csak a {@link HabitApi}-t használja.
 */
@Controller
@RequestMapping("/habits")
class HabitController {

    static final String LIST_VIEW = "habits/list";

    private final HabitApi habitApi;

    HabitController(HabitApi habitApi) {
        this.habitApi = habitApi;
    }

    @GetMapping
    String list(@ModelAttribute("params") HabitListParams params, Model model) {
        return showList(params, model);
    }

    @GetMapping("/new")
    String newHabit(@ModelAttribute("params") HabitListParams params, Model model) {
        model.addAttribute("form", emptyForm());
        return showList(params, model);
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable UUID id, @ModelAttribute("params") HabitListParams params, Model model) {
        model.addAttribute("form", toForm(habitApi.getHabit(id)));
        model.addAttribute("editingId", id);
        return showList(params, model);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") HabitRequest form, BindingResult result,
            @ModelAttribute("params") HabitListParams params, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showList(params, model);
        }
        HabitDto created = habitApi.createHabit(form);
        redirect.addFlashAttribute("savedName", created.name());
        return params.redirectToList();
    }

    @PostMapping("/{id}")
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") HabitRequest form, BindingResult result,
            @ModelAttribute("params") HabitListParams params, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            model.addAttribute("editingId", id);
            return showList(params, model);
        }
        HabitDto updated = habitApi.updateHabit(id, form);
        redirect.addFlashAttribute("savedName", updated.name());
        return params.redirectToList();
    }

    @PostMapping("/{id}/archive")
    String archive(@PathVariable UUID id, @ModelAttribute("params") HabitListParams params) {
        habitApi.archiveHabit(id);
        return params.redirectToList();
    }

    @PostMapping("/{id}/restore")
    String restore(@PathVariable UUID id, @ModelAttribute("params") HabitListParams params) {
        habitApi.restoreHabit(id);
        return params.redirectToList();
    }

    private String showList(HabitListParams params, Model model) {
        model.addAttribute("habits", habitApi.findHabits(params.toFilter()));
        model.addAttribute("statuses", HabitStatus.values());
        model.addAttribute("goalTypes", GoalType.values());
        model.addAttribute("frequencies", Frequency.values());
        model.addAttribute("days", DayOfWeek.values());
        return LIST_VIEW;
    }

    private static HabitRequest emptyForm() {
        return new HabitRequest(null, null, null, null, GoalType.IGEN_NEM, null, null, Frequency.NAPI, null, null,
                null);
    }

    /** A szerkesztő űrlap kezdőértékei. {@code IGEN_NEM} esetén a célérték (1) nem jelenik meg az űrlapon. */
    private static HabitRequest toForm(HabitDto habit) {
        return new HabitRequest(habit.name(), habit.description(), habit.icon(), habit.color(), habit.goalType(),
                habit.unit(), habit.goalType().isQuantitative() ? habit.targetValue() : null, habit.frequency(),
                habit.targetPerPeriod(), habit.daysOfWeek(), habit.startDate());
    }
}
