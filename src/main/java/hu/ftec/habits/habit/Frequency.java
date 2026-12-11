package hu.ftec.habits.habit;

/**
 * A szokás gyakorisága: mely napokon esedékes.
 */
public enum Frequency {

    /** Minden nap esedékes. */
    NAPI,

    /** Hetente N alkalommal (N = {@code targetPerPeriod}, 1–7), a hét bármely napján. */
    HETI_N,

    /** A hét megadott napjain esedékes ({@code daysOfWeek}). */
    ADOTT_NAPOKON
}
