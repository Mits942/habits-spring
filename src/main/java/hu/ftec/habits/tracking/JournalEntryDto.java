package hu.ftec.habits.tracking;

/**
 * A Napló egy sora: a bejegyzés és a hozzá tartozó szokás megjelenítendő adatai.
 */
public record JournalEntryDto(HabitEntryDto entry, TrackedHabitDto habit) {
}
