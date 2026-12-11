package hu.ftec.habits.tracking.internal;

import java.net.URI;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

import hu.ftec.habits.shared.BusinessRuleException;
import hu.ftec.habits.tracking.EntryRange;
import hu.ftec.habits.tracking.HabitEntryDto;
import hu.ftec.habits.tracking.HabitEntryRequest;
import hu.ftec.habits.tracking.HabitEntryUpdateRequest;
import hu.ftec.habits.tracking.JournalDto;
import hu.ftec.habits.tracking.JournalQuery;
import hu.ftec.habits.tracking.TrackingApi;
import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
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
 * REST API a teljesítésekhez ({@code /api/entries}, architecture.md 4. fejezet), ugyanazokkal a műveletekkel,
 * mint a Napló oldal. Csak a {@link TrackingApi}-t használja; idegen vagy nem létező ID-ra 404 a válasz,
 * üzleti szabály sérülésére 400 ProblemDetail.
 */
@RestController
@RequestMapping(TrackingRestController.BASE_PATH)
class TrackingRestController {

    static final String BASE_PATH = "/api/entries";

    private final TrackingApi trackingApi;
    private final MessageSource messages;

    TrackingRestController(TrackingApi trackingApi, MessageSource messages) {
        this.trackingApi = trackingApi;
        this.messages = messages;
    }

    /**
     * A teljesítések az időszakra, a ma esedékes, még üres sorokkal ({@code dueToday}) együtt.
     * Előre megadott időszak: {@code range=TODAY|WEEK|MONTH} (alapértelmezés: {@code WEEK});
     * egyedi időszak (Napló): {@code from} és {@code to} együtt.
     */
    @GetMapping
    JournalDto list(@RequestParam(required = false) EntryRange range,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) UUID habitId,
            @RequestParam(defaultValue = "false") boolean includeDeleted) {
        return trackingApi.getJournal(new JournalQuery(range, from, to, habitId, includeDeleted));
    }

    @GetMapping("/{id}")
    HabitEntryDto get(@PathVariable UUID id) {
        return trackingApi.getEntry(id);
    }

    @PostMapping
    ResponseEntity<HabitEntryDto> create(@Valid @RequestBody HabitEntryRequest request) {
        HabitEntryDto created = trackingApi.createEntry(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    HabitEntryDto update(@PathVariable UUID id, @Valid @RequestBody HabitEntryUpdateRequest request) {
        return trackingApi.updateEntry(id, request);
    }

    /** Soft delete: a törölt bejegyzést adja vissza ({@code deletedAt} kitöltve), így visszaállítható. */
    @DeleteMapping("/{id}")
    HabitEntryDto delete(@PathVariable UUID id) {
        return trackingApi.deleteEntry(id);
    }

    @PostMapping("/{id}/restore")
    HabitEntryDto restore(@PathVariable UUID id) {
        return trackingApi.restoreEntry(id);
    }

    /**
     * Üzleti szabály sérülése: 400, a hibás mezővel és a lefordított üzenettel.
     * A 18. lépésben a közös {@code @RestControllerAdvice}-ba (shared) kerül.
     */
    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail handleBusinessRule(BusinessRuleException exception, Locale locale) {
        String detail = messages.getMessage(exception.messageKey(), null, exception.messageKey(), locale);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setProperty("field", exception.field());
        problem.setProperty("messageKey", exception.messageKey());
        return problem;
    }

    /** Hibás időszak (pl. a {@code from} a {@code to} után, vagy csak az egyik van megadva): 400. */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleIllegalArgument(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
