package hu.ftec.habits.habit;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Egy szokás adatai a modulon kívülre (más moduloknak és a controllereknek).
 *
 * @param unit            csak {@code MINIMUM} / {@code MAXIMUM} esetén van értéke
 * @param targetValue     {@code IGEN_NEM} esetén mindig 1
 * @param targetPerPeriod csak {@code HETI_N} esetén van értéke
 * @param daysOfWeek      csak {@code ADOTT_NAPOKON} esetén nem üres; soha nem {@code null}
 * @param endDate         csak archivált szokásnál van értéke (az archiválás napja)
 * @param active          {@code false} = archivált
 */
public record HabitDto(
        UUID id,
        UUID userId,
        String name,
        String description,
        String icon,
        String color,
        GoalType goalType,
        String unit,
        BigDecimal targetValue,
        Frequency frequency,
        Integer targetPerPeriod,
        Set<DayOfWeek> daysOfWeek,
        LocalDate startDate,
        LocalDate endDate,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {

    public HabitDto {
        daysOfWeek = daysOfWeek == null ? Set.of() : Set.copyOf(daysOfWeek);
    }
}
