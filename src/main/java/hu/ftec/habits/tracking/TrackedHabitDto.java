package hu.ftec.habits.tracking;

import java.util.UUID;

import hu.ftec.habits.habit.GoalType;

/**
 * Egy szokás adatainak az a része, ami a teljesítések megjelenítéséhez kell (név, ikon, szín, céltípus).
 *
 * @param unit   csak {@code MINIMUM} / {@code MAXIMUM} esetén van értéke
 * @param active {@code false} = archivált: régi bejegyzései látszanak, új nem rögzíthető hozzá
 */
public record TrackedHabitDto(
        UUID id,
        String name,
        String icon,
        String color,
        GoalType goalType,
        String unit,
        boolean active
) {

    /**
     * @return {@code true}, ha igen/nem szokás (az érték 1 = igen, 0 = nem)
     */
    public boolean yesNo() {
        return goalType == GoalType.IGEN_NEM;
    }
}
