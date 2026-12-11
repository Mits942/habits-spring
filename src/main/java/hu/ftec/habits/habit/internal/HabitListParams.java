package hu.ftec.habits.habit.internal;

import hu.ftec.habits.habit.GoalType;
import hu.ftec.habits.habit.HabitFilter;
import hu.ftec.habits.habit.HabitStatus;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * A Szokások lista szűrőjének kérésparaméterei ({@code status}, {@code q}, {@code type}).
 * <p>
 * Az űrlapok rejtett mezőkben visszaküldik, így mentés vagy archiválás után ugyanaz a szűrt lista jelenik meg.
 * A {@code type} név szándékos: nem ütközik az űrlap {@code goalType} mezőjével.
 */
record HabitListParams(HabitStatus status, String q, GoalType type) {

    HabitListParams {
        status = status == null ? HabitStatus.ACTIVE : status;
        q = q == null ? "" : q.strip();
    }

    HabitFilter toFilter() {
        return new HabitFilter(status, q, type);
    }

    /**
     * @return átirányítás a szűrt listára, pl. {@code redirect:/habits?status=ALL&q=fut}
     */
    String redirectToList() {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath("/habits").queryParam("status", status);
        if (!q.isEmpty()) {
            uri.queryParam("q", q);
        }
        if (type != null) {
            uri.queryParam("type", type);
        }
        return "redirect:" + uri.encode().build().toUriString();
    }
}
