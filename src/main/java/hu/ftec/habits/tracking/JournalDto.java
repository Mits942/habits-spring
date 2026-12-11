package hu.ftec.habits.tracking;

import java.time.LocalDate;
import java.util.List;

/**
 * A Napló (és a Ma) képernyő adatai egy lekérdezésre.
 *
 * @param from         az időszak első napja
 * @param to           az időszak utolsó napja
 * @param today        a „ma” a felhasználó időzónája szerint
 * @param entries      a bejegyzések dátum szerint csökkenő, azon belül rögzítés szerinti sorrendben
 * @param dueToday     a ma esedékes szokások, amelyekhez még nincs mai (nem törölt) bejegyzés. Ezek a felületen
 *                     üres sorként jelennek meg, az adatbázisban nincsenek. Üres, ha az időszakban nincs benne a ma.
 * @param habits       a felhasználó összes szokása (az archiváltak is) név szerint: a szűrőhöz és a gyors
 *                     rögzítéshez (ez utóbbihoz csak az aktívak)
 */
public record JournalDto(
        LocalDate from,
        LocalDate to,
        LocalDate today,
        List<JournalEntryDto> entries,
        List<TrackedHabitDto> dueToday,
        List<TrackedHabitDto> habits
) {

    public JournalDto {
        entries = List.copyOf(entries);
        dueToday = List.copyOf(dueToday);
        habits = List.copyOf(habits);
    }

    /**
     * @return a felhasználó aktív szokásai (a gyors rögzítés ikonsorához)
     */
    public List<TrackedHabitDto> activeHabits() {
        return habits.stream().filter(TrackedHabitDto::active).toList();
    }
}
