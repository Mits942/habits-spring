package hu.ftec.habits.habit;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Szokás létrehozása vagy módosítása (ugyanaz az űrlap mindkettőhöz).
 * <p>
 * A típusfüggő mezők (unit, targetValue, targetPerPeriod, daysOfWeek) feltételesen kötelezők; ezeket az
 * {@code @AssertTrue} metódusok ellenőrzik. A nem odaillő mezőket (pl. {@code IGEN_NEM} esetén a
 * mértékegységet) mentéskor a szolgáltatás figyelmen kívül hagyja.
 *
 * @param startDate kezdő dátum; ha nincs megadva, létrehozáskor a felhasználó szerinti „ma”,
 *                  módosításkor a korábbi érték marad
 * @param daysOfWeek {@code ADOTT_NAPOKON} esetén a hét napjai; {@code null} helyett üres halmaz
 */
public record HabitRequest(
        @NotBlank(message = "{habit.name.notBlank}")
        @Size(max = 100, message = "{habit.name.size}")
        String name,

        @Size(max = 1000, message = "{habit.description.size}")
        String description,

        @Size(max = 50, message = "{habit.icon.size}")
        String icon,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "{habit.color.pattern}")
        String color,

        @NotNull(message = "{habit.goalType.notNull}")
        GoalType goalType,

        @Size(max = 20, message = "{habit.unit.size}")
        String unit,

        @PositiveOrZero(message = "{habit.targetValue.positiveOrZero}")
        @Digits(integer = 8, fraction = 2, message = "{habit.targetValue.digits}")
        BigDecimal targetValue,

        @NotNull(message = "{habit.frequency.notNull}")
        Frequency frequency,

        @Min(value = 1, message = "{habit.targetPerPeriod.range}")
        @Max(value = 7, message = "{habit.targetPerPeriod.range}")
        Integer targetPerPeriod,

        Set<DayOfWeek> daysOfWeek,

        LocalDate startDate
) {

    public HabitRequest {
        // Az űrlap az üresen hagyott mezőket üres szövegként küldi: a nem kötelező mezőknél ez „nincs megadva”.
        description = blankToNull(description);
        icon = blankToNull(icon);
        color = blankToNull(color);
        unit = blankToNull(unit);
        daysOfWeek = daysOfWeek == null ? Set.of() : Set.copyOf(daysOfWeek);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** {@code MINIMUM} / {@code MAXIMUM} esetén kötelező a mértékegység. */
    @AssertTrue(message = "{habit.unit.required}")
    public boolean isUnitValid() {
        return goalType == null || !goalType.isQuantitative() || unit != null;
    }

    /** {@code MINIMUM} / {@code MAXIMUM} esetén kötelező a célérték (a nem negatív voltát a mező ellenőrzi). */
    @AssertTrue(message = "{habit.targetValue.required}")
    public boolean isTargetValueValid() {
        return goalType == null || !goalType.isQuantitative() || targetValue != null;
    }

    /** {@code HETI_N} esetén kötelező a heti alkalmak száma. */
    @AssertTrue(message = "{habit.targetPerPeriod.required}")
    public boolean isTargetPerPeriodValid() {
        return frequency != Frequency.HETI_N || targetPerPeriod != null;
    }

    /** {@code ADOTT_NAPOKON} esetén legalább egy napot ki kell választani. */
    @AssertTrue(message = "{habit.daysOfWeek.required}")
    public boolean isDaysOfWeekValid() {
        return frequency != Frequency.ADOTT_NAPOKON || !daysOfWeek.isEmpty();
    }
}
