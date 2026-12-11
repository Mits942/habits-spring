package hu.ftec.habits.tracking.internal;

import java.math.BigDecimal;
import java.util.UUID;

import hu.ftec.habits.shared.BusinessRuleException;
import hu.ftec.habits.shared.NotFoundException;
import hu.ftec.habits.tracking.EntryRange;
import hu.ftec.habits.tracking.HabitEntryDto;
import hu.ftec.habits.tracking.HabitEntryRequest;
import hu.ftec.habits.tracking.HabitEntryUpdateRequest;
import hu.ftec.habits.tracking.JournalDto;
import hu.ftec.habits.tracking.TrackedHabitDto;
import hu.ftec.habits.tracking.TrackingApi;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * A Napló oldal (Thymeleaf): a teljesítések listája a választott időszakra, a ma esedékes, még üres sorokkal.
 * Rögzítés és szerkesztés a jobb oldalon kinyíló panelben történik, ugyanazon az oldalon (JavaScript nélkül is
 * működik). Igen/nem szokás az ikonsorból egy kattintással rögzíthető.
 * <p>
 * Csak a {@link TrackingApi}-t használja. Az üzleti szabályok hibáit ({@link BusinessRuleException}) az űrlap
 * megfelelő mezőjénél jeleníti meg.
 */
@Controller
@RequestMapping(JournalController.PATH)
class JournalController {

    static final String PATH = "/journal";
    static final String LIST_VIEW = "journal/list";

    private final TrackingApi trackingApi;

    JournalController(TrackingApi trackingApi) {
        this.trackingApi = trackingApi;
    }

    @GetMapping
    String list(@ModelAttribute("params") JournalParams params, Model model) {
        showList(params, model);
        return LIST_VIEW;
    }

    /** Új teljesítés panel egy aktív szokáshoz; a dátum üresen = ma, igen/nem szokásnál az érték „igen”. */
    @GetMapping("/new")
    String newEntry(@RequestParam UUID habitId, @ModelAttribute("params") JournalParams params, Model model) {
        JournalDto journal = showList(params, model);
        TrackedHabitDto habit = findHabit(journal, habitId);
        if (!habit.active()) {
            throw new NotFoundException("Active habit", habitId);
        }
        model.addAttribute("form", new HabitEntryRequest(habitId, null, habit.yesNo() ? BigDecimal.ONE : null, null));
        model.addAttribute("formHabit", habit);
        return LIST_VIEW;
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") HabitEntryRequest form, BindingResult result,
            @ModelAttribute("params") JournalParams params, Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                trackingApi.createEntry(form);
                redirect.addFlashAttribute("saved", true);
                return params.redirectToList();
            } catch (BusinessRuleException exception) {
                addError(result, exception);
            }
        }
        JournalDto journal = showList(params, model);
        if (form.habitId() == null) {
            // A szokás rejtett mező; ha hiányzik, a kérés nem az űrlapról jött.
            return params.redirectToList();
        }
        model.addAttribute("formHabit", findHabit(journal, form.habitId()));
        return LIST_VIEW;
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable UUID id, @ModelAttribute("params") JournalParams params, Model model) {
        HabitEntryDto entry = trackingApi.getEntry(id);
        JournalDto journal = showList(params, model);
        model.addAttribute("form", new HabitEntryUpdateRequest(entry.date(), entry.value(), entry.note()));
        model.addAttribute("formHabit", findHabit(journal, entry.habitId()));
        model.addAttribute("editingId", id);
        return LIST_VIEW;
    }

    @PostMapping("/{id}")
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") HabitEntryUpdateRequest form,
            BindingResult result, @ModelAttribute("params") JournalParams params, Model model,
            RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                trackingApi.updateEntry(id, form);
                redirect.addFlashAttribute("saved", true);
                return params.redirectToList();
            } catch (BusinessRuleException exception) {
                addError(result, exception);
            }
        }
        HabitEntryDto entry = trackingApi.getEntry(id);
        JournalDto journal = showList(params, model);
        model.addAttribute("formHabit", findHabit(journal, entry.habitId()));
        model.addAttribute("editingId", id);
        return LIST_VIEW;
    }

    /** Soft delete; a lista tetején „Visszavonás” gomb jelenik meg a törölt bejegyzéshez. */
    @PostMapping("/{id}/delete")
    String delete(@PathVariable UUID id, @ModelAttribute("params") JournalParams params,
            RedirectAttributes redirect) {
        trackingApi.deleteEntry(id);
        redirect.addFlashAttribute("deletedId", id);
        return params.redirectToList();
    }

    @PostMapping("/{id}/restore")
    String restore(@PathVariable UUID id, @ModelAttribute("params") JournalParams params) {
        trackingApi.restoreEntry(id);
        return params.redirectToList();
    }

    private JournalDto showList(JournalParams params, Model model) {
        JournalDto journal = trackingApi.getJournal(params.toQuery());
        model.addAttribute("journal", journal);
        model.addAttribute("ranges", EntryRange.values());
        return journal;
    }

    private static TrackedHabitDto findHabit(JournalDto journal, UUID habitId) {
        return journal.habits().stream()
                .filter(habit -> habit.id().equals(habitId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Habit", habitId));
    }

    /** Az üzleti szabály hibája a megadott mezőhöz, vagy ha nincs mező, az űrlap egészéhez. */
    private static void addError(BindingResult result, BusinessRuleException exception) {
        String[] codes = {exception.messageKey()};
        if (exception.field() != null) {
            result.addError(new FieldError(result.getObjectName(), exception.field(),
                    result.getRawFieldValue(exception.field()), false, codes, null, exception.messageKey()));
        } else {
            result.addError(new ObjectError(result.getObjectName(), codes, null, exception.messageKey()));
        }
    }
}
